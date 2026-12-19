import {useEffect, useRef, useState, type ReactNode} from 'react'
import {ArrowUp, Menu, X} from 'lucide-react'

export function Brand() {
  return <a className="brand" href="#top"><img src="/pavilion.svg" alt="" width="44" height="42"/>
    <span>HeritageQuest</span></a>
}

type Link = [string,string]
export function Header({links,children,browse,blocked}:{links:Link[];children:ReactNode;browse?:()=>void;blocked?:boolean}){
  const [open,setOpen]=useState(false)
  const [current,setCurrent]=useState(links[0][0])
  const menu=useRef<HTMLButtonElement>(null)
  useEffect(()=>{
    if(open) document.querySelector<HTMLAnchorElement>('#menu a')?.focus()
  },[open])
  const ids=links.map(([id])=>id).join(' ')
  useEffect(()=>{
    const anchors=ids.split(' ').map(id=>document.getElementById(id))
    function update(){
      const last=window.innerHeight+window.scrollY>=document.documentElement.scrollHeight-4
      const match=anchors.filter(el=>el&&(last||el.getBoundingClientRect().top<window.innerHeight*.36)).pop()
      setCurrent((match||anchors[0])?.id??'')
    }
    update()
    window.addEventListener('scroll',update,{passive:true})
    return ()=>window.removeEventListener('scroll',update)
  },[ids])

  return <header className="site-header" id="top" onKeyDown={e=>{
    if(e.key==='Escape'&&open){setOpen(false);menu.current?.focus()}
  }}>
    <div className="wrap header-inner">
      <Brand/>
      <nav id="menu" className={open?'menu-open':''} aria-label="Điều hướng chính"
        onBlur={e=>{
          if(e.relatedTarget&&!e.currentTarget.contains(e.relatedTarget)&&e.relatedTarget!==menu.current)setOpen(false)
        }}>
        {browse&&<button className="quiet browse" disabled={blocked} onClick={browse}>Khám phá</button>}
        {links.map(([id,name])=><a key={id} href={'#'+id} onClick={()=>setOpen(false)}
          aria-current={current===id?'location':undefined}>{name}</a>)}
      </nav>
      <div className="account" onClick={()=>setOpen(false)}>{children}</div>
      <button className="menu-toggle icon-btn" ref={menu} onClick={()=>setOpen(!open)} aria-controls="menu"
        aria-expanded={open} aria-label={open?'Đóng menu':'Mở menu'}>{open?<X/>:<Menu/>}</button>
    </div>
    {open&&<button className="menu-shade" aria-label="Đóng điều hướng" onClick={()=>setOpen(false)}/>}
  </header>
}

export function Footer(){
  return <footer><div className="wrap">
    <Brand/>
    <a href="/images/credits.html" target="_blank" rel="noreferrer">Nguồn ảnh và bản đồ</a>
    <a href="#top" className="to-top">Đầu trang <ArrowUp/></a>
  </div></footer>
}
