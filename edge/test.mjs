import assert from 'node:assert/strict'
import {randomUUID,randomBytes} from 'node:crypto'
import {progress} from './progress.js'

// Two published tours can share a stop. D1 returns newest rows first, even on a timestamp tie.
{
  const visits=['second','first'].map(tour=>({tour,quest:'q-'+tour,checked_at:'2026-01-01T00:00:00Z'}))
  const catalog={
    tours:visits.map(v=>({tourId:v.tour,quests:[v.quest]})),
    quest:()=>({poiId:'shared'}),poi:()=>({contentId:'reading'})
  }
  async function unlocked(filter=''){
    const res=progress('progress/unlocked-content',new URLSearchParams(filter),visits,[],catalog)
    return (await res.json()).data
  }
  const library=await unlocked()
  assert.deepEqual(library.map(u=>u.contentId).sort(),['award-first','award-second','reading'])
  assert.equal(library.find(u=>u.contentId==='reading').questId,'q-first')
  assert.equal(library.find(u=>u.contentId==='reading').source,'QUEST_COMPLETED')
  assert.deepEqual((await unlocked('tourId=second')).map(u=>u.contentId),['award-second'])
  assert.equal((await unlocked('tourId=first')).length,2)
  assert.equal(visits[0].tour,'second')
  console.log('PASS one reading per player across tours, first unlock and both certificates retained')
}
const host='http://127.0.0.1:18771'
const key={},other={}
async function api(path,body,status=200,id=key,attempt=randomUUID(),method=body?'POST':'GET'){
  const headers={'X-HQ-Auth':'1',Origin:host,'Content-Type':'application/json','Idempotency-Key':attempt,'X-User-Role':'ADMIN'}
  if(id.sid)headers['X-HQ-Session']=id.sid
  if(id.jwt)headers.Authorization='Bearer '+id.jwt
  if(id.cookie)headers.Cookie=id.cookie
  const res=await fetch(host+'/api/v1/'+path,{method,headers,body:JSON.stringify(body)})
  const response=await res.json()
  assert.equal(res.status,status,path+' HTTP '+res.status+' '+(response.error?.code||''))
  const data=response.data
  if(res.headers.has('set-cookie')){
    const cookie=res.headers.get('set-cookie')
    assert.match(cookie,/Secure; HttpOnly; SameSite=Strict/)
    id.cookie=cookie.split(';')[0]
    id.jwt=data.accessToken
    id.sid=data.sessionId
    if(data.account)assert.ok(cookie.includes('Max-Age='+(data.account.email?2592000:604800)))
  }
  return data
}
const {DatabaseSync}=await import('node:sqlite')
const {readdirSync}=await import('node:fs')
const dir='.wrangler/state/v3/d1/miniflare-D1DatabaseObject/'
const files=readdirSync(dir).filter(f=>/^[a-f0-9]{64}\.sqlite$/.test(f))
assert.equal(files.length,1)
const db=new DatabaseSync(dir+files[0])
const primary=await api('auth/guest',{})
await api('auth/guest',{},200,other)
await api('tours/admin',undefined,403)
await api('rewards/admin/badges',undefined,403)
await api('pois',undefined,401,{jwt:key.jwt+'a'})
assert.equal((await api('health')).status,'UP')
const catalog=await api('explore')
assert.equal(catalog.places.length,9)
assert.equal(catalog.tours.length,3)
assert.ok(!catalog.places.some(p=>p.story))
await api('pois',undefined,401,'')
await api('pois/poi-001/content',undefined,403)

