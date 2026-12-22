import {useCallback,useEffect,useMemo,useRef,useState,type ReactNode} from 'react'
import {ArrowRight,ArrowUpRight,LoaderCircle,MapPinned,Search,X} from 'lucide-react'
import {Footer,Header} from './Shell'
import {Album} from './Album'
import {TravelArt} from './TravelArt'
import {OverviewMap} from './OverviewMap'
import {useDiscovery,type Place,type Preview} from './discovery'

const instructions=[
  ['Chọn hành trình','Chọn một tuyến và nhấn “Tham gia hành trình” để xem chặng đầu tiên'],
  ['Check-in tại di tích','Đến vùng đánh dấu trên bản đồ, lấy vị trí rồi nhấn “Check-in”'],
  ['Đọc hoặc nghe câu chuyện','Xem bài đọc của chặng vừa hoàn thành hoặc mở lại trong Thư viện'],
  ['Nhận huy hiệu','Theo dõi điểm và huy hiệu đã nhận trong Phần thưởng']
] as const
const fold=(text:string)=>text.toLowerCase().normalize('NFD').replace(/\p{Mark}/gu,'').replaceAll('đ','d')
const noPlaces:Place[]=[]
const noTours:Preview[]=[]

type Panel='guide'|{poiId:string}|{tourId:string}
type Props={
  busy:boolean; message:string; account:ReactNode
  start:(tourId?:string)=>void
  resume?:()=>void
}

