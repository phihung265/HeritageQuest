import assert from 'node:assert/strict'
import {setTimeout as wait} from 'node:timers/promises'
const site='https://hanoi.heritagequest-vn.workers.dev'
async function verify(){
  const read=async(path,expected=200)=>{
    const r=await fetch(site+path,{redirect:'error',signal:AbortSignal.timeout(10000)})
    assert.equal(r.status,expected,path+' returned '+r.status)
    return r
  }
  const root=await read('/')
  assert.match(await root.text(),/HeritageQuest/)
  assert.ok(root.headers.has('content-security-policy'))
  assert.equal((await (await read('/api/v1/health')).json()).data.status,'UP')
  const catalog=(await (await read('/api/v1/explore')).json()).data
  assert.ok(catalog.places.length>=9&&catalog.tours.length>=3)
  assert.ok(!catalog.places.some(p=>'story' in p))
  await read('/api/v1/tours/admin',401)
  console.log(new Date().toISOString(),'PASS HTTPS, CSP, health, catalog, admin protection')
}
for(let i=0;;i++){
  try{await verify();break}
  catch(e){if(i===2)throw e;await wait(5000)}
}
