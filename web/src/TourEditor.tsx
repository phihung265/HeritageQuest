import {useEffect,useState,type FormEvent} from 'react'
import {ArrowDown, ArrowUp} from 'lucide-react'
import {api,errorText,RequestError,type Poi,type Tour} from './catalog'

type Stop={poiId:string;expectedPoints:number}
type RecordTour=Tour & {revision:number;state:'DRAFT'|'PUBLISHED';quests:Stop[]}
type Props={token:string;pois:Poi[];onPublish:(tour:Tour)=>void}
const path='tours/admin'

export function TourEditor({token,pois,onPublish}:Props) {
  const [list,setList]=useState<RecordTour[]>([])
  const [current,setCurrent]=useState<RecordTour>()
  const [name,setName]=useState('')
  const [stops,setStops]=useState<Stop[]>([])
  const [message,setMessage]=useState('')
  const [busy,setBusy]=useState(false)
  const [dirty,setDirty]=useState(false)
  const available=pois.filter(p=>!p.hidden&&p.status==='ACTIVE')
  function select(record?:RecordTour) {
    const copy=record?.state==='PUBLISHED'
    setCurrent(copy?undefined:record)
    setName(record?.name??'')
    setStops(record?.quests.map(({poiId,expectedPoints})=>({poiId,expectedPoints}))??[])
    setDirty(copy)
    setMessage(copy?'Bạn đang tạo bản sao. Tour đã xuất bản sẽ giữ nguyên.':'')
  }

  function discard(){return !dirty||window.confirm('Bỏ thay đổi chưa lưu?')}
  async function refresh(resetForm:boolean){
    setBusy(true)
    try {
      setList(await api<RecordTour[]>(token,path))
      if(resetForm)select()
    } catch(e){setMessage(errorText(e))}
    finally{setBusy(false)}
  }
  // A profile update renews the token while the same organizer is editing.
  useEffect(()=>{void refresh(false)},[token])
  function change(items:Stop[]){setDirty(true);setStops(items)}
  function move(i:number,j:number){
    const items=stops.slice()
    items.splice(j,0,...items.splice(i,1))
    change(items)
  }
  function update(i:number,value:Partial<Stop>){
    change(stops.map((s,n)=>i===n?{...s,...value}:s))
  }

  async function save(e:FormEvent){
    e.preventDefault()
    setBusy(true)
    try {
      const saved=await api<RecordTour>(token,current?path+'/'+current.tourId:path,{
        method:current?'PUT':'POST',body:JSON.stringify({name,quests:stops,revision:current?.revision})
      })
      setList([saved,...list.filter(t=>t.tourId!==saved.tourId)])
      select(saved)
      setMessage('Đã lưu bản nháp.')
    } catch(e){setMessage(errorText(e))}
    finally{setBusy(false)}
  }

  async function finish(publish:boolean){
    if(!current||!window.confirm(publish?'Xuất bản và khóa thứ tự chặng cho du khách?':'Xóa bản nháp này?'))return
    setBusy(true)
    try{
      const url=path+'/'+current.tourId+(publish?'/publish':'')+'?revision='+current.revision
      const result=publish?await publishDraft(current,url):await api<RecordTour>(token,url,{method:'DELETE'})
      const rest=list.filter(t=>t.tourId!==current.tourId)
      setList(publish?[result,...rest]:rest)
      if(publish)onPublish(result)
      select()
      setMessage(publish?'Đã xuất bản. Tour đã có trong danh sách hành trình.':'Đã xóa bản nháp.')
    }catch(e){setMessage(errorText(e))}
    finally{setBusy(false)}
  }

  async function publishDraft(draft:RecordTour,url:string){
    try {
      const result=await api<RecordTour>(token,url,{method:'POST'})
      if(result.tourId!==draft.tourId||result.state!=='PUBLISHED'||result.revision!==draft.revision+1)
        throw new RequestError(502,'Chưa xác nhận được kết quả xuất bản.')
      return result
    } catch(error) {
      // A lost response can follow a successful commit. Only read back the exact next revision.
      if(error instanceof RequestError&&error.status<500&&error.code!=='STALE_REVISION')throw error
      const records=await api<RecordTour[]>(token,path).catch(()=>[])
      const saved=records.find(t=>t.tourId===draft.tourId)
      if(saved?.state==='PUBLISHED'&&saved.revision===draft.revision+1)return saved
      throw error
    }
  }

  return <section id="routes" className="reward-panel editor">
    <h2>Quản lý tour và nhiệm vụ</h2>
    <div className="edit-layout">
      <div>
        <div className="point-list">
          {!busy&&!list.length&&<p>Chưa có tour</p>}
          {list.map(t=><button key={t.tourId} disabled={busy} aria-pressed={t.tourId===current?.tourId}
            onClick={()=>{if(discard())select(t)}}>{t.name}
            <small>{t.quests.length} chặng · {t.state==='DRAFT'?'Sửa bản nháp':'Đã xuất bản · Tạo bản sao'}</small></button>)}
        </div>
        <button disabled={busy} onClick={()=>{if(discard())select()}}>Tạo tour mới</button>
        <button disabled={busy} className="quiet" onClick={()=>{if(discard())void refresh(true)}}>Tải lại</button>
      </div>
      <form onSubmit={save}>
        <h3>{current?'Sửa bản nháp':'Tour mới'}</h3>
        <fieldset disabled={busy}>
          <label>Tên tour<input required maxLength={120} value={name} onChange={e=>{setName(e.target.value);setDirty(true)}}/></label>
          {stops.map((s,i)=><div className="stage" key={i}>
            <div className="coordinates">
              <label>Chặng {i+1}<select required value={s.poiId} onChange={e=>update(i,{poiId:e.target.value})}>
                <option value="">Chọn điểm</option>
                {s.poiId&&!available.some(p=>p.poiId===s.poiId)&&<option value={s.poiId}>{s.poiId} · Đã đóng</option>}
                {available.map(p=><option key={p.poiId} value={p.poiId} disabled={stops.some((o,j)=>j!==i&&o.poiId===p.poiId)}>{p.name}</option>)}
              </select></label>
              <label>Điểm<input type="number" required min="0" max="10000" value={Number.isNaN(s.expectedPoints)?'':s.expectedPoints}
                onChange={e=>update(i,{expectedPoints:e.target.valueAsNumber})}/></label>
            </div>
            <button type="button" className="secondary-action" disabled={!i} onClick={()=>move(i,i-1)}><ArrowUp/> Lên</button>
            <button type="button" className="secondary-action" disabled={i===stops.length-1} onClick={()=>move(i,i+1)}><ArrowDown/> Xuống</button>
            <button type="button" className="quiet" onClick={()=>change(stops.filter((_,j)=>i!==j))}>Bỏ chặng</button>
          </div>)}
          <button type="button" className="secondary-action" disabled={stops.length>=30||stops.length>=available.length}
            onClick={()=>change([...stops,{poiId:'',expectedPoints:50}])}>Thêm chặng</button>
          <button>Lưu bản nháp</button>
          {current&&<>
            <button type="button" disabled={dirty||!stops.length} onClick={()=>void finish(true)}>Xuất bản</button>
            <button type="button" className="quiet" onClick={()=>void finish(false)}>Xóa bản nháp</button>
          </>}
        </fieldset>
        <p role="status">{message}</p>
      </form>
    </div>
  </section>
}
