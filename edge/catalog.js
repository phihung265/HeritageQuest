import {body,fail,notFound,result} from './http.js'
export const forbidden=()=>fail(403,'FORBIDDEN','Bạn không có quyền thực hiện thao tác này.')
const invalid=()=>fail(422,'INVALID','Vui lòng kiểm tra dữ liệu nhập.')
const stale=()=>fail(409,'STALE_REVISION','Dữ liệu đã thay đổi. Hãy tải lại.')
const owns=(actor,item)=>actor?.role==='ADMIN'||actor?.role==='ORGANIZER'&&item.ownerId===actor.userId
const text=(s,n,optional=false)=>{
  if(optional&&s==null)return ''
  if(typeof s!=='string'||(!optional&&!s.trim())||s.length>n)invalid()
  return s.trim()
}
const number=(x,max)=>{if(!Number.isFinite(x)||Math.abs(x)>max)invalid();return x}
const integer=(x,min,max)=>{if(!Number.isInteger(x)||x<min||x>max)invalid();return x}
const uuid=()=>crypto.randomUUID()
const active=p=>p.status==='ACTIVE'&&!p.hidden

export async function loadCatalog(db){
  const rows=(await db.prepare('SELECT kind,doc FROM catalog').all()).results
  const select=k=>rows.filter(r=>r.kind===k).map(r=>JSON.parse(r.doc))
  const points=select('point'),all=select('tour'),badges=select('badge')
  const tours=all.filter(t=>t.state==='PUBLISHED')
  const poi=id=>points.find(p=>p.poiId===id)
  const quest=id=>tours.flatMap(t=>t.quests).find(q=>q.questId===id)
  const route=id=>tours.find(t=>t.tourId===id)
  return {points,all,badges,tours,poi,quest,route}
}
export function explore({points,tours}){
  return result({
    places:points.filter(active).map(({poiId,name,description,latitude,longitude,imageUrl})=>({poiId,name,description,latitude,longitude,imageUrl})),
    tours:tours.map(({tourId,name,quests})=>({tourId,name,stops:quests.map(q=>q.poiId)})),toursAvailable:true
  })
}
export function view(actor,p){
  if(owns(actor,p))return p
  if(!active(p))return null
  const {story,ownerId,...visible}=p
  return visible
}
export async function edit(db,actor,req,path,url,c){
  const method=req.method,create=method==='POST',get=method==='GET',remove=method==='DELETE'
  const save=async(kind,id,item,original,guard='',args=[])=>{
    const json=JSON.stringify(item)
    const write=original?
      db.prepare("UPDATE catalog SET doc=? WHERE kind=? AND id=? AND doc=? "+guard).bind(json,kind,id,JSON.stringify(original),...args):
      db.prepare("INSERT OR IGNORE INTO catalog(kind,id,doc) VALUES(?,?,?)").bind(kind,id,json)
    if(!(await write.run()).meta.changes)stale()
    return result(item,original?200:201)
  }
  if(actor.role==='TOURIST')forbidden()
  if(path.startsWith('rewards/admin/')){
    if(actor.role!=='ADMIN')forbidden()
    const match=/^rewards\/admin\/badges(?:\/([A-Z][A-Z0-9_]{0,39}))?$/.exec(path)
    if(!match)notFound()
    const id=match[1]
    if(get&&!id)return result(c.badges)
    if(!(create&&!id||method==='PUT'&&id))notFound()
    const b=await body(req),old=c.badges.find(x=>x.code===id)
    if(id&&!old)notFound()
    if(typeof b.code!=='string'||!/^[A-Z][A-Z0-9_]{0,39}$/.test(b.code)||id&&id!==b.code||
       !['QUEST_COUNT','TOUR_COMPLETED'].includes(b.rule)||(b.rule==='TOUR_COMPLETED'&&b.threshold!==1)||typeof b.active!=='boolean')invalid()
    return save('badge',b.code,{code:b.code,name:text(b.name,100),description:text(b.description,500),
      active:b.active,threshold:integer(b.threshold,1,2147483647),rule:b.rule},old)
  }
  const rev=Number(url.searchParams.get('revision'))
  const point=/^pois(?:\/([A-Za-z0-9_-]{1,64}))?$/.exec(path)
  if(point){
    const id=point[1],old=c.poi(id)
    if(!(create&&!id||(method==='PUT'||remove)&&id))notFound()
    if(id&&!old)notFound()
    if(old&&!owns(actor,old))forbidden()
    const p=remove?{...old,hidden:true,revision:rev}:await body(req)
    if(old&&p.revision!==old.revision)stale()
    if(typeof p.poiId!=='string'||!/^[A-Za-z0-9_-]{1,64}$/.test(p.poiId)||id&&id!==p.poiId||
       !['ACTIVE','INACTIVE'].includes(p.status))invalid()
    const imageUrl=text(p.imageUrl,1000,true)
    if(imageUrl&&!/^\/images\/[a-zA-Z0-9_-]+\.(jpg|webp|png)$/.test(imageUrl))invalid()
    const story=text(p.story,3000,!old?.contentId)
    const item={poiId:p.poiId,name:text(p.name,150),description:text(p.description,1000,true),
      latitude:number(p.latitude,90),longitude:number(p.longitude,180),geofenceRadius:integer(p.geofenceRadius,1,5000),
      status:p.status,hidden:p.hidden===true,story,imageUrl,contentId:story?(old?.contentId??'cnt-'+uuid()):undefined,
      ownerId:old?.ownerId??actor.userId,revision:(old?.revision??0)+1}
    // Enforce availability in the same write as a hide/deactivate operation.
    const guard=!active(item)&&old
    return save('point',p.poiId,item,old,guard?
      "AND NOT EXISTS(SELECT 1 FROM catalog t,json_each(t.doc,'$.quests') q WHERE t.kind='tour' AND json_extract(t.doc,'$.state')='PUBLISHED' AND json_extract(q.value,'$.poiId')=?)":'',guard?[id]:[])
  }
  const tour=/^tours\/admin(?:\/([a-z0-9-]+)(\/publish)?)?$/.exec(path)
  if(!tour)notFound()
  const [,id,publish]=tour
  const list=c.all.filter(t=>t.state!=='ARCHIVED'&&owns(actor,t))
  if(get&&!id)return result(list)
  const old=c.all.find(t=>t.tourId===id)
  if(id&&(!old||old.state==='ARCHIVED'))notFound()
  if(old&&!owns(actor,old))forbidden()
  if(old&&old.state!=='DRAFT')fail(409,'TOUR_LOCKED','Hành trình đã xuất bản.')
  if(old&&(publish&&create||remove&&!publish)){
    if(rev!==old.revision)stale()
    if(publish&&!old.quests.length)fail(422,'EMPTY_TOUR','Hãy thêm chặng trước khi xuất bản.')
    return save('tour',id,{...old,state:publish?'PUBLISHED':'ARCHIVED',revision:rev+1},old,publish?
      "AND NOT EXISTS(SELECT 1 FROM json_each(catalog.doc,'$.quests') q LEFT JOIN catalog p ON p.kind='point' AND p.id=json_extract(q.value,'$.poiId') WHERE p.id IS NULL OR json_extract(p.doc,'$.status')!='ACTIVE' OR json_extract(p.doc,'$.hidden')=1)":'')
  }
  if(!(create&&!id||method==='PUT'&&id&&!publish))notFound()
  const t=await body(req)
  if(old&&t.revision!==old.revision)stale()
  if(!Array.isArray(t.quests)||t.quests.length>30)invalid()
  const seen=new Set()
  const quests=t.quests.map(q=>{
    if(!c.poi(q?.poiId)||seen.has(q.poiId))invalid()
    seen.add(q.poiId)
    return {poiId:q.poiId,expectedPoints:integer(q.expectedPoints,0,10000),questId:'quest-'+uuid(),active:true}
  })
  const tourId=id??'tour-'+uuid()
  return save('tour',tourId,{tourId,name:text(t.name,150),quests,revision:(old?.revision??0)+1,
    state:'DRAFT',ownerId:old?.ownerId??actor.userId},old)
}
