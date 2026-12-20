// Offline validation. The Docker gateway exposes only public endpoints to the client.
const assert=require('node:assert/strict')
const {readFileSync}=require('node:fs')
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
const modules=['poi','tour','checkin','progress','reward-service']
const endpoints=new Map()
for(const service of modules){
  const spec=read('docs/openapi/'+service+'.json')
  assert.match(spec.openapi,/^3\./)
  validateRefs(spec)
  for(const [path,methods] of Object.entries(spec.paths)){
    assert.match(path,/^\/(?:api|internal)\/v1\//)
    for(const [method,operation] of Object.entries(methods)){
      if(!['get','post','put','delete','patch','head','options'].includes(method))continue
      const key=method.toUpperCase()+' '+path.replace(/\{[^/{}]+\}/g,':id')
      assert.ok(!endpoints.has(key),'Duplicate operation '+key)
      assert.ok(Object.keys(operation.responses).some(code=>/^2/.test(code)),'Missing success response for '+key)
      endpoints.set(key,service)
    }
  }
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