for (const t of catalog.tours){
  const path='tours/'+t.tourId
  const tour=await api(path)
  function fix(q){
    const point=catalog.places.find(p=>p.poiId===q.poiId)
    return {tourId:t.tourId,questId:q.questId,latitude:point.latitude,longitude:point.longitude,accuracy:3,capturedAt:new Date().toISOString()}
  }
  const check='checkin/verify'
  await api(check,fix(tour.quests[0]),403)
  await api(path+'/join',{})
  await api(check,{...fix(tour.quests[0]),source:'demo'},400)
  await api(check,fix(tour.quests[1]),422)
  await api(check,{...fix(tour.quests[0]),latitude:10},422)
  await api(check,{...fix(tour.quests[0]),accuracy:65},422)
  await api(check,{...fix(tour.quests[0]),capturedAt:'2020-01-01'},422)
  for(const q of tour.quests){
    const idem=randomUUID()
    const request=fix(q)
    if(q.questId==='quest-201'){
      await api(check,request,400,key,'0'.repeat(36))
      await api(check,{...request,capturedAt:'12/20/2026'},422)
    }
    const res=await Promise.all([api(check,request,201,key,idem),api(check,request,201,key,idem)])
    assert.equal(res[0].distance,0)
    assert.equal(res[0].poiId,q.poiId)
    assert.match(res[0].checkInId,/^[a-f0-9-]{36}$/)
    if(q.questId==='quest-201'){
      const owned=db.prepare('SELECT code FROM awards WHERE player=?').all(primary.account.userId)
      assert.deepEqual(owned.map(r=>r.code),['FIRST_DISCOVERY'])
      assert.deepEqual(await api('progress/unlocked-content?tourId=tour-102'),[])
      const detail=await api('progress/tours/tour-101')
      assert.equal(detail.completedQuests,1)
      assert.equal(detail.status,'IN_PROGRESS')
      assert.equal(detail.progressPercent,25)
      assert.equal((await api('progress/history?size=1&page=1')).items[0].eventType,'JOIN')
      await api('progress/history?size=101',undefined,400)
    }
    assert.deepEqual(res[0],res[1])
    await api(check,{...request,accuracy:4},409,key,idem)
    await api(check,request,409)
    const article=await api('pois/'+q.poiId+'/content')
    assert.ok(article.story&&article.contentId)
  }
  assert.equal((await api(path)).completed.length,t.stops.length)
  const stats=await api('progress/tours/'+t.tourId)
  assert.equal(stats.status,'COMPLETED')
  assert.equal(stats.progressPercent,100)
  assert.equal((await api('progress/unlocked-content?tourId='+t.tourId)).length,t.stops.length+1)
  const scores=await api('rewards/tours/'+t.tourId+'/leaderboard')
  assert.ok(scores.length&&scores[0].points===tour.quests.reduce((s,q)=>s+q.expectedPoints,0))
  assert.equal((await api('progress/history?tourId='+t.tourId)).items.length,t.stops.length+2)
  console.log('PASS',t.name,t.stops.length)
}
const peer={}
await api('auth/guest',{},200,peer)
await api('tours/tour-101/join',{},200,peer)
const first=await api('tours/tour-101')
for(const q of first.quests){
  const {latitude,longitude}=catalog.places.find(p=>p.poiId===q.poiId)
  await api('checkin/verify',{tourId:first.tourId,questId:q.questId,latitude,longitude,accuracy:5,capturedAt:new Date().toISOString()},201,peer)
}
const board='rewards/tours/tour-101/leaderboard'
assert.deepEqual((await api(board+'?limit=2')).map(r=>r.rank),[1,1])
await api(board+'?limit=101',undefined,400)
assert.equal((await api('progress/tours')).length,3)
assert.equal((await api('progress/history?size=2')).totalElements,15)
const summary=await api('rewards/me')
assert.equal(summary.totalPoints,410)
assert.equal(summary.badges.length,3)
assert.equal((await api('progress/unlocked-content')).length,12)
assert.equal((await api('rewards/me',undefined,200,other)).totalPoints,0)
await api('pois/poi-001/content',undefined,403,other)
console.log('PASS 410 points, 3 badges, 9 readings, 3 certificates, GPS, order, replay and isolation')

