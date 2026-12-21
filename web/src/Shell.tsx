import {useEffect, useLayoutEffect, useRef, useState, type ReactNode} from 'react'
import {ArrowUp} from 'lucide-react'

export function Brand() {
  return <a className="brand" href="#top"><img src="/pavilion.svg" alt="" width="44" height="42"/>
    <span>HeritageQuest</span></a>
}

type Link = [string,string]
export function Header({links,children,browse,blocked,ready=true}:{
  links:Link[];children:ReactNode;browse?:()=>void;blocked?:boolean;ready?:boolean
}){
  const [open,setOpen]=useState(false)
  const [current,setCurrent]=useState(links[0][0])
  const menu=useRef<HTMLButtonElement>(null)
  const nav=useRef<HTMLElement>(null)
  function dismiss(){
    setOpen(false)
    menu.current?.focus({preventScroll:true})
  }
  useEffect(()=>{
    if(!open)return
    nav.current?.querySelector<HTMLAnchorElement>('a')?.focus({preventScroll:true})
    const overflow=document.body.style.overflow
    document.body.style.overflow='hidden'
    function resize(){if(!menu.current?.offsetWidth)setOpen(false)}
    window.addEventListener('resize',resize)
    return ()=>{document.body.style.overflow=overflow;window.removeEventListener('resize',resize)}
  },[open])
  const ids=links.map(([id])=>id).join(' ')
  useLayoutEffect(()=>{
    // Wait for the cards above the destination to occupy their final space.
    const fragment=location.hash.slice(1)
    if(ready&&ids.split(' ').includes(fragment))
      document.getElementById(fragment)?.scrollIntoView({behavior:'instant'})
  },[ready,ids])
  useLayoutEffect(()=>{
    const anchors=ids.split(' ').map(id=>document.getElementById(id))
    function update(){
      const last=scrollY>4&&innerHeight+scrollY>=document.documentElement.scrollHeight-4
      const match=anchors.filter(el=>el&&(last||el.getBoundingClientRect().top<Math.max(100,innerHeight*.32))).pop()
      setCurrent((scrollY<=4?anchors[0]:match||anchors[0])?.id??'')
    }
    update()
    const observer=new ResizeObserver(update)
    observer.observe(document.body)
    window.addEventListener('resize',update)
    window.addEventListener('scroll',update,{passive:true})
    window.addEventListener('hashchange',update)
    return ()=>{
      observer.disconnect()
      window.removeEventListener('resize',update)
      window.removeEventListener('scroll',update)
      window.removeEventListener('hashchange',update)
    }
  },[ids])
  useLayoutEffect(()=>{
    const bar=nav.current!
    const active=bar.querySelector<HTMLAnchorElement>('a[aria-current]')
    if(!active)return
    function measure(){
      bar.style.setProperty('--link-offset',active!.offsetLeft+'px')
      bar.style.setProperty('--link-width',String(active!.offsetWidth))
    }
    measure()
    const observer=new ResizeObserver(measure)
    observer.observe(bar)
    observer.observe(active)
    return ()=>observer.disconnect()
  },[current,ids])

  return <><div id="top"/><header className="site-header" onKeyDown={e=>{
    if(e.key==='Escape'&&open)dismiss()
  }}>
    <div className="wrap header-inner">
      <Brand/>
      <nav ref={nav} id="menu" className={open?'menu-open':''} aria-label="Điều hướng chính"
        onBlur={e=>{
          if(e.relatedTarget&&!e.currentTarget.contains(e.relatedTarget)&&e.relatedTarget!==menu.current)setOpen(false)
        }}>
        {browse&&<button className="quiet browse" disabled={blocked} onClick={browse}>Khám phá</button>}
        {links.map(([id,name])=><a key={id} href={'#'+id} onClick={e=>{
          if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return
          setOpen(false)
          const target=document.getElementById(id)
          if(target){target.tabIndex=-1;target.focus({preventScroll:true})}
        }}
          aria-current={current===id?'location':undefined}>{name}</a>)}
      </nav>
      <div className="account" onClick={()=>setOpen(false)}>{children}</div>
      <button className="menu-toggle icon-btn" ref={menu} onClick={()=>setOpen(!open)} aria-controls="menu"
        aria-expanded={open} aria-label={open?'Đóng menu':'Mở menu'}><span aria-hidden/></button>
    </div>
    {open&&<button className="menu-shade" aria-label="Đóng điều hướng" onClick={dismiss}/>}
  </header></>
}

export function Footer(){
  return <footer><div className="wrap">
    <Brand/>
    <a href="/images/credits.html" target="_blank" rel="noreferrer">Nguồn ảnh và bản đồ</a>
    <a href="#top" className="to-top">Đầu trang <ArrowUp/></a>
  </div></footer>
}
