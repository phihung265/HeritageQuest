import {useEffect, useMemo, useRef, useState} from 'react'
import {createRoot} from 'react-dom/client'
import {JourneyMap,type Fix} from './JourneyMap'
import 'leaflet/dist/leaflet.css'
import './fonts.css'
import {Explore} from './Explore'
import {TravelArt} from './TravelArt'
import {Header,Footer} from './Shell'
import {ArrowRight, Award, Check, CircleCheck, Headphones, LocateFixed, MapPin, MapPinCheck, RefreshCw, ScanLine} from 'lucide-react'
import './style.css'
import './explore.css'
import './journey.css'
import {TourCompletion} from './TourCompletion'
import {RewardPanel} from './RewardPanel'

import {api, errorText, roleOf, RequestError, type Poi, type Tour, type Route} from './catalog'
import {TourEditor} from './TourEditor'
import {TourPicker} from './TourPicker'
import {PoiEditor} from './PoiEditor'
import {AccountMenu} from './Account'
import {auth,type Login} from './catalog'

type Unlock={contentId:string;source:string;tourId:string;unlockedAt:string}
type Session = {login:Login;token:string; tours:Tour[]; pois:Poi[]; route:Route}

function Reader({token,poi}:{token:string;poi:Poi}){
  const [story,setStory]=useState('')
  const [error,setError]=useState('')
  const [retry,setRetry]=useState(0)
  const [voiceError,setVoiceError]=useState(false)
  const [playing,setPlaying]=useState(false)
  useEffect(()=>{
    let active=true
    setError('')
    api<{story:string}>(token,'pois/'+poi.poiId+'/content')
      .then(data=>{if(active)setStory(data.story)})
      .catch(e=>{if(active)setError(errorText(e))})
    return ()=>{active=false;window.speechSynthesis?.cancel()}
  },[token,poi.poiId,retry])
  function listen(){
    if(playing){window.speechSynthesis.cancel();setPlaying(false);return}
    const speech=new SpeechSynthesisUtterance(story)
    speech.lang='vi-VN'
    speech.onend=()=>setPlaying(false)
    setVoiceError(false)
    speech.onerror=e=>{
      setPlaying(false)
      if(e.error!=='canceled'&&e.error!=='interrupted')setVoiceError(true)
    }
    setPlaying(true)
    window.speechSynthesis.speak(speech)
  }
  return <aside className="reader"><h2>Góc khám phá · {poi.name}</h2>
    {error?<p>{error} <button onClick={()=>setRetry(n=>n+1)}>Thử lại</button></p>:<p>{story||'Đang mở bài đọc…'}</p>}
    {story&&'speechSynthesis' in window&&<button className="secondary-action" onClick={listen}><Headphones/>{playing?'Dừng đọc':'Nghe bài đọc'}</button>}
    {voiceError&&<p role="status">Thiết bị chưa phát được giọng đọc tiếng Việt.</p>}
  </aside>
}

function Milestone({finished,celebrate}:{finished:boolean;celebrate:boolean}){
  return <div className={celebrate?'success celebrate':'success'} role="status">
    {finished?<Award/>:<CircleCheck/>}
    {finished?'Đã hoàn thành hành trình':'Đã hoàn thành chặng này'}
  </div>
}

