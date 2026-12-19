import {useEffect, useRef, useState, type ReactNode} from 'react'
import L from 'leaflet'
import {ArrowRight, ArrowUpRight, ChevronDown, MapPinned, X} from 'lucide-react'
import {Footer,Header} from './Shell'

// Public previews of the three sample tours. Private content is fetched only after sign-in.
const journeys = [
  {id:'tour-101',name:'Văn Miếu – Quốc Tử Giám',image:'003',label:'Văn Miếu',coords:[21.0285866,105.8358909],
    stops:['Khuê Văn Các','Nhà bia Tiến sĩ','Văn Miếu Môn','Khu Thái Học']},
  {id:'tour-102',name:'Hoàng thành Thăng Long',image:'012',label:'Hoàng thành',coords:[21.0364,105.8400],
    stops:['Điện Kính Thiên','Cột cờ Hà Nội','Hậu Lâu']},
  {id:'tour-103',name:'Chùa Một Cột',image:'021',label:'Chùa Một Cột',coords:[21.0359,105.8336],
    stops:['Chùa Một Cột','Tháp đá']}
] satisfies {id:string;name:string;image:string;coords:L.LatLngTuple;label:string;stops:string[]}[]
type Preview = typeof journeys[number]

function OverviewMap({preview}:{preview:(tour:Preview)=>void}) {
  const box=useRef<HTMLDivElement>(null)
  const [failed,setFailed]=useState(false)
  useEffect(()=>{
    const el=box.current!
    let map:L.Map|undefined
    const observer=new IntersectionObserver(entries=>{
      if(!entries.some(e=>e.isIntersecting)||map)return
      observer.disconnect()
      map=L.map(el,{scrollWheelZoom:false,zoomAnimation:false,fadeAnimation:false})
      L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
        attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
      }).on('tileerror',()=>setFailed(true)).addTo(map)
      journeys.forEach((tour,i)=>{
        const marker=L.divIcon({className:'map-stop',html:'<span>'+(i+1)+'</span>',iconSize:[36,36]})
        L.marker(tour.coords,{title:tour.name,icon:marker}).addTo(map!)
          .bindTooltip(tour.label,{permanent:true,direction:'bottom',offset:[0,20]})
          .on('click',()=>preview(tour))
      })
      function frame(){map?.fitBounds(L.latLngBounds(journeys.map(t=>t.coords)),{padding:[50,68],animate:false})}
      frame()
      map.on('resize',frame)
    },{rootMargin:'200px'})
    observer.observe(el)
    return ()=>{observer.disconnect();map?.remove()}
  },[preview])
  return <section id="ban-do" className="wrap explore-section">
    <h2>Bản đồ di sản</h2>
    {failed&&<p role="status">Chưa tải được nền bản đồ. Bạn vẫn có thể chọn điểm đánh dấu.</p>}
    <div ref={box} className="map overview" aria-label="Điểm bắt đầu các hành trình"/>
  </section>
}

const instructions=[
  ['Chọn hành trình','Chọn một tuyến và nhấn “Tham gia hành trình” để xem chặng đầu tiên'],
  ['Check-in tại di tích','Đến vùng đánh dấu trên bản đồ, lấy vị trí rồi nhấn “Check-in”'],
  ['Đọc hoặc nghe câu chuyện','Xem bài đọc của chặng vừa hoàn thành hoặc mở lại trong Thư viện'],
  ['Nhận huy hiệu','Theo dõi điểm và huy hiệu đã nhận trong Phần thưởng']
] as const

