import {body,digest,notFound,fail,result} from './http.js'
function distance(lat,lon,point){
  const r=Math.PI/180
  const a=Math.sin((lat-point.latitude)*r/2)**2+Math.cos(lat*r)*Math.cos(point.latitude*r)*Math.sin((lon-point.longitude)*r/2)**2
  return 12742000*Math.asin(Math.min(1,Math.sqrt(a)))
}
async function verify(req,db,player,{route,poi}){
  const {tourId,questId,latitude,longitude,accuracy,capturedAt}=await body(req)
  const tour=route(tourId)
  const idx=tour?.quests.findIndex(q=>q.questId===questId)??-1
  if(idx<0)notFound()
  const key=req.headers.get('Idempotency-Key')
  if(!key||!/^[0-9a-f-]{36}$/.test(key))fail(400,'MISSING_KEY','Vui lòng gửi lại lượt check-in.')
  const hash=await digest(JSON.stringify([tourId,questId,latitude,longitude,accuracy,capturedAt]))
  const replay=await db.prepare('SELECT quest,request_hash,distance_m FROM visits WHERE player=? AND attempt=?').bind(player,key).first()
  if(replay&&(replay.quest!==questId||(replay.request_hash&&replay.request_hash!==hash)))fail(409,'KEY_REUSED','Lượt này đã được dùng cho chặng khác.')
  const q=tour.quests[idx], point=poi(q.poiId)
  if(![latitude,longitude,accuracy].every(Number.isFinite)||Math.abs(latitude)>90||Math.abs(longitude)>180||accuracy<0||accuracy>50)
    fail(422,'GPS_INACCURATE','Cần vị trí có sai số tối đa 50 m.')
  const meters=distance(latitude,longitude,point)
  if(meters>point.geofenceRadius)fail(422,'OUTSIDE_GEOFENCE','Bạn đang ở ngoài vùng check-in. Hãy đến gần di tích hơn.')
  if(replay)return result({distance:replay.distance_m??meters})
  if(typeof capturedAt!=='string')fail(422,'GPS_EXPIRED','Hãy lấy lại vị trí và thử lại.')
  const age=Date.now()-Date.parse(capturedAt)
  if(!Number.isFinite(age)||age< -15000||age>120000)fail(422,'GPS_EXPIRED','Hãy lấy lại vị trí và thử lại.')
  // SQLite evaluates the join, step order and uniqueness in a single write.
  const saved=await db.prepare(`INSERT OR IGNORE INTO visits(player,tour,quest,points,checked_at,attempt,request_hash,distance_m)
    SELECT player,tour,?,?,?,?,?,? FROM journeys WHERE player=? AND tour=?
    AND (SELECT COUNT(*) FROM visits WHERE player=? AND tour=?)=?`)
    .bind(questId,q.expectedPoints,new Date().toISOString(),key,hash,meters,player,tourId,player,tourId,idx).run()
  if(!saved.meta.changes){
    const prior=await db.prepare('SELECT attempt,request_hash,distance_m FROM visits WHERE player=? AND quest=?').bind(player,questId).first()
    if(prior?.attempt===key){
      if(prior.request_hash&&prior.request_hash!==hash)fail(409,'KEY_REUSED','Nội dung gửi lại đã thay đổi.')
      return result({distance:prior.distance_m??meters})
    }
    if(prior)fail(409,'QUEST_COMPLETED','Bạn đã hoàn thành chặng này.')
    fail(409,'OUT_OF_ORDER','Hãy tham gia hành trình và hoàn thành các chặng theo thứ tự.')
  }
  return result({distance:meters})
}

function completed(t,visits){
  return t.quests.every(q=>visits.some(v=>v.quest===q.questId))
}
function journal(t,visits,joined,page,{quest,poi}){
  const items=[]
  if(joined)items.push({title:'Tham gia hành trình',detail:t.name,createdAt:joined.joined_at})
  for(const v of visits.filter(v=>v.tour===t.tourId).reverse()){
    const p=poi(quest(v.quest).poiId)
    items.push({title:'Check-in tại '+p.name,detail:'Nhận '+v.points+' điểm và mở bài đọc.',createdAt:v.checked_at})
  }
  if(completed(t,visits))items.push({title:'Hoàn thành hành trình',detail:t.name,createdAt:items.at(-1).createdAt})
  return {items:items.reverse().slice(page*6,page*6+6),totalPages:Math.ceil(items.length/6)}
}
export {journal,verify,completed}
