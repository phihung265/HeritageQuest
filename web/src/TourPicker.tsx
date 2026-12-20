import {useEffect,useId,useLayoutEffect,useRef,useState,type KeyboardEvent} from 'react'
import {Check,ChevronDown,LoaderCircle} from 'lucide-react'
import type {Tour} from './catalog'

type Props={tours:Tour[];value:string;disabled:boolean;loading:boolean;change:(id:string)=>void}
const fold=(s:string)=>s.toLowerCase().normalize('NFD').replace(/\p{Mark}/gu,'').replaceAll('đ','d')

export function TourPicker({tours,value,disabled,loading,change}:Props){
  const id=useId()
  const button=useRef<HTMLButtonElement>(null)
  const list=useRef<HTMLUListElement>(null)
  const search=useRef({text:'',at:0})
  const selected=tours.findIndex(t=>t.tourId===value)
  const [cursor,setCursor]=useState(-1)
  const open=cursor>=0&&!disabled
  function close(){
    setCursor(-1)
    search.current.text=''
  }
  function choose(index:number){
    close()
    if(!disabled&&index!==selected&&tours[index])change(tours[index].tourId)
  }
  useEffect(()=>{if(disabled)close()},[disabled])
  useLayoutEffect(()=>{
    if(!open)return
    function place(){
      const box=button.current!.getBoundingClientRect()
      const below=window.innerHeight-box.bottom
      const above=below<200&&box.top>below
      const el=list.current!
      el.classList.toggle('above',above)
      el.style.maxHeight=Math.max(0,(above?box.top:below)-18)+'px'
    }
    function outside(e:PointerEvent){
      if(!button.current?.parentElement?.contains(e.target as Node))close()
    }
    place()
    window.addEventListener('resize',place)
    window.addEventListener('scroll',place,{passive:true})
    document.addEventListener('pointerdown',outside)
    return ()=>{
      window.removeEventListener('resize',place)
      window.removeEventListener('scroll',place)
      document.removeEventListener('pointerdown',outside)
    }
  },[open])
  useLayoutEffect(()=>{
    const el=list.current, item=el?.children[cursor] as HTMLElement|undefined
    if(!el||!item)return
    if(item.offsetTop<el.scrollTop)el.scrollTop=item.offsetTop
    else if(item.offsetTop+item.offsetHeight>el.scrollTop+el.clientHeight)
      el.scrollTop=item.offsetTop+item.offsetHeight-el.clientHeight
  },[cursor])
  function keys(e:KeyboardEvent<HTMLButtonElement>){
    if(disabled||e.metaKey||e.ctrlKey||e.altKey)return
    const last=tours.length-1
    switch(e.key){
      case 'Escape': if(!open)return;close();break
      case 'ArrowDown':setCursor(open?Math.min(last,cursor+1):selected);break
      case 'ArrowUp':setCursor(open?Math.max(0,cursor-1):selected);break
      case 'Home':setCursor(0);break
      case 'End':setCursor(last);break
      case 'Enter':case ' ':if(!e.repeat)open?choose(cursor):setCursor(selected);break
      default:{
        if(e.key.length!==1)return
        const text=(e.timeStamp-search.current.at<650?search.current.text:'')+fold(e.key)
        search.current={text,at:e.timeStamp}
        const match=tours.findIndex(t=>fold(t.name).startsWith(text))
        if(match!==-1)setCursor(match)
      }
    }
    e.preventDefault()
  }
  return <div className="tour-field">
    <label id={id+'-label'} htmlFor={id}>Hành trình của bạn</label>
    <button ref={button} id={id} type="button" className="tour-choice" role="combobox" value={value}
      aria-labelledby={id+'-label'} aria-controls={open?id+'-list':undefined}
      aria-expanded={open} aria-disabled={disabled} aria-busy={loading}
      aria-activedescendant={open?id+'-'+cursor:undefined}
      onBlur={close} onKeyDown={keys} onClick={e=>{
        if(disabled)return
        e.currentTarget.focus({preventScroll:true})
        if(open)close()
        else setCursor(selected)
      }}>
      <span>{tours[selected]?.name??value}</span>
      {loading?<LoaderCircle className="spinner" aria-hidden/>:<ChevronDown aria-hidden/>}
    </button>
    {open&&<ul ref={list} id={id+'-list'} className="tour-options" role="listbox" aria-labelledby={id+'-label'}
      onMouseDown={e=>e.preventDefault()}>
      {tours.map((t,i)=><li key={t.tourId} id={id+'-'+i} role="option" data-tour={t.tourId}
        aria-selected={i===selected} className={i===cursor?'highlight':''}
        onPointerMove={e=>{if(e.pointerType==='mouse')setCursor(i)}} onClick={()=>choose(i)}>
        {t.name}{i===selected&&<Check aria-hidden/>}
      </li>)}
    </ul>}
  </div>
}
