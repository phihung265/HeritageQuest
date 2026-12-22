import {useEffect,useLayoutEffect,useRef,useState} from 'react'
import {ArrowUpRight,ChevronLeft,ChevronRight,Pause,Play} from 'lucide-react'
import {TravelArt} from './TravelArt'
import type {Place} from './discovery'

type Props={places:Place[]; inspect:(p:Place)=>void; suspended:boolean;index:number;select:(id:string)=>void}
const duration=6000
const maxDots=9
const reduced='(prefers-reduced-motion: reduce)'

export function Album({places,inspect,suspended,index,select}:Props){
  const [paused,setPaused]=useState(()=>matchMedia(reduced).matches)
  const [visible,setVisible]=useState(false)
  const [hover,setHover]=useState(false)
  const [touching,touch]=useState(false)
  const [obscured,cover]=useState(document.hidden)
  const box=useRef<HTMLElement>(null)
  const swipe=useRef<[number,number]>()
  const elapsed=useRef(0)
  const manualPlay=useRef(false)
  const place=places[index]
  const many=places.length>1
  const firstDot=Math.max(0,Math.min(index-Math.floor(maxDots/2),places.length-maxDots))
  const previous=useRef<Place>()
  const direction=useRef(1)
  const [outgoing,setOutgoing]=useState<{place:Place;step:number}>()
  const running=many&&!paused&&!hover&&!touching&&!obscured&&!suspended&&visible
  function turn(step:number,automatic=false){
    if(!automatic)setPaused(true)
    if(!step)return
    direction.current=Math.sign(step)
    select(places[(index+step+places.length)%places.length].poiId)
  }
  useLayoutEffect(()=>{
    const old=previous.current
    previous.current=place
    if(old?.poiId===place?.poiId)return
    elapsed.current=0
    setOutgoing(many&&old&&!matchMedia(reduced).matches?{place:old,step:direction.current}:undefined)
  },[place,many])
  useEffect(()=>{
    if(!outgoing)return
    const timer=setTimeout(()=>setOutgoing(undefined),700)
    return ()=>clearTimeout(timer)
  },[outgoing])
  useEffect(()=>{
    const observer=new IntersectionObserver(([entry])=>setVisible(entry.isIntersecting))
    observer.observe(box.current!)
    const media=matchMedia(reduced)
    const stop=()=>{if(media.matches)setPaused(true)}
    const update=()=>cover(document.hidden||!!document.querySelector('dialog[open]'))
    const dialogs=new MutationObserver(update)
    dialogs.observe(document.body,{attributes:true,attributeFilter:['open'],subtree:true})
    document.addEventListener('visibilitychange',update)
    media.addEventListener('change',stop)
    update()
    return ()=>{
      observer.disconnect();dialogs.disconnect()
      document.removeEventListener('visibilitychange',update)
      media.removeEventListener('change',stop)
    }
  },[])
  useEffect(()=>{
    if(!many)return
    const neighbors=new Set([places[(index+1)%places.length],places[(index+places.length-1)%places.length]])
    for(const next of neighbors){
      const src=next.poiId==='poi-001'?'/images/van-mieu.png':next.imageUrl
      if(src?.startsWith('/images/')){
        const img=new Image()
        img.fetchPriority='low'
        img.src=src
      }
    }
  },[places,index,many])
  useEffect(()=>{
    if(!running)return
    const start=performance.now()
    const timer=setTimeout(()=>turn(1,true),duration-elapsed.current)
    return ()=>{
      clearTimeout(timer)
      if(previous.current?.poiId===place.poiId)
        elapsed.current=Math.min(duration,elapsed.current+performance.now()-start)
    }
  },[index,place,places,running,select])
  return <figure ref={box} className="painting" aria-label="Tranh di sản Hà Nội" aria-roledescription="Bộ ảnh"
    data-running={running}
    onPointerEnter={e=>{if(e.pointerType==='mouse'&&!manualPlay.current)setHover(true)}}
    onPointerLeave={()=>{manualPlay.current=false;setHover(false)}}
    onFocus={e=>{if(!e.currentTarget.contains(e.relatedTarget))setPaused(true)}}
    onTouchStart={e=>{
      touch(true)
      swipe.current=e.touches.length===1?[e.touches[0].clientX,e.touches[0].clientY]:undefined
    }}
    onTouchCancel={()=>{touch(false);swipe.current=undefined}}
    onTouchEnd={e=>{
      touch(false)
      if(!swipe.current||!many)return
      const dx=e.changedTouches[0].clientX-swipe.current[0]
      if(Math.abs(dx)>52&&Math.abs(dx)>Math.abs(e.changedTouches[0].clientY-swipe.current[1]))turn(dx<0?1:-1)
      swipe.current=undefined
    }}
    onKeyDown={e=>{
      if(!many||e.altKey||e.metaKey||e.ctrlKey)return
      if(e.key==='ArrowLeft'||e.key==='ArrowRight'){e.preventDefault();turn(e.key==='ArrowLeft'?-1:1)}
    }}>
    {!place?<div className="scene"><img className="panorama" src="/images/van-mieu.png" alt="" onError={e=>{e.currentTarget.hidden=true}}/></div>:<>
      <div className="album-window" data-direction={outgoing?.step}>
        {outgoing&&outgoing.place.poiId!==place.poiId&&<div className="scene departing" aria-hidden="true" key={outgoing.place.poiId}>
          <TravelArt place={outgoing.place} hero/>
        </div>}
        <div key={place.poiId} className="scene current"><TravelArt place={place} hero/></div>
      </div>
      <figcaption>
        <div className="album-controls">
          {many&&<button className="quiet icon-btn prev" aria-label="Địa điểm trước" onClick={()=>turn(-1)}><ChevronLeft/></button>}
          <button className="hotspot quiet" aria-live={paused?'polite':'off'} onClick={()=>inspect(place)}>
            <span>{place.name}</span><ArrowUpRight/>
          </button>
          {many&&<>
            <small>{index+1}/{places.length}</small>
            <button className="quiet icon-btn next" aria-label="Địa điểm tiếp theo" onClick={()=>turn(1)}><ChevronRight/></button>
            <button className="quiet icon-btn playback" aria-label={paused?'Tự chuyển tranh':'Dừng chuyển tranh'}
              onPointerDown={e=>e.preventDefault()} onClick={()=>{manualPlay.current=paused&&!!box.current?.matches(':hover');setHover(false);setPaused(!paused)}}>
              {paused?<Play/>:<Pause/>}
            </button>
          </>}
        </div>
        {many&&<div className="album-dots" role="group" aria-label="Chọn ảnh">
          {places.slice(firstDot,firstDot+maxDots).map((p,offset)=>{
            const i=firstDot+offset
            return <button key={p.poiId} type="button" aria-label={`Ảnh ${i+1}: ${p.name}`}
              aria-current={i===index?'true':undefined} onClick={()=>turn(i-index)}/>
          })}
        </div>}
        {many&&<span aria-hidden="true" className="album-track"><i key={place.poiId}/></span>}
      </figcaption>
    </>}
  </figure>
}