type Props={
  guest:boolean; busy:boolean; message:string; tokenForm:(tourId?:string)=>ReactNode; invited:boolean
  start:(tourId?:string)=>void
}
export function Explore({guest,busy,message,tokenForm,invited,start}:Props) {
  const [panel,show]=useState<Preview|'guide'|null>(null)
  const dialog=useRef<HTMLDialogElement>(null)
  const login=useRef<HTMLDetailsElement>(null)
  const [target,setTarget]=useState<string>()
  useEffect(()=>{
    if(panel)dialog.current?.showModal()
    else dialog.current?.close()
  },[panel])
  useEffect(()=>{
    function outside(e:PointerEvent){
      if(login.current&&!login.current.contains(e.target as Node))login.current.open=false
    }
    document.addEventListener('pointerdown',outside)
    return ()=>document.removeEventListener('pointerdown',outside)
  },[])

  function begin(tourId?:string){
    if(guest){start(tourId);return}
    setTarget(tourId)
    show(null)
    requestAnimationFrame(()=>{
      if(!login.current)return
      login.current.open=true
      login.current.querySelector('input')?.focus()
    })
  }
  const action=(tour?:Preview)=><button className="primary-action launch" disabled={busy} onClick={()=>begin(tour?.id)}>
    {busy?'Đang kết nối…':guest?'Vào trải nghiệm':'Đăng nhập để bắt đầu'}<ArrowRight/>
  </button>

  return <>
    <Header links={[['top','Khám phá'],['hanh-trinh','Hành trình'],['ban-do','Bản đồ di sản']]}>
      <details ref={login} open={invited||undefined} className="sign-in" onKeyDown={e=>{
        if(e.key==='Escape'){e.currentTarget.open=false;e.currentTarget.querySelector('summary')?.focus()}
      }}>
        <summary>Đăng nhập <ChevronDown/></summary>
        <div className="login-box">
          <h2>Đăng nhập</h2>
          {target&&<p>{journeys.find(t=>t.id===target)?.name}</p>}
          {tokenForm(target)}
          <p role="status">{message}</p>
        </div>
      </details>
    </Header>
    <main className="explore">
      <section className="hero" aria-labelledby="headline">
        <div className="wrap hero-inside">
          <div className="intro">
            <h1 id="headline">Khám phá<br/>di sản Hà Nội</h1>
            <p className="invitation">Đi bộ qua từng di tích, check-in để nghe chuyện xưa và sưu tầm huy hiệu trên đường đi</p>
            <div className="hero-actions">
              {action()}
              <button className="how quiet" onClick={()=>show('guide')}>Cách chơi</button>
            </div>
            {guest&&!panel&&<p role="status">{message}</p>}
          </div>
        </div>
        <figure className="painting">
          <img src="/images/van-mieu.png" alt="Tranh màu nước Khuê Văn Các bên hồ sen" width="1881" height="836"/>
          <figcaption>
            <button className="hotspot quiet" onClick={()=>show(journeys[0])}>Khuê Văn Các <ArrowUpRight/></button>
          </figcaption>
        </figure>
      </section>
      <section id="hanh-trinh" className="wrap explore-section destinations">
        <div className="section-heading">
          <h2>Hành trình nổi bật</h2>
          <a href="#ban-do"><MapPinned/> Xem bản đồ</a>
        </div>
        <div className="journey-list">
          {journeys.map(t=><button className="postcard" key={t.id} onClick={()=>show(t)}>
            <img src={'/images/poi-'+t.image+'.jpg'} alt=""/>
            <span className="listing">
              <span className="postcard-title">{t.name}</span>
              <span className="route-meta">{t.stops.length} chặng · {t.name===t.stops[0]?'Đến '+t.stops.at(-1):'Từ '+t.stops[0]}</span>
            </span>
            <ArrowUpRight/>
          </button>)}
        </div>
      </section>
      <OverviewMap preview={show}/>
    </main>
    <Footer/>
    <dialog ref={dialog} className="preview" aria-labelledby="dialog-title"
      onCancel={()=>show(null)} onClick={e=>{if(e.target===dialog.current)show(null)}}>
      <div className="sheet">
        <button className="icon-btn close" aria-label="Đóng" onClick={()=>show(null)}><X/></button>
        {panel==='guide'?<>
          <h2 id="dialog-title">Cách chơi</h2>
          <ol className="guide trail">{instructions.map(([title,desc],i)=>
            <li key={title}><span className="number">{i+1}</span><div><strong>{title}</strong><p>{desc}</p></div></li>)}</ol>
          <button className="primary-action" onClick={()=>{show(null);location.hash='hanh-trinh'}}>Chọn hành trình <ArrowRight/></button>
        </>:panel&&<>
          <img className="preview-photo" src={'/images/poi-'+panel.image+'.jpg'} alt=""/>
          <p className="route-meta">{panel.stops.length} chặng</p>
          <h2 id="dialog-title">{panel.name}</h2>
          <ol className="preview-stops trail">{panel.stops.map((stop,i)=><li key={stop}><span className="number">{i+1}</span><span>{stop}</span></li>)}</ol>
          {action(panel)}
          <p role="status">{message}</p>
        </>}
      </div>
    </dialog>
  </>
}
