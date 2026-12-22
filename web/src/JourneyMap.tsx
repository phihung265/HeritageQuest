import {useEffect,useRef,useState} from 'react'
import {LocateFixed,Navigation,Pause,Play,RotateCcw} from 'lucide-react'
import L from 'leaflet'
import type {Poi} from './catalog'
import './simulation.css'

type Point={latitude:number;longitude:number}
export type Fix=Point & ({source:'device';accuracy:number;capturedAt:string}|{source:'demo'|'sample'})
type Props={
  poi?:Poi; stops:Poi[]; fix:Fix|null; disabled:boolean; rehearsing:boolean
  simulate:(point:Point)=>void; locate:()=>void; locating:boolean; message:string
}
const latLng=(p:Point)=>L.latLng(p.latitude,p.longitude)
const point=(p:L.LatLng)=>({latitude:p.lat,longitude:p.wrap().lng})
const format=(p:Point)=>p.latitude.toFixed(5)+', '+p.longitude.toFixed(5)
const meters=(n:number)=>n<1000?Math.round(n)+' m':(n/1000).toFixed(1)+' km'

function Coordinates({fix,move}:{fix:Point;move:(p:Point)=>void}){
  const [value,edit]=useState(format(fix))
  const [error,invalid]=useState(false)
  useEffect(()=>{edit(format(fix));invalid(false)},[fix])
  return <form onSubmit={e=>{
    e.preventDefault()
    const pair=value.split(',').map(v=>v.trim())
    const [latitude,longitude]=pair.map(Number)
    if(pair.length!==2||pair.some(v=>!/^[-+]?(?:\d+(?:\.\d+)?|\.\d+)$/.test(v))||
        Math.abs(latitude)>90||Math.abs(longitude)>180){invalid(true);return}
    move({latitude,longitude})
  }}>
    <label>Vĩ độ, kinh độ<input aria-invalid={error} value={value} onChange={e=>{edit(e.target.value);invalid(false)}}/></label>
    <button className="secondary-action">Đặt điểm</button>
    {error&&<small role="alert">Nhập vĩ độ từ −90 đến 90 và kinh độ từ −180 đến 180, cách nhau bằng dấu phẩy.</small>}
  </form>
}

