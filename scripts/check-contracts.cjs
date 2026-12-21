// Offline validation. The Docker gateway exposes only public endpoints to the client.
const assert=require('node:assert/strict')
const {readFileSync,readdirSync}=require('node:fs')
const {resolve}=require('node:path')
const read=path=>JSON.parse(readFileSync(resolve(__dirname,'..',path),'utf8'))

function validateRefs(root,value=root){
  if(!value||typeof value!=='object')return
  if(value.$ref?.startsWith('#/')){
    const parts=value.$ref.slice(2).split('/').map(x=>decodeURIComponent(x).replaceAll('~1','/').replaceAll('~0','~'))
    assert.notEqual(parts.reduce((obj,k)=>obj?.[k],root),undefined,'Unknown reference '+value.$ref)
  }
  for(const item of Object.values(value))validateRefs(root,item)
}
// Each operation belongs to the service that implements it, including preview
// routes aggregated by the gateway. Keep internal operations out of Postman.
const owners={
  poi:['pois','explore/places'],
  tour:['tours','explore/tours'],
  checkin:['checkin'],
  progress:['progress'],
  'reward-service':['rewards']
}
const modules=Object.keys(owners)
const specs=readdirSync(resolve(__dirname,'../docs/openapi')).filter(x=>x.endsWith('.json'))
assert.deepEqual(specs.sort(),modules.map(name=>name+'.json').sort(),'Expected one spec per business service')
const endpoints=new Map()
for(const service of modules){
  const spec=read('docs/openapi/'+service+'.json')
  assert.match(spec.openapi,/^3\./)
  validateRefs(spec)
  for(const [path,methods] of Object.entries(spec.paths)){
    assert.match(path,/^\/(?:api|internal)\/v1\//)
    const route=path.split('/v1/')[1]
    assert.ok(owners[service].some(prefix=>route===prefix||route.startsWith(prefix+'/')),
      'Wrong owner for '+path+' in '+service)
    for(const [method,operation] of Object.entries(methods)){
      if(!['get','post','put','delete','patch','head','options'].includes(method))continue
      const key=method.toUpperCase()+' '+path.replace(/\{[^/{}]+\}/g,':id')
      assert.ok(!endpoints.has(key),'Duplicate operation '+key)
      assert.ok(Object.keys(operation.responses).some(code=>/^2/.test(code)),'Missing success response for '+key)
      endpoints.set(key,service)
    }
  }
}
for(const [path,owner] of [['places','poi'],['tours','tour']]){
  assert.equal(endpoints.get('GET /internal/v1/explore/'+path),owner,'Missing discovery operation')
}
const covered=new Set()
let requests=0
function checkCollection(items){
  for(const entry of items){
    if(entry.item){checkCollection(entry.item);continue}
    const {url,method}=entry.request
    const raw=typeof url==='string'?url:url.raw
    assert.ok(raw.startsWith('{{baseUrl}}/'),'Unexpected public target in '+entry.name)
    const path=raw.split('?')[0].replace('{{baseUrl}}','/api/v1').replace(/\{\{[^{}]+\}\}/g,':id')
    const key=method+' '+path
    assert.ok(endpoints.has(key),'Undocumented request '+key)
    covered.add(endpoints.get(key))
    requests++
  }
}
checkCollection(read('postman/HeritageQuest-Integrated.postman_collection.json').item)
assert.deepEqual(covered,new Set(modules),'Every course service must have an integration request')
console.log('PASS',modules.length,'services,',endpoints.size,'API operations,',requests,'documented Postman requests')
