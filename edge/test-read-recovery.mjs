import assert from 'node:assert/strict'
import worker from './worker.js'

async function check(path,failures,error,status,calls,missing=false){
  let reads=0,limits=0
  const read=async()=>{
    if(++reads<=failures)throw error
    return path==='health'?[{results:[]},{results:missing?[]:[{ok:1}]}]:{results:[]}
  }
  const env={AUTH_SECRET:'test',PASSWORD_PEPPER:'test',
    API_LIMIT:{limit:async()=>{limits++;return {success:true}}},
    DB:{batch:read,prepare:()=>({all:read})}}
  const res=await worker.fetch(new Request('https://example.invalid/api/v1/'+path),env)
  assert.equal(res.status,status)
  assert.equal(limits,1)
  assert.equal(reads,calls)
  const payload=await res.json()
  if(status===503){
    assert.equal(payload.error.code,'UNAVAILABLE')
    assert.equal(res.headers.get('Retry-After'),calls===2?'2':null)
  }else if(path==='health')assert.equal(payload.data.status,'UP')
  else assert.deepEqual(payload.data.places,[])
}

const transient=new Error('D1_ERROR',{cause:new Error('SQLITE_BUSY: database is locked')})
for(const route of ['health','explore']){
  await check(route,0,null,200,1)
  await check(route,1,transient,200,2)
  await check(route,2,transient,503,2)
  await check(route,1,new Error('D1_ERROR: daily row read limit'),503,1)
}
await check('health',0,null,503,1,true)
console.log('PASS public reads retry once, preserve 503 on failure, respect quotas and reject missing trigger')