function Journey({session,changed}:{session:Session;changed:(s?:Login)=>void}){
  const {token}=session
  const [exploring,setExploring]=useState(false)
  const [tours,setTours]=useState(session.tours)
  const [loadingTour,setLoadingTour]=useState(false)
  const [tourError,setTourError]=useState('')
  const [pois,setPois]=useState(session.pois)
  const [route,setRoute]=useState(session.route)
  const [unlocks,setUnlocks]=useState<Unlock[]>([])
  const [libraryError,setLibraryError]=useState('')
  const [reading,setReading]=useState('')
  useEffect(()=>{
    if(route.fixture)return
    let active=true
    setLibraryError('')
    setReading('')
    api<Unlock[]>(token,'progress/unlocked-content')
      .then(data=>{if(active)setUnlocks(data)})
      .catch(e=>{if(active)setLibraryError(errorText(e))})
    return ()=>{active=false}
  },[token,route])
  const selected=pois.find(p=>p.contentId===reading)
  const [index,setIndex]=useState(()=>nextStop(route))
  const [fix,setFix]=useState<Fix|null>(null)
  const simulated=fix?.source==='demo'
  const [locating,setLocating]=useState(false)
  const [gpsError,setGpsError]=useState('')
  const request=useRef(0)
  const points=useMemo(()=>route.quests.flatMap(q=>pois.filter(p=>p.poiId===q.poiId&&!p.hidden)),[route,pois])
  useEffect(()=>()=>{request.current++},[])
  function clearLocation(){
    request.current++;setFix(null);setLocating(false);setGpsError('')
  }
  const [busy,setBusy]=useState(false)
  const [pending,setPending]=useState<{key:string;body:string}|null>(null)
  const [waiting,setWaiting]=useState<{id:string;celebrate:boolean}>()
  const achievements=useRef<HTMLButtonElement>(null)
  const refresh=useRef<HTMLButtonElement>(null)
  const [milestone,setMilestone]=useState('')
  const visit=useRef<HTMLElement>(null)
  const [message,setMessage]=useState('')
  const role=roleOf(token)
  const editor=role==='ADMIN'||role==='ORGANIZER'
  const quest=route.quests[index]
  const poi=pois.find(p=>p.poiId===quest.poiId)
  const done=route.completed.includes(quest.questId)
  const next=nextStop(route)
  const finished=route.completed.length===route.quests.length
  const percent=Math.round(1000*route.completed.length/route.quests.length)/10
  const blocked=busy||!!pending||!!waiting

  // Keep the current stop visible without shifting the rest of the page.
  const stops=useRef<HTMLDivElement>(null)
  useEffect(()=>{
    const row=stops.current
    const active=row?.children[index] as HTMLElement | undefined
    if(row&&active) row.scrollLeft=active.offsetLeft-(row.clientWidth-active.offsetWidth)/2
  },[index,route.tourId])

  function nextStop(r:Route){
    const i=r.quests.findIndex(q=>!r.completed.includes(q.questId))
    return i<0?r.quests.length-1:i
  }

  function select(i:number){
    setIndex(i); clearLocation(); setMessage('');setMilestone('')
    if(visit.current&&visit.current.getBoundingClientRect().top<0){
      requestAnimationFrame(()=>visit.current?.scrollIntoView({block:'start'}))
    }
  }

  async function loadTour(id:string,join=false,fromExplore=false){
    if(blocked)return
    setBusy(true);setMessage('');setTourError('');setLoadingTour(true)
    try {
      if(join)await api(token,'tours/'+id+'/join',{method:'POST'})
      const [updated,points,choices]=await Promise.all([api<Route>(token,'tours/'+id),api<Poi[]>(token,'pois'),
        fromExplore?api<Tour[]>(token,'tours'):undefined])
      if(!updated.quests.length)throw new RequestError(502,'Danh sách điểm đang trống. Hãy thử lại.')
      if(choices){
        if(!choices.some(t=>t.tourId===updated.tourId))throw new RequestError(404,'Hành trình vừa ngừng mở. Vui lòng chọn tuyến khác.')
        setTours(choices);browse(false)
      }
      setRoute(updated);setPois(points);select(nextStop(updated))
      sessionStorage.setItem("hq-tour",updated.tourId)
    } catch(e){
      if(join||fromExplore)setMessage(errorText(e))
      else setTourError(errorText(e))
    }
    finally {setBusy(false);setLoadingTour(false)}
  }

  useEffect(()=>{
    if(!waiting)return
    const {id,celebrate}=waiting
    let active=true
    let timer=0
    let attempts=0
    async function poll(){
      try{
        const updated=await api<Route>(token,'tours/'+route.tourId)
        if(!active)return
        if(updated.completed.includes(id)){
          setRoute(updated);setWaiting(undefined);setMilestone(celebrate?id:'');setMessage('')
          return
        }
      }catch(e){if(active)setMessage(errorText(e))}
      if(!active)return
      if(++attempts<15)timer=window.setTimeout(poll,2000)
      else {setWaiting(undefined);setMessage('Chưa nhận được tiến độ. Bấm Cập nhật để kiểm tra lại.')}
    }
    timer=window.setTimeout(poll,1000)
    return ()=>{active=false;window.clearTimeout(timer)}
  },[waiting,token,route.tourId])

  function locate(){
    if(blocked)return
    clearLocation();setMessage('')
    if(!navigator.geolocation){setGpsError('Trình duyệt cần hỗ trợ định vị trên HTTPS hoặc localhost.');return}
    const ticket=request.current
    setLocating(true)
    navigator.geolocation.getCurrentPosition(pos=>{
      if(ticket!==request.current)return
      const {latitude,longitude,accuracy}=pos.coords
      setLocating(false)
      setFix({source:'device',latitude,longitude,accuracy,capturedAt:new Date(pos.timestamp).toISOString()})
      setMessage(accuracy>50?'Sai số trên 50 m. Bạn có thể lấy lại vị trí.':'Đã lấy vị trí')
    },err=>{
      if(ticket!==request.current)return
      setLocating(false)
      setGpsError(err.code===1?'Bạn đã từ chối quyền vị trí. Hãy cho phép trong cài đặt trình duyệt.':'Chưa lấy được vị trí. Hãy thử lại.')
    },{enableHighAccuracy:true,timeout:15000,maximumAge:0})
  }
  function useStop(){
    if(!poi||blocked)return
    clearLocation();setMessage('')
    setFix({source:'sample',latitude:poi.latitude,longitude:poi.longitude})
  }
  async function submit(){
    if(!fix||fix.source==='demo'||busy||locating||waiting)return
    const {latitude,longitude}=fix
    const {accuracy,capturedAt}=fix.source==='device'?fix:{accuracy:5,capturedAt:new Date().toISOString()}
    const attempt=pending??{key:crypto.randomUUID(),body:JSON.stringify({tourId:route.tourId,questId:quest.questId,latitude,longitude,accuracy,capturedAt})}
    setPending(attempt);setBusy(true)
    try{
      const result=await api<{distance:number}>(token,'checkin/verify',{
        method:'POST',headers:{'Idempotency-Key':attempt.key},body:attempt.body
      })
      if(import.meta.env.MODE==='edge')window.dispatchEvent(new Event('hq-checkin'))
      setMessage('Đã ghi nhận check-in cách tâm '+Math.round(result.distance)+' m.')
      setPending(null);setFix(null)
      if(route.fixture)setRoute({...route,completed:[quest.questId]})
      else setWaiting({id:quest.questId,celebrate:true})
    }catch(e){
      if(e instanceof RequestError&&e.status<500&&e.status!==429){
        setPending(null)
        setMessage(e.code==='GEOFENCE_OUT_OF_RANGE'
          ?'Bạn đang ngoài vùng check-in. Hãy đến gần di tích rồi chọn “Lấy vị trí” lần nữa.'
          :e.message)
        if(e.code==='QUEST_COMPLETED'&&!route.fixture)setWaiting({id:quest.questId,celebrate:false})
      }else setMessage(errorText(e)+' Chọn “Gửi lại” để thử lại với vị trí đã gửi.')
    }finally{setBusy(false)}
  }

  function browse(value:boolean){
    setMessage('')
    if(!pending)clearLocation()
    setExploring(value)
    window.history.replaceState(null,'',window.location.pathname+window.location.search)
    window.scrollTo({top:0,behavior:'instant'})
  }
  const account=<AccountMenu account={session.login.account} disabled={blocked} changed={changed}/>
  return <>
    {exploring&&<Explore busy={blocked} message={message} account={account} resume={()=>browse(false)}
      start={id=>{if(id)void loadTour(id,false,true)}}/>}
    {finished&&milestone===quest.questId&&!exploring&&<TourCompletion
      token={token} name={tours.find(t=>t.tourId===route.tourId)?.name??route.tourId} route={route}
      close={()=>{setMilestone('');requestAnimationFrame(()=>refresh.current?.focus({preventScroll:true}))}}
      achievements={()=>{
        setMilestone('')
        requestAnimationFrame(()=>{
          achievements.current?.click()
          achievements.current?.focus({preventScroll:true})
          achievements.current?.scrollIntoView({block:'center'})
        })
      }}
      explore={()=>{
        setMilestone('');browse(true)
        requestAnimationFrame(()=>{
          const list=document.getElementById('hanh-trinh')
          list?.focus({preventScroll:true})
          list?.scrollIntoView({block:'start'})
        })
      }}/>}
    <div hidden={exploring}>
    {simulated&&<a className="demo-notice" href="#ban-do-nhiem-vu">Đang giả lập · Bản đồ</a>}
    {!exploring&&<Header browse={()=>browse(true)} blocked={blocked} links={[
      ['top','Hành trình'],['ban-do-nhiem-vu','Bản đồ'],
      ...(!route.fixture&&role!=='ORGANIZER'?[['library','Thư viện'] as [string,string]]:[]),
      ...(editor?[['points','Quản lý điểm'],['routes','Quản lý tour']] as [string,string][]:[]),
      ['reward-heading','Phần thưởng']
    ]}>
      {account}
    </Header>}
    <main className="wrap dashboard">
      <section className="itinerary">
        <div className="tour-picker">
          <TourPicker tours={tours} value={route.tourId} disabled={blocked} loading={loadingTour} change={id=>void loadTour(id)}/>
          <button ref={refresh} className="refresh icon-btn" disabled={blocked} title="Cập nhật" aria-label="Cập nhật" onClick={()=>void loadTour(route.tourId)}>
            <RefreshCw/>
          </button>
          <div className="tour-progress"><span>{finished?'Đã hoàn thành':percent?'Đang đi':'Chưa bắt đầu'} · {route.completed.length}/{route.quests.length} chặng</span>
            <strong>{percent.toLocaleString('vi-VN')}%</strong>
            <progress aria-label="Tiến độ tour" max={100} value={percent}/>
          </div>
        </div>
        {tourError&&<p role="alert">{tourError}</p>}
        <div className="stops" ref={stops} role="group" aria-label="Các chặng">
          {route.quests.map((q,i)=>{
            const checked=route.completed.includes(q.questId)
            const name=pois.find(p=>p.poiId===q.poiId)?.name??q.poiId
            return <button key={q.questId} className={checked?'checked':''}
              aria-label={'Chặng '+(i+1)+', '+name+(checked?', đã hoàn thành':'')} aria-pressed={index===i} disabled={blocked} onClick={()=>select(i)}>
              <span className="number">{checked?<Check/>:i+1}</span>
              {name}
            </button>
          })}
        </div>
      </section>
      <section ref={visit} className="visit-panel" key={quest.questId}>
        <figure className="landmark">
          {poi&&<TravelArt place={poi}/>}
          {poi&&(!poi.imageUrl||poi.imageUrl.startsWith('/images/'))&&<figcaption><a target="_blank" rel="noreferrer" href="/images/credits.html">Nguồn ảnh</a></figcaption>}
        </figure>
        <div className="visit-body">
        <span className="chapter">Chặng {index+1}</span>
        <h1>{poi?.name??'Điểm tạm ẩn'}</h1>
        {poi&&<><p>{poi.description}</p>
          <div className="meta"><span><ScanLine/> Bán kính {poi.geofenceRadius} m</span>
            <span><Award/>{quest.expectedPoints} điểm</span></div></>}
        {role==='ORGANIZER'?<p>Dùng tài khoản du khách để check-in</p>:
          done?<><Milestone finished={finished} celebrate={milestone===quest.questId}/>
            {!finished&&<button className="primary-action" onClick={()=>select(next)}>Đến chặng tiếp theo <ArrowRight/></button>}</>:
          !poi||poi.hidden||poi.status!=='ACTIVE'||!quest.active?<p>Điểm này đang tạm đóng</p>:
          !route.joined?<button disabled={busy} className="primary-action" onClick={()=>void loadTour(route.tourId,true)}>Tham gia hành trình <ArrowRight/></button>:
          index!==next?<button onClick={()=>select(next)}>Quay về chặng {next+1}</button>:
          waiting?<p className="sync" role="status">Đang đồng bộ tiến độ…</p>:<>
            <div className="position-actions">
              <button className="secondary-action" disabled={blocked||locating} onClick={locate}><LocateFixed/> {locating?'Đang định vị…':'Lấy vị trí'}</button>
              <button className="secondary-action" aria-pressed={fix?.source==='sample'} disabled={blocked} onClick={useStop}><MapPinCheck/>Giả lập vị trí</button>
            </div>
            {simulated&&<p className="sim-label">Ghim bản đồ chỉ để xem. Chọn Giả lập vị trí để check-in tại chặng này.</p>}
            {fix?.source==='sample'&&<p className="sim-label fix-info" role="status">Vị trí giả lập · {poi.name}<br/>Check-in sẽ lưu tiến độ và tính điểm trên bảng xếp hạng.</p>}
            {fix?.source==='device'&&<p className="fix-info">GPS thiết bị · Sai số {Math.round(fix.accuracy)} m<br/>{fix.latitude.toFixed(5)}, {fix.longitude.toFixed(5)}</p>}
            {!simulated&&<button className="primary-action" disabled={!fix||busy||locating} onClick={submit}><MapPin/>{pending?'Gửi lại':'Check-in'}</button>}
          </>}
        {finished&&!route.fixture&&<p>Chọn một chặng để đọc lại câu chuyện hoặc bắt đầu hành trình mới</p>}
        <p role="status">{busy?'Đang xử lý…':message}</p>
        </div>
      </section>
      <div className="location"><JourneyMap key={route.tourId} poi={poi} stops={points} fix={fix} disabled={blocked||exploring} locate={locate} locating={locating} message={gpsError}
        simulate={p=>{request.current++;setLocating(false);setGpsError('');setMessage('');setFix({...p,source:'demo'})}}/>
        {done&&poi?.contentId&&!route.fixture&&(!!libraryError||unlocks.some(u=>u.contentId===poi.contentId))&&<Reader key={poi.poiId+'-'+poi.revision} token={token} poi={poi}/>}
      </div>
      {!route.fixture&&role!=='ORGANIZER'&&<section className="reward-panel" id="library">
        <h2>Thư viện</h2>
        {libraryError?<p role="alert">{libraryError} Chọn Cập nhật để tải lại.</p>:!unlocks.length&&<p className="empty">Bài đọc sẽ được lưu ở đây sau khi bạn hoàn thành chặng tương ứng</p>}
        <ul className="journal">{unlocks.map(u=>{
          const point=pois.find(p=>p.contentId===u.contentId)
          const tour=tours.find(t=>t.tourId===u.tourId)
          return <li key={u.contentId}>
            <small>{tour?.name} · {new Date(u.unlockedAt).toLocaleString('vi-VN')}</small>
            {point?<button className="secondary-action" aria-pressed={reading===u.contentId}
              onClick={()=>setReading(reading===u.contentId?'':u.contentId)}>{point.name} · {reading===u.contentId?'Đóng':'Đọc lại'}</button>:
              u.source==='TOUR_COMPLETED'?'Chứng nhận hoàn thành hành trình':'Bài đọc tạm ẩn'}
            {reading===u.contentId&&selected&&<Reader token={token} poi={selected}/>}
          </li>
        })}</ul>
      </section>}
      {editor&&<PoiEditor token={token} pois={pois} onChange={setPois}/>}
      {editor&&<TourEditor token={token} pois={pois} onPublish={t=>setTours(old=>[...old.filter(o=>o.tourId!==t.tourId),t])}/>}
      <RewardPanel achievementButton={achievements} token={token} tourId={route.tourId} fixture={route.fixture}/>
    </main>
    <Footer/>
    </div>
  </>
}

