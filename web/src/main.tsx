import {useEffect, useRef, useState} from 'react'
import {createRoot} from 'react-dom/client'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import '@fontsource/lora/500.css'
import './style.css'
import {RewardPanel} from './RewardPanel'

import {api, errorText, roleOf, RequestError, type Poi, type Tour, type Route} from './catalog'
import {PoiEditor} from './PoiEditor'
const demoLogin = import.meta.env.VITE_DEMO_LOGIN === 'true'

type Fix = {latitude:number; longitude:number; accuracy:number; capturedAt:string}

function JourneyMap({poi,fix}:{poi:Poi|null; fix:Fix|null}) {
  const [mapError,setMapError]=useState(false)
  const box = useRef<HTMLDivElement>(null)
  useEffect(()=>{
    if (!box.current) return
    const map=L.map(box.current).setView([21.0278,105.8355],17)
    setMapError(false)
    const tiles=L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
      attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
    }).addTo(map)
    tiles.on('tileerror',()=>setMapError(true))
    const bounds=L.latLngBounds([])
    if(poi) {
      const point:L.LatLngTuple=[poi.latitude,poi.longitude]
      const circle=L.circle(point,{radius:poi.geofenceRadius,color:'#17654e',fillOpacity:.16}).addTo(map)
      L.circleMarker(point,{radius:6,color:'#16543e',fillOpacity:1}).addTo(map).bindTooltip(Object.assign(document.createElement('span'),{textContent:poi.name}))
      bounds.extend(circle.getBounds())
    }
    if(fix) {
      const layer=L.circleMarker([fix.latitude,fix.longitude],{radius:7,color:'#fff',fillColor:'#255eb6',fillOpacity:1}).addTo(map)
      layer.bindTooltip('Vị trí của bạn')
      bounds.extend(layer.getLatLng())
    }
    if(bounds.isValid()) map.fitBounds(bounds.pad(.25),{maxZoom:18})
    return ()=>{ map.remove() }
  },[poi,fix])
  return <figure className="map-panel" id="ban-do">
    <figcaption>{poi?'Bản đồ nhiệm vụ':'Văn Miếu · Hà Nội'}
      {poi&&<small>{poi.latitude.toFixed(5)}, {poi.longitude.toFixed(5)}</small>}
    </figcaption>
    {mapError&&<p role="status">Chưa tải được nền bản đồ. Bạn vẫn có thể check-in.</p>}
    <div ref={box} className="map" aria-label="Bản đồ vị trí và vùng check-in"/>
  </figure>
}

type Session = {token:string; tours:Tour[]; pois:Poi[]; route:Route}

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
    {story&&'speechSynthesis' in window&&<button className="secondary-action" onClick={listen}>{playing?'Dừng đọc':'Nghe bài đọc'}</button>}
    {voiceError&&<p role="status">Thiết bị chưa phát được giọng đọc tiếng Việt.</p>}
  </aside>
}

