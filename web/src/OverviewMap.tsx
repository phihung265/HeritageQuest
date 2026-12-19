import {useEffect,useRef,useState} from 'react'
import L from 'leaflet'
import {Maximize2} from 'lucide-react'
import type {Place} from './discovery'

const coords=(place:Place):L.LatLngTuple=>[place.latitude,place.longitude]

// Offset labels in screen pixels only. A thin line still points to the actual location.
function freePosition(origin:L.Point,used:L.Point[]){
  for(let ring=0;ring<=used.length;ring++){
    const count=Math.max(1,ring*8)
    for(let i=0;i<count;i++){
      const angle=2*Math.PI*i/count
      const p=origin.add([ring*48*Math.cos(angle),ring*48*Math.sin(angle)])
      if(used.every(q=>p.distanceTo(q)>=44))return p
    }
  }
  return origin
}

type Props={places:Place[];inspect:(place:Place)=>void;focus?:{id:string}}
export function OverviewMap({places,inspect,focus}:Props){
  const box=useRef<HTMLDivElement>(null)
  const map=useRef<L.Map>()
  const [failed,setFailed]=useState(false)
  const [ready,setReady]=useState(false)
  function reset(){
    if(places.length)map.current?.fitBounds(L.latLngBounds(places.map(coords)),{padding:[68,80],maxZoom:17,animate:false})
  }
  useEffect(()=>{
    const el=box.current!
    if(!places.length)return
    const observer=new IntersectionObserver(entries=>{
      if(!entries.some(e=>e.isIntersecting))return
      observer.disconnect()
      const view=L.map(el,{scrollWheelZoom:false,zoomAnimation:false,fadeAnimation:false,maxZoom:19})
      map.current=view
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
        maxZoom:19,attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
      }).on('tileerror',()=>setFailed(true)).addTo(view)
      const labels=places.map((p,i)=>{
        const icon=L.divIcon({className:'map-stop',html:'<span>'+(i+1)+'</span>',iconSize:[40,40]})
        const label=document.createElement('span')
        label.textContent=p.name
        const marker=L.marker(coords(p),{title:p.name,icon,riseOnHover:true})
          .bindTooltip(label,{direction:'top',offset:[0,-20]}).on('click',()=>inspect(p))
        const line=L.polyline([],{color:'#175645',weight:2,interactive:false}).addTo(view)
        return {p,marker,line}
      })
      function position(){
        const used:L.Point[]=[]
        for(const {p,marker,line} of labels){
          const point=view.latLngToLayerPoint(coords(p))
          const pos=freePosition(point,used)
          used.push(pos)
          const location=view.layerPointToLatLng(pos)
          marker.setLatLng(location)
          if(!view.hasLayer(marker)){
            marker.addTo(view)
            marker.getElement()?.setAttribute('aria-label',p.name)
          }
          line.setLatLngs(pos.equals(point)?[]:[coords(p),location])
        }
      }
      reset()
      position()
      view.on('zoomend',position)
      view.on('resize',reset)
      setReady(true)
    },{rootMargin:'200px'})
    observer.observe(el)
    return ()=>{observer.disconnect();map.current?.remove();map.current=undefined;setReady(false)}
  },[places,inspect])
  useEffect(()=>{
    const target=places.find(p=>p.poiId===focus?.id)
    if(!ready||!target||!map.current)return
    map.current.setView(coords(target),18,{animate:false})
    const marker=box.current?.querySelectorAll<HTMLElement>('.map-stop')[places.indexOf(target)]
    marker?.focus({preventScroll:true})
  },[ready,focus,places])
  return <section id="ban-do" className="wrap explore-section">
    <div className="section-heading">
      <h2>Bản đồ di sản</h2>
      <button className="quiet" disabled={!ready} onClick={reset}><Maximize2/>Toàn cảnh</button>
    </div>
    {failed&&<p role="status">Chưa tải được một phần nền bản đồ. Bạn vẫn có thể chọn các điểm bên dưới.</p>}
    <div className="atlas" hidden={!places.length}>
      <div ref={box} className="map overview" aria-label="Các địa điểm tham quan"/>
      <ol className="map-index">{places.map((p,i)=>
        <li key={p.poiId}><button className="quiet" onClick={()=>inspect(p)}><span className="number">{i+1}</span>{p.name}</button></li>
      )}</ol>
    </div>
  </section>
}
