import assert from 'node:assert/strict'
import {randomUUID,randomBytes} from 'node:crypto'
const host='http://127.0.0.1:18771'
const key={},other={}
async function api(path,body,status=200,id=key,attempt=randomUUID(),method=body?'POST':'GET'){
  const headers={'X-HQ-Auth':'1',Origin:host,'Content-Type':'application/json','Idempotency-Key':attempt,'X-User-Role':'ADMIN'}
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
  }
  return data
}
await api('auth/guest',{})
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
  await api(check,fix(tour.quests[0]),409)
  await api(path+'/join',{})
  await api(check,fix(tour.quests[1]),409)
  await api(check,{...fix(tour.quests[0]),latitude:10},422)
  await api(check,{...fix(tour.quests[0]),accuracy:65},422)
  await api(check,{...fix(tour.quests[0]),capturedAt:'2020-01-01'},422)
  for(const q of tour.quests){
    const idem=randomUUID()
    const request=fix(q)
    const res=await Promise.all([api(check,request,200,key,idem),api(check,request,200,key,idem)])
    assert.equal(res[0].distance,0)
    assert.deepEqual(res[0],res[1])
    await api(check,{...request,accuracy:4},409,key,idem)
    await api(check,request,409)
    assert.ok((await api('pois/'+q.poiId+'/content')).story)
  }
  assert.equal((await api(path)).completed.length,t.stops.length)
  const scores=await api('rewards/tours/'+t.tourId+'/leaderboard')
  assert.ok(scores.length&&scores[0].points===tour.quests.reduce((s,q)=>s+q.expectedPoints,0))
  assert.equal((await api('progress/history?tourId='+t.tourId)).items.length,t.stops.length+2)
  console.log('PASS',t.name,t.stops.length)
}
const summary=await api('rewards/me')
assert.equal(summary.totalPoints,410)
assert.equal(summary.badges.length,3)
assert.equal((await api('progress/unlocked-content')).length,12)
assert.equal((await api('rewards/me',undefined,200,other)).totalPoints,0)
await api('pois/poi-001/content',undefined,403,other)
console.log('PASS 410 points, 3 badges, 9 readings, 3 certificates, GPS, order, replay and isolation')

const login={email:randomUUID()+'@example.invalid',password:randomBytes(32).toString('base64')}
const guest=key.jwt
await api('auth/register',{...login,name:'QA',role:'ADMIN'})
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

const {DatabaseSync}=await import('node:sqlite')
const {readdirSync}=await import('node:fs')
const dir='.wrangler/state/v3/d1/miniflare-D1DatabaseObject/'
const files=readdirSync(dir).filter(f=>/^[a-f0-9]{64}\.sqlite$/.test(f))
assert.equal(files.length,1)
const db=new DatabaseSync(dir+files[0])
assert.equal(db.prepare("UPDATE accounts SET role='ORGANIZER' WHERE email=?").run(login.email).changes,1)
await api('pois',undefined,401)
await api('auth/login',changed)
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
await api('auth/login',changed)
assert.equal((await api('rewards/admin/badges')).length,3)
assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check,'ok')
db.prepare('DELETE FROM catalog WHERE id IN (?,?)').run(tour.tourId,poiId)
db.close()
console.log('PASS ownership, role revocation, revisions, publish lock, badge administration, integrity')
