import {useState, type FormEvent} from 'react'
import {api,errorText,type Poi} from './catalog'

type Props = {token:string; pois:Poi[]; onChange:(pois:Poi[])=>void}

export function PoiEditor({token,pois,onChange}:Props) {
  // Keep the revision that populated the form, even if switching tours refreshes the list.
  const [current,setCurrent]=useState<Poi>()
  const id=current?.poiId??''
  const [busy,setBusy]=useState(false)
  const [message,setMessage]=useState('')
  const [query,setQuery]=useState('')
  const [dirty,setDirty]=useState(false)
  const [formVersion,setFormVersion]=useState(0)
  const visible=pois.filter(p=>(p.name+' '+p.poiId).toLocaleLowerCase('vi').includes(query.trim().toLocaleLowerCase('vi')))

  function discard(){return !dirty||window.confirm('Bỏ thay đổi chưa lưu của điểm tham quan?')}
  function select(point?:Poi){
    if(!discard())return
    setCurrent(point)
    setDirty(false)
    setMessage('')
    setFormVersion(v=>v+1)
  }

  async function refresh(){
    if(!discard())return
    setBusy(true)
    try {
      const items=await api<Poi[]>(token,'pois')
      onChange(items)
      setCurrent(items.find(p=>p.poiId===id))
      setFormVersion(v=>v+1)
      setDirty(false)
      setMessage('Đã tải lại danh sách.')
    }catch(e){setMessage(errorText(e))}
    finally {setBusy(false)}
  }

  async function save(e:FormEvent<HTMLFormElement>){
    e.preventDefault()
    const form=new FormData(e.currentTarget)
    const draft={
      poiId:form.get('poiId'), name:form.get('name'), description:form.get('description'),
      latitude:Number(form.get('latitude')), longitude:Number(form.get('longitude')),
      geofenceRadius:Number(form.get('geofenceRadius')), status:form.get('status'),
      revision:current?.revision, story:form.get('story')||undefined,
      imageUrl:form.get('imageUrl'),hidden:form.has('hidden')
    }
    setBusy(true)
    try{
      const saved=await api<Poi>(token,current?'pois/'+id:'pois',{
        method:current?'PUT':'POST',body:JSON.stringify(draft)
      })
      onChange([...pois.filter(p=>p.poiId!==saved.poiId),saved].sort((a,b)=>a.poiId.localeCompare(b.poiId)))
      setCurrent(saved)
      setDirty(false)
      setMessage('Đã lưu '+saved.name+'.')
    } catch(e){setMessage(errorText(e))}
    finally {setBusy(false)}
  }

  return <section id="points" className="reward-panel editor">
    <h2>Quản lý điểm tham quan</h2>
    <div className="edit-layout">
      <div>
        <label>Tìm theo tên hoặc mã<input type="search" value={query} onChange={e=>setQuery(e.target.value)}/></label>
        <div className="point-list">
          {visible.map(p=><button key={p.poiId} disabled={busy||!p.ownerId} aria-pressed={p.poiId===id}
            onClick={()=>select(p)}>{p.name}
            <small>{p.poiId} · {p.hidden?'Đã ẩn':p.status==='ACTIVE'?'Đang mở':'Tạm đóng'}{!p.ownerId?' · Chỉ xem':''}</small></button>)}
          {!visible.length&&<p>Không tìm thấy điểm phù hợp</p>}
        </div>
        <button disabled={busy} onClick={()=>select()}>Thêm điểm</button>
        <button disabled={busy} className="quiet" onClick={refresh}>Tải lại</button>
      </div>
      <form onSubmit={save} onChange={()=>setDirty(true)} key={id+'-'+current?.revision+'-'+formVersion}>
        <h3>{current?'Cập nhật '+current.name:'Điểm mới'}</h3>
        <fieldset disabled={busy}>
          <div className="coordinates">
            <label>Mã điểm<input name="poiId" required pattern="[A-Za-z0-9_\-]{1,64}" readOnly={!!current} defaultValue={id}/></label>
            <label>Tên<input name="name" required maxLength={120} defaultValue={current?.name}/></label>
          </div>
          <label>Giới thiệu<textarea name="description" required maxLength={1200} defaultValue={current?.description}/></label>
          <div className="coordinates">
            <label>Vĩ độ<input type="number" min="-90" max="90" step="any" required name="latitude" defaultValue={current?.latitude}/></label>
            <label>Kinh độ<input type="number" min="-180" max="180" step="any" required name="longitude" defaultValue={current?.longitude}/></label>
          </div>
          <div className="coordinates">
            <label>Bán kính (m)<input type="number" required min="1" max="5000" name="geofenceRadius" defaultValue={current?.geofenceRadius??50}/></label>
            <label>Trạng thái<select name="status" defaultValue={current?.status??'ACTIVE'}>
              <option value="ACTIVE">Đang mở</option><option value="INACTIVE">Tạm đóng</option>
            </select></label>
          </div>
          <label>Ảnh đại diện<input name="imageUrl" maxLength={1000} defaultValue={current?.imageUrl??''}/></label>
          <label>Bài đọc sau khi mở khóa<textarea name="story" rows={4} required={!!current?.contentId} maxLength={3000} defaultValue={current?.story??''}/></label>
          {current&&<label><input type="checkbox" name="hidden" defaultChecked={current.hidden}/> Ẩn điểm với du khách</label>}
          <button>Lưu điểm</button>
        </fieldset>
        <p role="status">{message}</p>
      </form>
    </div>
  </section>
}
