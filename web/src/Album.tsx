import {useEffect,useRef,useState} from 'react'
import {ArrowUpRight,ChevronLeft,ChevronRight,Pause,Play} from 'lucide-react'
import {TravelArt} from './TravelArt'
import type {Place} from './discovery'

type Props={places:Place[]; inspect:(p:Place)=>void; suspended:boolean;index:number;select:(id:string)=>void}

export function Album({places,inspect,suspended,index,select}:Props){
  const [paused,setPaused]=useState(()=>matchMedia('(prefers-reduced-motion: reduce)').matches)
  const [visible,setVisible]=useState(false)
  const [hover,setHover]=useState(false)
  const box=useRef<HTMLElement>(null)
  const swipe=useRef<[number,number]>()
  const place=places[index]
  function turn(step:number){
    setPaused(true)
    select(places[(index+step+places.length)%places.length].poiId)
  }
  useEffect(()=>{
    const observer=new IntersectionObserver(([entry])=>setVisible(entry.isIntersecting))
    observer.observe(box.current!)
    const media=matchMedia('(prefers-reduced-motion: reduce)')
    const stop=()=>{if(media.matches)setPaused(true)}
    media.addEventListener('change',stop)
    return ()=>{observer.disconnect();media.removeEventListener('change',stop)}
  },[])
  useEffect(()=>{
    if(paused||hover||suspended||!visible||places.length<2)return
    const timer=window.setInterval(()=>{
      if(document.hidden||document.querySelector('dialog[open]'))return
      const next=(index+1)%places.length
      select(places[next].poiId)
      if(next===places.length-1)setPaused(true)
    },8000)
    return ()=>clearInterval(timer)
  },[paused,hover,suspended,visible,index,places,select])

  return <figure ref={box} className="painting" aria-label="Tranh di sản Hà Nội" aria-roledescription="Bộ ảnh"
    onTouchStart={e=>{swipe.current=[e.touches[0].clientX,e.touches[0].clientY]}}
    onTouchEnd={e=>{
      if(!swipe.current||places.length<2)return
      const dx=e.changedTouches[0].clientX-swipe.current[0]
      if(Math.abs(dx)>52&&Math.abs(dx)>Math.abs(e.changedTouches[0].clientY-swipe.current[1]))turn(dx<0?1:-1)
      swipe.current=undefined
    }}
    onKeyDown={e=>{
      if(places.length<2)return
      if(e.key==='ArrowLeft'||e.key==='ArrowRight'){e.preventDefault();turn(e.key==='ArrowLeft'?-1:1)}
    }}>
    {place&&<>
      <div key={place.poiId} className="scene"><TravelArt place={place} hero/></div>
      <figcaption onFocus={e=>{if(e.target.matches(':focus-visible'))setPaused(true)}}>
        {places.length>1&&<button className="quiet icon-btn" aria-label="Địa điểm trước" onClick={()=>turn(-1)}><ChevronLeft/></button>}
        <button className="hotspot quiet" aria-live={paused?'polite':'off'} onClick={()=>inspect(place)}
          onPointerEnter={e=>{if(e.pointerType==='mouse')setHover(true)}} onPointerLeave={()=>setHover(false)}>
          <span>{place.name}</span><ArrowUpRight/>
        </button>
        {places.length>1&&<>
          <small>{index+1}/{places.length}</small>
          <button className="quiet icon-btn" aria-label="Địa điểm tiếp theo" onClick={()=>turn(1)}><ChevronRight/></button>
          <button className="quiet icon-btn" aria-label={paused?'Tự chuyển tranh':'Dừng chuyển tranh'} onClick={()=>{setHover(false);setPaused(!paused)}}>
            {paused?<Play/>:<Pause/>}
          </button>
        </>}
      </figcaption>
    </>}
  </figure>
}