export function JourneyMap({poi,stops,fix,disabled,simulate,locate,locating,message,rehearsing}:Props){
  const box=useRef<HTMLDivElement>(null)
  const map=useRef<L.Map>()
  const marker=useRef<L.Marker>()
  const [error,setError]=useState(false)
  const [speed,setSpeed]=useState(1)
  const [playing,play]=useState(false)
  const [leg,setLeg]=useState<number>()
  const [query,search]=useState('')
  const demo=fix?.source==='demo'
  const destination=demo&&leg!==undefined?stops[leg]:poi
  const position=fix&&latLng(fix)
  const distance=position&&destination?position.distanceTo(latLng(destination)):null
  const actions=useRef({simulate,disabled,demo})
  actions.current={simulate,disabled,demo}
  function choose(p:Point){
    play(false);setLeg(undefined);cursor.current=undefined
    if(!actions.current.disabled)actions.current.simulate({latitude:p.latitude,longitude:p.longitude})
  }
  useEffect(()=>{
    const m=L.map(box.current!,{zoomAnimation:false,fadeAnimation:false}).setView([21.0285866,105.8358909],17)
    map.current=m
    const tiles=L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
      attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
    }).addTo(m)
    tiles.on('tileerror',()=>setError(true))
    m.on('click',e=>{if(actions.current.demo)choose(point(e.latlng))})
    const resize=new ResizeObserver(()=>m.invalidateSize({animate:false}))
    resize.observe(box.current!)
    return ()=>{resize.disconnect();m.remove();map.current=undefined}
  },[])
  useEffect(()=>{
    const m=map.current!
    const group=L.layerGroup().addTo(m)
    const bounds=L.latLngBounds([])
    if(poi){
      const circle=L.circle(latLng(poi),{radius:poi.geofenceRadius,color:'#17654e',fillOpacity:.15,weight:2,dashArray:'6 5',interactive:false}).addTo(group)
      bounds.extend(circle.getBounds())
    }
    if(demo&&stops.length>1){
      const path=stops.map(latLng)
      L.polyline(path,{color:'#99522b',dashArray:'5 6',weight:3,interactive:false}).addTo(group)
      bounds.extend(L.latLngBounds(path))
    }
    for(const stop of demo?stops:poi?[poi]:[]){
      const icon=L.divIcon({className:'map-beacon',iconSize:[24,24],html:'<span></span>'})
      const target=L.marker(latLng(stop),{icon,title:stop.name,interactive:demo}).addTo(group)
      target.bindTooltip(Object.assign(document.createElement('span'),{textContent:stop.name}))
      if(demo)target.on('click',()=>choose(stop))
    }
    if(bounds.isValid())m.fitBounds(bounds.pad(.15),{maxZoom:18,animate:false})
    return ()=>{group.remove()}
  },[poi,stops,demo])
  useEffect(()=>{
    if(!demo){play(false);setLeg(undefined);search('')}
    if(!fix)return
    const simulated=fix.source!=='device'
    const icon=L.divIcon({className:'user-location'+(simulated?' demo-pin':''),iconSize:[24,24],html:'<span></span>'})
    const location=L.marker(latLng(fix),{icon,title:simulated?'Vị trí giả lập':'Vị trí của bạn',draggable:demo,zIndexOffset:1000}).addTo(map.current!)
    marker.current=location
    location.on('dragstart',()=>play(false))
    location.on('dragend',()=>choose(point(location.getLatLng())))
    return ()=>{location.remove();marker.current=undefined}
  },[fix?.source])
  useEffect(()=>{
    if(!fix||!marker.current)return
    const m=map.current!,p=latLng(fix)
    marker.current.setLatLng(p)
    if(!m.getBounds().pad(-.06).contains(p)){
      if(!demo&&poi)m.fitBounds(L.latLngBounds([p,latLng(poi)]).pad(.2),{animate:false,maxZoom:18})
      else m.panTo(p,{animate:false})
    }
    const arrow=marker.current.getElement()?.firstElementChild as HTMLElement|null
    if(!arrow)return
    const delta=destination&&m.project(latLng(destination),18).subtract(m.project(p,18))
    arrow.hidden=!demo||!delta||delta.distanceTo(L.point(0,0))<.1
    if(delta)arrow.style.transform='rotate('+Math.atan2(delta.x,-delta.y)+'rad)'
  },[fix,destination,demo,poi])
  const cursor=useRef<{pos:L.LatLng;next:number}>()
  function rewind(){
    play(false);setLeg(1);cursor.current={pos:latLng(stops[0]),next:1}
    simulate(point(cursor.current.pos))
  }
  useEffect(()=>{
    if(!demo||disabled||!playing){play(false);return}
    let prev=performance.now(),frame=0
    function step(now:number){
      if(!actions.current.demo||actions.current.disabled)return
      const state=cursor.current!
      const goal=latLng(stops[state.next])
      const ratio=Math.min(1,Math.min(now-prev,100)*.018*speed/Math.max(.001,state.pos.distanceTo(goal)))
      prev=now
      state.pos=L.latLng(state.pos.lat+(goal.lat-state.pos.lat)*ratio,state.pos.lng+(goal.lng-state.pos.lng)*ratio)
      actions.current.simulate(point(state.pos))
      if(ratio===1){
        if(state.next===stops.length-1){play(false);cursor.current=undefined;return}
        setLeg(++state.next)
      }
      frame=requestAnimationFrame(step)
    }
    frame=requestAnimationFrame(step)
    return ()=>cancelAnimationFrame(frame)
  },[demo,disabled,playing,speed,stops])
  const available=poi??stops[0]
  return <figure className="map-panel" id="ban-do-nhiem-vu">
    <figcaption>Bản đồ nhiệm vụ
      {demo||fix?.source==='sample'?<strong className="sim-label">Đang giả lập</strong>:<small>{fix?'GPS thiết bị':locating?'Đang định vị…':'Chưa lấy vị trí'}</small>}
    </figcaption>
    <div className="map-tools">
      {demo?<button className="secondary-action" disabled={disabled} onClick={locate}><LocateFixed/>{rehearsing?'Đóng mô phỏng':'Về GPS thật'}</button>:
        <button className="secondary-action" disabled={disabled||!available} onClick={()=>choose(available)}><Navigation/>Thử trên bản đồ</button>}
      {distance!==null&&destination&&<span>{destination.name} · <b>{meters(distance)}</b></span>}
    </div>
    {error&&<p role="status">Chưa tải được nền bản đồ. Bạn vẫn có thể chọn tọa độ.</p>}
    <div ref={box} className="map" aria-label="Bản đồ vị trí và vùng check-in"/>
    {demo&&<fieldset className="simulation" disabled={disabled}>
      <legend>Thử hành trình</legend>
      <p>Chạm bản đồ hoặc kéo ghim. Chế độ này không lưu check-in hay cộng điểm.</p>
      <label>Tìm chặng<input type="search" value={query} placeholder="Tên địa điểm" onChange={e=>search(e.target.value)}/></label>
      <div className="stop-chips">{stops.filter(p=>p.name.toLowerCase().includes(query.trim().toLowerCase())).map((p,i)=>
        <button type="button" className="secondary-action" key={i} onClick={()=>choose(p)}>{p.name}</button>)}</div>
      {!stops.some(p=>p.name.toLowerCase().includes(query.trim().toLowerCase()))&&<small>Không tìm thấy chặng.</small>}
      {stops.length>1&&<div className="route-controls">
        <button type="button" onClick={()=>{if(!playing&&(!cursor.current||leg===undefined))rewind();play(!playing)}}>
          {playing?<><Pause/>Tạm dừng</>:<><Play/>Phát tuyến</>}</button>
        <button className="secondary-action" type="button" aria-label="Đặt lại tuyến" onClick={rewind}><RotateCcw/></button>
        <select aria-label="Tốc độ phát" value={speed} onChange={e=>setSpeed(Number(e.target.value))}>
          {[1,2,4].map(n=><option key={n} value={n}>{n}×</option>)}
        </select>
        <small>Đường nối các chặng, không phải chỉ đường đi bộ.</small>
      </div>}
      {playing?<output>{format(fix)}</output>:<Coordinates fix={fix} move={choose}/>}
      {poi&&<output>{latLng(fix).distanceTo(latLng(poi))<=poi.geofenceRadius?'Trong vùng':'Ngoài vùng'} · {poi.name}</output>}
    </fieldset>}
    {message&&<p role="status">{message}</p>}
  </figure>
}