function App(){
  const [session,setSession]=useState<Session>()
  const [pending,setPending]=useState<Login>()
  const [initialPois,setInitialPois]=useState<Poi[]>()
  const [busy,setBusy]=useState(true)
  const [message,setMessage]=useState('')
  const [restoreError,setRestoreError]=useState(false)
  function reset(){
    sessionStorage.removeItem('hq-tour')
    setSession(undefined);setPending(undefined);setInitialPois(undefined);setMessage('');setRestoreError(false)
    window.history.replaceState(null,'',window.location.pathname+window.location.search)
    window.scrollTo({top:0,behavior:'instant'})
  }
  async function enter(login:Login,tourId?:string,restoring=false){
    setPending(login);setBusy(true);setMessage('')
    try{
      const token=login.accessToken
      const [tours,pois]=await Promise.all([api<Tour[]>(token,'tours'),api<Poi[]>(token,'pois')])
      const requested=tours.find(t=>t.tourId===tourId)
      if(tourId&&!requested&&!restoring)throw new RequestError(404,'Hành trình vừa ngừng mở. Vui lòng chọn tuyến khác.')
      const target=requested??tours[0]
      if(!target){
        if(['ADMIN','ORGANIZER'].includes(login.account.role)){
          setInitialPois(pois)
          return
        }
        throw new RequestError(404,'Hiện chưa có hành trình nào đang mở.')
      }
      const route=await api<Route>(token,'tours/'+target.tourId)
      if(!route.quests.length)throw new RequestError(502,'Danh sách điểm đang trống. Hãy thử lại.')
      sessionStorage.setItem('hq-tour',route.tourId)
      window.scrollTo({top:0,behavior:'instant'})
      setSession({login,token,tours,pois,route});setPending(undefined)
    }catch(e){setMessage(errorText(e))}
    finally{setBusy(false)}
  }
  async function restore(){
    setBusy(true);setMessage('')
    try{
      const saved=await auth('refresh')
      setRestoreError(false)
      if(saved)await enter(saved,sessionStorage.getItem('hq-tour')??undefined,true)
    }catch(e){setRestoreError(true);setMessage(errorText(e))}
    finally{setBusy(false)}
  }
  useEffect(()=>{
    if(location.hash.startsWith('#demo='))history.replaceState(null,'',location.pathname+location.search)
    function ended(){reset();setMessage('Phiên đã kết thúc. Hãy đăng nhập lại.')}
    window.addEventListener('hq-expired',ended)
    void restore()
    return ()=>window.removeEventListener('hq-expired',ended)
  },[])
  function changed(next?:Login){
    if(!next){reset();return}
    if(session)setSession({...session,login:next,token:next.accessToken})
    else void enter(next)
  }
  async function start(id?:string){
    if(pending)return enter(pending,id)
    setBusy(true);setMessage('')
    try{
      // A failed refresh left the session unknown. Check it before creating a guest.
      if(restoreError){
        const saved=await auth('refresh')
        setRestoreError(false)
        if(saved){
          await enter(saved,id??sessionStorage.getItem('hq-tour')??undefined,id===undefined)
          return
        }
      }
      const guest=await auth('guest')
      if(guest)await enter(guest,id)
    }catch(e){setMessage(errorText(e))}
    finally{setBusy(false)}
  }
  if(session)return <Journey session={session} changed={changed}/>
  if(initialPois&&pending)return <>
    <Header links={[['points','Quản lý điểm'],['routes','Quản lý tour']]}>
      <AccountMenu disabled={busy} changed={changed} account={pending.account}/>
    </Header>
    <main className="wrap dashboard">
      <section><h1>Hành trình đầu tiên</h1>
        <p>Tạo địa điểm, thêm các chặng rồi xuất bản để du khách có thể tham gia.</p>
        <p role="status">{message}</p>
      </section>
      <PoiEditor token={pending.accessToken} pois={initialPois} onChange={setInitialPois}/>
      <TourEditor token={pending.accessToken} pois={initialPois} onPublish={tour=>void enter(pending,tour.tourId)}/>
    </main>
    <Footer/>
  </>
  // A failed refresh can leave a valid cookie. Resolve it before offering a second login.
  return <Explore busy={busy} start={start} message={message}
    account={restoreError
      ? <button className="logout" disabled={busy} aria-label="Thử lại phiên đăng nhập"
          onClick={()=>void restore()}><RefreshCw/>Thử lại</button>
      : <AccountMenu disabled={busy} changed={changed} account={pending?.account}/>}/>
}
createRoot(document.getElementById('root')!).render(<App/>)