function Journey({session,logout}:{session:Session;logout:()=>void}){
  const {token,tours}=session
  const [pois,setPois]=useState(session.pois)
  const [route,setRoute]=useState(session.route)
  const [index,setIndex]=useState(()=>nextStop(route))
  const [fix,setFix]=useState<Fix|null>(null)
  const [simulated,setSimulated]=useState(false)
  const [busy,setBusy]=useState(false)
  const [pending,setPending]=useState<{key:string;body:string}|null>(null)
  const [waiting,setWaiting]=useState('')
  const [message,setMessage]=useState('')
  const role=roleOf(token)
  const editor=role==='ADMIN'||role==='ORGANIZER'
  const quest=route.quests[index]
  const poi=pois.find(p=>p.poiId===quest.poiId)
  const done=route.completed.includes(quest.questId)
  const next=nextStop(route)
  const finished=route.completed.length===route.quests.length
  const blocked=busy||!!pending||!!waiting

  function nextStop(r:Route){
    const i=r.quests.findIndex(q=>!r.completed.includes(q.questId))
    return i<0?r.quests.length-1:i
  }

  function select(i:number){
    setIndex(i); setFix(null); setMessage('')
  }

  async function loadTour(id:string,join=false){
    setBusy(true);setMessage('')
    try {
      if(join)await api(token,'tours/'+id+'/join',{method:'POST'})
      const [updated,points]=await Promise.all([api<Route>(token,'tours/'+id),api<Poi[]>(token,'pois')])
      setRoute(updated);setPois(points);select(nextStop(updated))
    } catch(e){setMessage(errorText(e))}
    finally {setBusy(false)}
  }

  useEffect(()=>{
    if(!waiting)return
    let active=true
    let timer=0
    let attempts=0
    async function poll(){
      try{
        const updated=await api<Route>(token,'tours/'+route.tourId)
        if(!active)return
        if(updated.completed.includes(waiting)){
          setRoute(updated);setWaiting('');setMessage('Đã cập nhật tiến độ và mở bài đọc.')
          return
        }
      }catch(e){if(active)setMessage(errorText(e))}
      if(!active)return
      if(++attempts<15)timer=window.setTimeout(poll,2000)
      else {setWaiting('');setMessage('Chưa nhận được tiến độ. Bấm Cập nhật để kiểm tra lại.')}
    }
    timer=window.setTimeout(poll,1000)
    return ()=>{active=false;window.clearTimeout(timer)}
  },[waiting,token,route.tourId])

  function locate(){
    if(!navigator.geolocation){setMessage('Trình duyệt cần hỗ trợ định vị trên HTTPS hoặc localhost.');return}
    setBusy(true);setMessage('')
    navigator.geolocation.getCurrentPosition(pos=>{
      const {latitude,longitude,accuracy}=pos.coords
      setSimulated(false)
      setFix({latitude,longitude,accuracy,capturedAt:new Date(pos.timestamp).toISOString()})
      setMessage(accuracy>50?'Sai số trên 50 m. Bạn có thể lấy lại vị trí.':'Đã lấy vị trí.')
      setBusy(false)
    },err=>{setFix(null);setBusy(false);setMessage(err.code===1?'Bạn đã từ chối quyền vị trí. Hãy cho phép trong cài đặt trình duyệt.':'Chưa lấy được vị trí. Hãy thử lại.')},
    {enableHighAccuracy:true,timeout:15000,maximumAge:0})
  }
  function simulate(outside:boolean){
    if(!poi) return
    // Move along a meridian by two radii for the outside sample.
    const offset=outside ? (2*poi.geofenceRadius/6371000)*(180/Math.PI) : 0
    const latitude=poi.latitude+(poi.latitude>0 ? -offset : offset)
    setFix({latitude,longitude:poi.longitude,accuracy:5,capturedAt:new Date().toISOString()})
    setSimulated(true)
    setMessage('Đã chọn vị trí giả lập. Bấm Check-in để gửi.')
  }
  async function submit(){
    if(!fix)return
    const attempt=pending??{key:crypto.randomUUID(),body:JSON.stringify({tourId:route.tourId,questId:quest.questId,...fix})}
    setPending(attempt);setBusy(true)
    try{
      const result=await api<{distance:number}>(token,'checkin/verify',{
        method:'POST',headers:{'Idempotency-Key':attempt.key},body:attempt.body
      })
      setMessage('Đã ghi nhận check-in cách tâm '+Math.round(result.distance)+' m.')
      setPending(null);setFix(null)
      if(route.fixture)setRoute({...route,completed:[quest.questId]})
      else setWaiting(quest.questId)
    }catch(e){
      if(e instanceof RequestError&&e.status<500){
        setPending(null)
        setMessage(e.message+(e.code?' ('+e.code+')':''))
        if(e.code==='QUEST_COMPLETED'&&!route.fixture)setWaiting(quest.questId)
      }else setMessage(errorText(e)+' Bấm Gửi lại để dùng cùng khóa yêu cầu.')
    }finally{setBusy(false)}
  }

  return <>
    <Header signedIn editor={editor}/>
    <main>
      <section className="itinerary">
        <div className="tour-picker">
          <label>Hành trình
            <select disabled={blocked} value={route.tourId} onChange={e=>void loadTour(e.target.value)}>
              {tours.map(t=><option value={t.tourId} key={t.tourId}>{t.name}</option>)}
            </select>
          </label>
          <button className="quiet" disabled={blocked} onClick={()=>void loadTour(route.tourId)}>Cập nhật</button>
          <button className="quiet" disabled={busy} onClick={logout}>Đổi tài khoản</button>
        </div>
        <div className="stops">
          {route.quests.map((q,i)=>{
            const checked=route.completed.includes(q.questId)
            return <button key={q.questId} aria-pressed={index===i} disabled={blocked} onClick={()=>select(i)}>
              <span className={checked?'checked':''}>{checked?'✓':i+1}</span>
              {pois.find(p=>p.poiId===q.poiId)?.name??q.poiId}
            </button>
          })}
        </div>
      </section>
      <section className="visit-panel">
        <p className="tour">{finished?'Đã hoàn thành hành trình':route.completed.length+' / '+route.quests.length+' chặng hoàn thành'}</p>
        <h1>{poi?.name??'Chưa có điểm'}</h1>
        {poi&&<><p>{poi.description}</p>
          <p className="meta">{poi.geofenceRadius} m quanh tâm · {quest.expectedPoints} điểm</p></>}
        {role==='ORGANIZER'?<p>Dùng tài khoản du khách để check-in.</p>:
          done?<><strong>✓ Đã hoàn thành chặng này</strong>
            {!finished&&<button className="primary-action" onClick={()=>select(next)}>Đến chặng tiếp theo →</button>}</>:
          !poi||poi.status!=='ACTIVE'||!quest.active?<p>Điểm này đang tạm đóng.</p>:
          !route.joined?<button disabled={busy} className="primary-action" onClick={()=>void loadTour(route.tourId,true)}>Tham gia hành trình →</button>:
          index!==next?<button onClick={()=>select(next)}>Quay về chặng {next+1}</button>:
          waiting?<p>Đang đồng bộ tiến độ…</p>:<>
            <button className={fix?'secondary-action':'primary-action'} disabled={blocked} onClick={locate}>Lấy vị trí</button>
            {import.meta.env.VITE_DEMO_GPS==='true'&&<fieldset className="gps-demo" disabled={blocked}>
              <legend>GPS giả lập</legend>
              <button onClick={()=>simulate(false)}>Trong vùng</button>
              <button onClick={()=>simulate(true)}>Ngoài vùng</button>
            </fieldset>}
            {fix&&<p>{simulated?'GPS giả lập':'GPS thiết bị'} · {fix.latitude.toFixed(5)}, {fix.longitude.toFixed(5)} · Sai số {Math.round(fix.accuracy)} m</p>}
            <button className="primary-action" disabled={!fix||busy} onClick={submit}>{pending?'Gửi lại':'Check-in'}</button>
          </>}
        {finished&&!route.fixture&&<p>Bạn đã mở đủ {route.quests.length} bài đọc. Chọn lại một chặng để xem hoặc chọn hành trình mới.</p>}
        <p role="status">{busy?'Đang xử lý…':message}</p>
      </section>
      <div className="location"><JourneyMap poi={poi??null} fix={fix}/>
        {done&&poi?.contentId&&!route.fixture&&<Reader key={poi.poiId+'-'+poi.revision} token={token} poi={poi}/>}
      </div>
      {editor&&<PoiEditor token={token} pois={pois} onChange={setPois}/>}
      <RewardPanel token={token} tourId={route.tourId} fixture={route.fixture}/>
    </main>
  </>
}

