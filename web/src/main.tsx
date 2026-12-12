import {useEffect, useRef, useState} from 'react'
import {createRoot} from 'react-dom/client'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import './style.css'
import {RewardPanel} from './RewardPanel'

const demoTourId = 'tour-101'
const demoLogin = import.meta.env.VITE_DEMO_LOGIN === 'true'

type Poi = {name:string; latitude:number; longitude:number; geofenceRadius:number}
type Fix = {latitude:number; longitude:number; accuracy:number; capturedAt:string}

function JourneyMap({poi,fix}:{poi:Poi|null; fix:Fix|null}) {
  const box = useRef<HTMLDivElement>(null)
  useEffect(()=>{
    if (!box.current) return
    const map=L.map(box.current).setView([21.0278,105.8355],17)
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
      attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
    }).addTo(map)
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
    <figcaption>Bản đồ nhiệm vụ</figcaption>
    <div ref={box} className="map" aria-label="Bản đồ vị trí và vùng check-in"/>
  </figure>
}

function App(){
  const [entry,setEntry]=useState(()=>{
    const invite=new URLSearchParams(window.location.hash.slice(1)).get('demo')
    if (!invite) return ''
    window.history.replaceState(null,'',window.location.pathname+window.location.search)
    return invite
  })
  const [token,setToken]=useState('')
  const [poi,setPoi]=useState<Poi|null>(null)
  const [fix,setFix]=useState<Fix|null>(null)
  const [simulated,setSimulated]=useState(false)
  const [busy,setBusy]=useState(false)
  const [pending,setPending]=useState<{key:string;body:string}|null>(null)
  const [message,setMessage]=useState('')
  async function connect(asGuest = false){
    setBusy(true); setMessage('')
    try{
      let accessToken = entry.trim()
      if (asGuest) {
        const session = await fetch('/api/v1/demo/session', {method: 'POST'})
        if (!session.ok) throw Error('Chưa mở được phiên khách. Hãy thử lại.')
        accessToken = (await session.json()).accessToken
      }
      const res=await fetch('/api/v1/pois/poi-001',{headers:{Authorization:'Bearer '+accessToken}})
      const json=await res.json()
      if(!res.ok) throw Error(json.error.message)
      setPoi(json.data); setToken(accessToken); setEntry('')
    }catch(e){ setMessage(e instanceof Error?e.message:'Không kết nối được Gateway.') }
    finally{setBusy(false)}
  }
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
    if(!fix) return
    const attempt=pending??{key:crypto.randomUUID(),body:JSON.stringify({tourId:demoTourId,questId:'quest-201',...fix})}
    setPending(attempt);setBusy(true)
    try{
      const response=await fetch('/api/v1/checkin/verify',{method:'POST',headers:{Authorization:'Bearer '+token,
        'Content-Type':'application/json','Idempotency-Key':attempt.key},body:attempt.body})
      const result=await response.json()
      if(response.ok){
        setMessage('Đã ghi nhận check-in · '+result.data.checkInId);setPending(null);setFix(null)
      }else{
        setMessage(result.error.message+' ('+result.error.code+')')
        if(response.status<500)setPending(null)
      }
    }catch{setMessage('Mất kết nối. Bấm gửi lại để dùng cùng khóa yêu cầu.')}
    finally{setBusy(false)}
  }
  const tokenForm = <form onSubmit={e=>{e.preventDefault();void connect()}}><label htmlFor="token">JWT demo</label>
    <input id="token" type="password" required value={entry} onChange={e=>setEntry(e.target.value)} autoComplete="off"/>
    <button disabled={busy}>Kết nối</button></form>
  return <><header className="site-header"><div className="header-inner">
    <span className="brand"><span className="brand-mark" aria-hidden="true"/>HeritageQuest</span>
    <nav aria-label="Điều hướng chính"><a href="#ban-do">Bản đồ</a>{token && <a href="#reward-heading">Phần thưởng</a>}</nav>
  </div></header><main><section className="visit-panel"><p className="tour">Văn Miếu · Hà Nội</p><h1>{poi?.name??'Khuê Văn Các'}</h1>
    <p>{poi?'Vùng check-in · '+poi.geofenceRadius+' m':'Kết nối để xem vùng check-in của nhiệm vụ.'}</p>
    {!token?(demoLogin?<><button className="primary-action" disabled={busy} onClick={()=>void connect(true)}>Vào trải nghiệm <span aria-hidden="true">→</span></button>
      <details open={entry ? true : undefined}><summary>Dùng JWT có sẵn</summary>{tokenForm}</details></>:tokenForm):
      <><button className={fix?'secondary-action':'primary-action'} disabled={busy||!!pending} onClick={locate}>Lấy vị trí</button>
      {import.meta.env.VITE_DEMO_GPS==='true'&&<fieldset className="gps-demo" disabled={busy||!!pending}>
        <legend>GPS giả lập</legend>
        <button onClick={()=>simulate(false)}>Trong vùng</button>
        <button onClick={()=>simulate(true)}>Ngoài vùng</button>
      </fieldset>}
      {fix&&<p>{simulated?'GPS giả lập':'GPS thiết bị'} · {fix.latitude.toFixed(5)}, {fix.longitude.toFixed(5)} · Sai số {Math.round(fix.accuracy)} m</p>}
      <button disabled={!fix||busy} onClick={submit}>{pending?'Gửi lại':'Check-in'}</button>
      <button className="quiet" disabled={busy} onClick={()=>{setToken('');setPoi(null);setFix(null);setPending(null);setMessage('')}}>Đổi tài khoản</button></>}
    <p role="status">{busy?'Đang xử lý…':message}</p></section><JourneyMap poi={poi} fix={fix}/>{token && <RewardPanel token={token} tourId={demoTourId}/>}</main></>
}
createRoot(document.getElementById('root')!).render(<App/>)