export function Explore({busy,message,account,start,resume}:Props) {
  const {catalog,failed,retry}=useDiscovery()
  const places=catalog?.places??noPlaces
  const tours=catalog?.tours??noTours
  const slides=useMemo(()=>Array.from(new Set([...tours.map(t=>t.stops[0]),...places])),[places,tours])
  const [selected,select]=useState('')
  const [expanded,expand]=useState(false)
  const index=Math.max(0,slides.findIndex(p=>p.poiId===selected))
  const current=slides[index]
  const featured=tours.find(t=>t.stops.includes(current))
  const [panel,show]=useState<Panel|null>(null)
  const [query,search]=useState('')
  const searchBox=useRef<HTMLInputElement>(null)
  const [focus,setFocus]=useState<{id:string}>()
  const dialog=useRef<HTMLDialogElement>(null)
  const inspect=useCallback((p:Place)=>show({poiId:p.poiId}),[])
  const point=panel&&panel!=='guide'&&'poiId' in panel?places.find(p=>p.poiId===panel.poiId):undefined
  const tour=panel&&panel!=='guide'&&'tourId' in panel?tours.find(t=>t.tourId===panel.tourId):undefined
  const term=fold(query.trim())
  const matches=term?places.filter(p=>fold(p.name).includes(term)):places
  const related=point?tours.filter(t=>t.stops.includes(point)):[]
  const unavailable=failed||catalog?.toursAvailable===false

  useEffect(()=>{
    if(panel){
      if(!dialog.current?.open)dialog.current?.showModal()
      if(dialog.current)dialog.current.scrollTop=0
    }else dialog.current?.close()
  },[panel])
  function onMap(p:Place){
    show(null)
    setFocus({id:p.poiId})
    requestAnimationFrame(()=>document.getElementById('ban-do')?.scrollIntoView())
  }
  const action=(route?:Preview)=><button className="primary-action launch" disabled={busy} aria-busy={busy}
    onClick={()=>!route&&resume?resume():start(route?.tourId)}>
    {!route&&resume?'Trở lại hành trình':'Vào trải nghiệm'}{busy?<LoaderCircle className="spinner" aria-hidden/>:<ArrowRight/>}
  </button>
  return <>
    <Header ready={!!catalog||failed} links={[['top','Khám phá'],['hanh-trinh','Hành trình'],['dia-diem','Địa điểm'],['ban-do','Bản đồ di sản']]}>
      {account}
    </Header>
    <main className="explore">
      <section className="hero" aria-labelledby="headline">
        <div className="wrap hero-inside">
          <div className="intro">
            <h1 id="headline">Khám phá<br/>di sản Hà Nội</h1>
            <p className="invitation">Đi bộ qua từng di tích, check-in để nghe chuyện xưa và sưu tầm huy hiệu trên đường đi</p>
            <div className="hero-actions">
              {!resume&&current&&!featured&&catalog?.toursAvailable?
                <button className="primary-action launch" onClick={()=>inspect(current)}>Xem địa điểm <ArrowRight/></button>:
                action(resume?undefined:featured)}
              <button className="how quiet" onClick={()=>show('guide')}>Cách chơi</button>
            </div>
            {!panel&&<p role="status">{message}</p>}
          </div>
        </div>
        <Album index={index} select={select} places={slides} inspect={inspect} suspended={!!panel||busy}/>
      </section>
      <section id="hanh-trinh" tabIndex={-1} className="wrap explore-section destinations">
        <div className="section-heading">
          <h2>Hành trình nổi bật</h2>
          <a href="#ban-do"><MapPinned/> Xem bản đồ</a>
        </div>
        {unavailable?<p role="status">
          {failed?catalog?'Chưa cập nhật được danh sách. Bạn đang xem lần tải gần nhất.':'Chưa tải được địa điểm và hành trình.':
            'Chưa tải được hành trình. Bạn vẫn có thể xem các địa điểm.'} <button className="secondary-action" onClick={retry}>Thử lại</button>
        </p>:!catalog?<p role="status">Đang tải hành trình…</p>:!tours.length&&<p>Chưa có hành trình đang mở</p>}
        <div className="journey-list">
          {(expanded?tours:tours.slice(0,3)).map(t=><button className="postcard" key={t.tourId} onClick={()=>show(t)}>
            <TravelArt place={t.stops[0]}/>
            <span className="listing">
              <span className="postcard-title">{t.name}</span>
              <span className="route-meta">{t.stops.length} chặng · {t.name===t.stops[0].name?'Đến '+t.stops.at(-1)?.name:'Từ '+t.stops[0].name}</span>
            </span>
            <ArrowUpRight/>
          </button>)}
        </div>
        {tours.length>3&&<button className="secondary-action more-tours" aria-expanded={expanded}
          onClick={()=>expand(!expanded)}>{expanded?'Thu gọn':'Xem tất cả '+tours.length+' hành trình'}</button>}
      </section>
      <section id="dia-diem" className="wrap explore-section">
        <div className="section-heading place-heading">
          <h2>Địa điểm tham quan {catalog&&<small aria-live="polite">({term?matches.length+'/':''}{places.length})</small>}</h2>
          <label className="search-places"><Search/><input ref={searchBox} aria-label="Tìm địa điểm" type="search" placeholder="Tìm địa điểm"
            value={query} onChange={e=>search(e.target.value)}/></label>
        </div>
        {catalog&&!matches.length&&<div className="place-empty">
          <p role="status">{places.length?'Không tìm thấy địa điểm phù hợp.':'Chưa có địa điểm đang mở.'}</p>
          {!!places.length&&<button className="secondary-action" onClick={()=>{
            search('')
            searchBox.current?.focus()
          }}>Xem tất cả địa điểm</button>}
        </div>}
        <div className="place-list">{matches.map(p=>
          <button className="entry" key={p.poiId} onClick={()=>inspect(p)}>
            <TravelArt place={p}/>
            <span className="place-title">{p.name}<ArrowUpRight/></span>
            <span className="place-summary">{p.description}</span>
          </button>
        )}</div>
      </section>
      <OverviewMap places={places} inspect={inspect} focus={focus}/>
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
        </>:tour?<>
          <TravelArt place={tour.stops[0]} className="preview-photo"/>
          <p className="route-meta">{tour.stops.length} chặng</p>
          <h2 id="dialog-title">{tour.name}</h2>
          <ol className="preview-stops trail">{tour.stops.map((p,i)=><li key={i}><span className="number">{i+1}</span>
            <button className="quiet stop-link" onClick={()=>inspect(p)}>{p.name}</button></li>)}</ol>
          {action(tour)}
        </>:point?<>
          <TravelArt place={point} className="preview-photo"/>
          <h2 id="dialog-title">{point.name}</h2>
          <p className="description">{point.description}</p>
          <button className="quiet map-link" onClick={()=>onMap(point)}><MapPinned/>Xem trên bản đồ</button>
          {related.map(t=><div className="related" key={t.tourId}>
            <button className="quiet route-link" onClick={()=>show(t)}>{t.name}<ArrowUpRight/></button>
            <p className="route-meta">Chặng {t.stops.indexOf(point)+1} trong {t.stops.length} chặng</p>
            {action(t)}
          </div>)}
          {!related.length&&<p className="route-meta">{catalog?.toursAvailable?'Địa điểm này chưa thuộc hành trình đang mở':'Chưa tải được hành trình liên quan'}</p>}
        </>:panel&&<h2 id="dialog-title">Địa điểm hoặc hành trình không còn hiển thị</h2>}
        <p role="status">{message}</p>
      </div>
    </dialog>
  </>
}