function Header({signedIn,editor}:{signedIn?:boolean;editor?:boolean}){
  return <header className="site-header"><div className="header-inner">
    <span className="brand"><span className="brand-mark" aria-hidden="true"/>HeritageQuest</span>
    <nav aria-label="Điều hướng chính"><a href="#ban-do">Bản đồ</a>{editor&&<a href="#points">Quản lý điểm</a>}
      {signedIn&&<a href="#reward-heading">Phần thưởng</a>}</nav>
  </div></header>
}

function App(){
  const [entry,setEntry]=useState(()=>{
    const invite=new URLSearchParams(window.location.hash.slice(1)).get('demo')
    if (!invite) return ''
    window.history.replaceState(null,'',window.location.pathname+window.location.search)
    return invite
  })
  const [session,setSession]=useState<Session>()
  const [busy,setBusy]=useState(false)
  const [message,setMessage]=useState('')

  async function connect(asGuest=false){
    setBusy(true);setMessage('')
    try {
      const token=asGuest?(await api<{accessToken:string}>('','demo/session',{method:'POST'})).accessToken:entry.trim()
      const [tours,pois]=await Promise.all([api<Tour[]>(token,'tours'),api<Poi[]>(token,'pois')])
      const route=await api<Route>(token,'tours/'+tours[0].tourId)
      if(!route.quests.length||!pois.length)throw new RequestError(502,'Danh sách điểm đang trống. Hãy thử lại.')
      setSession({token,tours,pois,route});setEntry('')
    }catch(e){setMessage(errorText(e))}
    finally{setBusy(false)}
  }
  if(session)return <Journey session={session} logout={()=>{setSession(undefined);setMessage('');window.scrollTo(0,0)}}/>
  const tokenForm = <form onSubmit={e=>{e.preventDefault();void connect()}}><label htmlFor="token">JWT demo</label>
    <input id="token" type="password" required value={entry} onChange={e=>setEntry(e.target.value)} autoComplete="off"/>
    <button disabled={busy}>Kết nối</button></form>
  return <><Header/><main>
    <section className="visit-panel intro">
      <p className="tour">Hà Nội · Khám phá di sản</p>
      <h1>Hành trình qua di tích</h1>
      <p>Chọn tour, check-in tại từng điểm và mở những bài đọc về di tích. Hoàn thành hành trình để nhận huy hiệu.</p>
      {demoLogin?<><button className="primary-action" disabled={busy} onClick={()=>void connect(true)}>Vào trải nghiệm <span aria-hidden="true">→</span></button>
        <details open={entry?true:undefined}><summary>Dùng JWT có sẵn</summary>{tokenForm}</details></>:tokenForm}
      <p role="status">{busy?'Đang kết nối…':message}</p>
    </section><JourneyMap poi={null} fix={null}/>
  </main></>
}
createRoot(document.getElementById('root')!).render(<App/>)