const login={email:randomUUID()+'@example.invalid',password:randomBytes(32).toString('base64')}
const guest=key.jwt
await api('auth/register',{...login,name:'QA'},401,{cookie:key.cookie})
await api('auth/register',{...login,name:'QA',role:'ADMIN'})
await api('auth/login',login,409)
await api('auth/profile',{name:'Tester'},401,{cookie:key.cookie,sid:randomUUID()})
await api('pois',undefined,401,{jwt:guest})
assert.equal((await api('auth/refresh',{})).account.role,'TOURIST')
await api('auth/profile',{name:'Tester'})
const second={}
await api('auth/login',login,200,second)
const changed={...login,password:randomBytes(32).toString('base64')}
await api('auth/password',{currentPassword:login.password,password:changed.password})
await api('pois',undefined,401,second)
await api('auth/logout',{})
await api('auth/login',login,401)
await api('auth/login',changed)
assert.equal((await api('rewards/me')).totalPoints,410)
console.log('PASS account upgrade, roles, refresh, profile, password, revoke, logout, login')

assert.equal(db.prepare("UPDATE accounts SET role='ORGANIZER' WHERE email=?").run(login.email).changes,1)
await api('pois',undefined,401)
await api('auth/logout',{})
await api('auth/login',changed)
await api('checkin/verify',{},403)
const poiId='test-'+randomUUID()
const point={poiId,name:'Sân',description:'Vào cổng',story:'Ký ức',latitude:21,longitude:105,status:'ACTIVE',geofenceRadius:50}
await api('pois',point,201)
await api('pois/poi-001',{...point,poiId:'poi-001',revision:1},403,key,'','PUT')
await api('pois/'+poiId,{...point,revision:1},200,key,'','PUT')
await api('pois/'+poiId,{...point,revision:1},409,key,'','PUT')
const draft={name:'Di sản',quests:[{poiId,expectedPoints:50}]}
const tour=await api('tours/admin',draft,201)
const path='tours/admin/'+tour.tourId
await api(path+'/publish?revision=1',{})
await api('pois/'+poiId+'?revision=2',undefined,409,key,'','DELETE')
await api(path+'?revision=2',undefined,409,key,'','DELETE')
await api('rewards/admin/badges',undefined,403)
db.prepare("UPDATE accounts SET role='ADMIN' WHERE email=?").run(login.email)
await api('auth/logout',{})
await api('auth/login',changed)
assert.equal((await api('rewards/admin/badges')).length,3)
const badge={code:'QA_'+randomUUID().replaceAll('-','').toUpperCase(),active:true,name:'Kiểm tra',description:'Mở chặng',rule:'TOUR_COMPLETED',threshold:2}
await api('rewards/admin/badges',badge,422)
badge.threshold=1
await api('rewards/admin/badges',badge,201)
assert.equal((await api('rewards/me')).badges.length,3,'GET must not issue retrospective badges')
const countBadge={...badge,rule:'QUEST_COUNT',active:false}
await api('rewards/admin/badges/'+badge.code,{...countBadge,threshold:2147483648},422,key,'','PUT')
const updatedBadge=await api('rewards/admin/badges/'+badge.code,{...countBadge,threshold:2147483647},200,key,'','PUT')
assert.equal(updatedBadge.threshold,2147483647)
db.prepare("DELETE FROM catalog WHERE kind='badge' AND id=?").run(badge.code)
assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check,'ok')
db.prepare('DELETE FROM catalog WHERE id IN (?,?)').run(tour.tourId,poiId)
db.close()
console.log('PASS ownership, role revocation, revisions, publish lock, badge administration, integrity')

// Local quota is intentional. Use an invalid empty form so the probe creates no sessions.
let blocked=false
for(let i=0;i<=20;i++){
  const res=await fetch(host+'/api/v1/auth/login',{method:'POST',
    headers:{Origin:host,'X-HQ-Auth':'1','Content-Type':'application/json'},body:'{}'})
  if(res.status===429){
    assert.equal(res.headers.get('retry-after'),'60')
    blocked=true
    break
  }
  assert.equal(res.status,400)
}
assert.ok(blocked,'Expected a finite per-IP authentication quota')
console.log('PASS rate limit, Retry-After and no login on invalid input')
