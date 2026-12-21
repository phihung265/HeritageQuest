import {body,digest,notFound,fail,result} from './http.js'
function distance(lat,lon,point){
  const r=Math.PI/180
  const a=Math.sin((lat-point.latitude)*r/2)**2+Math.cos(lat*r)*Math.cos(point.latitude*r)*Math.sin((lon-point.longitude)*r/2)**2
  return 12742000*Math.asin(Math.min(1,Math.sqrt(a)))
}
export async function verify(req,db,player,{route,poi}){
  const sample=await body(req)
  // Match the strict SQL Check-in DTO. Simulator samples never belong in the ledger.
  if(Object.keys(sample).some(k=>!['tourId','questId','latitude','longitude','accuracy','capturedAt'].includes(k)))
    fail(400,'INVALID_SAMPLE','Chỉ chấp nhận mẫu GPS thiết bị.')
  const {tourId,questId,latitude,longitude,accuracy,capturedAt}=sample
  const tour=route(tourId)
  const idx=tour?.quests.findIndex(q=>q.questId===questId)??-1
  if(idx<0)notFound()
  const key=req.headers.get('Idempotency-Key')?.toLowerCase()
  if(!key||!/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(key))
    fail(400,'MISSING_KEY','Mỗi lượt check-in cần một mã UUID v4.')
  const q=tour.quests[idx],point=poi(q.poiId)
  const hash=await digest(JSON.stringify([tourId,questId,latitude,longitude,accuracy,capturedAt]))
  const prior=()=>db.prepare('SELECT quest,checkin_id,request_hash,distance_m FROM visits WHERE player=? AND attempt=?').bind(player,key).first()
  function receipt(row){
    if(row.quest!==questId||row.request_hash!==hash)
      fail(409,'KEY_REUSED','Nội dung gửi lại đã thay đổi.')
    return result({checkInId:row.checkin_id??key,poiId:q.poiId,distance:row.distance_m},201)
  }
  // Reuse the accepted distance, even after the point has moved or the GPS sample expires.
  const replay=await prior()
  if(replay)return receipt(replay)
  const state=await db.prepare(`SELECT COUNT(v.quest) AS done FROM journeys j
    LEFT JOIN visits v ON v.player=j.player AND v.tour=j.tour
    WHERE j.player=? AND j.tour=? GROUP BY j.player,j.tour`).bind(player,tourId).first()
  if(!state)fail(403,'NOT_PARTICIPANT','Bạn chưa tham gia hành trình.')
  if(state.done>idx){
    // The first concurrent request may have committed after the initial lookup.
    const saved=await prior()
    if(saved)return receipt(saved)
    fail(409,'QUEST_COMPLETED','Bạn đã hoàn thành chặng này.')
  }
  if(state.done<idx)fail(422,'QUEST_OUT_OF_ORDER','Hãy hoàn thành các chặng theo thứ tự.')
  if(point.status!=='ACTIVE'||point.hidden)fail(422,'POI_INACTIVE','Địa điểm tạm đóng.')
  if(![latitude,longitude,accuracy].every(Number.isFinite)||Math.abs(latitude)>90||Math.abs(longitude)>180||accuracy<0||accuracy>50)
    fail(422,'GPS_INACCURATE','Cần vị trí có sai số tối đa 50 m.')
  const age=typeof capturedAt==='string'&&/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d{1,9})?(?:Z|[+-]\d\d:\d\d)$/.test(capturedAt)
    ?Date.now()-Date.parse(capturedAt):NaN
  if(!Number.isFinite(age)||age< -15000||age>120000)fail(422,'INVALID_TIME','Hãy lấy lại vị trí và thử lại.')
  const meters=distance(latitude,longitude,point)
  if(meters>point.geofenceRadius)fail(422,'GEOFENCE_OUT_OF_RANGE','Bạn đang ở ngoài vùng check-in. Hãy đến gần di tích hơn.')
  const checkInId=crypto.randomUUID()
  // Guard the point revision and quest order at commit time, not only at GPS validation.
  const saved=await db.prepare(`INSERT OR IGNORE INTO visits(player,tour,quest,points,checked_at,attempt,request_hash,distance_m,checkin_id)
    SELECT player,tour,?,?,?,?,?,?,? FROM journeys WHERE player=? AND tour=?
    AND (SELECT COUNT(*) FROM visits WHERE player=? AND tour=?)=?
    AND EXISTS(SELECT 1 FROM catalog WHERE kind='point' AND id=? AND json_extract(doc,'$.revision')=?)`)
    .bind(questId,q.expectedPoints,new Date().toISOString(),key,hash,meters,checkInId,player,tourId,player,tourId,idx,q.poiId,point.revision).run()
  if(!saved.meta.changes){
    const existing=await prior()
    if(existing)return receipt(existing)
    if(await db.prepare('SELECT 1 FROM visits WHERE player=? AND quest=?').bind(player,questId).first())
      fail(409,'QUEST_COMPLETED','Bạn đã hoàn thành chặng này.')
    fail(409,'STALE_REVISION','Địa điểm vừa thay đổi. Hãy tải lại hành trình.')
  }
  return result({checkInId,poiId:q.poiId,distance:meters},201)
}
