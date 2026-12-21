// Playwright smoke test against a disposable Compose project with the Hanoi seed.
const {chromium}=require('playwright')
const {execFileSync}=require('node:child_process')
const {join}=require('node:path')
const {randomUUID}=require('node:crypto')
const assert=require('node:assert/strict')

async function main(){
  const project=process.argv[2]
  assert.match(project,/^hq-[a-z0-9-]+-test$/)
  const address=execFileSync('docker',['compose','-p',project,'-f','compose.yaml','port','web','80'],{encoding:'utf8'}).trim()
  assert.match(address,/^127\.0\.0\.1:\d+$/)
  const root='http://'+address
  const api=root+'/api/v1/'
  const token=execFileSync('pwsh',['-NoProfile','-File',join(__dirname,'token.ps1'),'-Role','ADMIN','-UserId','test-discovery'],{encoding:'utf8'}).trim()
  const id='explore-'+randomUUID()
  const point={poiId:id,name:'Sân thử '+id,description:'Dữ liệu thử',latitude:21.035,longitude:105.834,
    geofenceRadius:50,status:'ACTIVE',story:'Bài đọc riêng '+id,imageUrl:'/images/poi-001.jpg'}
  const admin=async(method,path,body)=>{
    const res=await fetch(api+path,{method,headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify(body)})
    assert.ok(res.ok,path+' HTTP '+res.status)
    return (await res.json()).data
  }
  const browser=await chromium.launch({channel:'chrome',headless:true})
  try{
    const p=await browser.newPage({viewport:{width:390,height:844},reducedMotion:'reduce'})
    const errors=[]
    p.on('pageerror',e=>errors.push(e.message))
    p.setDefaultTimeout(15000)
    const click=(name,scope=p)=>scope.getByRole('button',{name,exact:true}).click()
    const dialog=p.getByRole('dialog')
    const preview=async()=>{
      const res=await fetch(api+'explore',{headers:{'X-User-Role':'ADMIN'}})
      assert.equal(res.status,200)
      const {data}=await res.json()
      assert.equal(data.toursAvailable,true)
      for(const item of data.places){
        for(const key of Object.keys(item))assert.ok(['poiId','name','description','latitude','longitude','imageUrl'].includes(key))
        assert.notEqual(item.poiId,'poi-maintenance')
      }
      return data
    }
    const first=await preview()
    const sample=first.tours.filter(t=>['tour-101','tour-102','tour-103'].includes(t.tourId))
    assert.deepEqual(sample.map(t=>t.stops.length),[4,3,2])
    assert.equal((await fetch(api+'pois')).status,401)
    assert.equal((await fetch(api+'pois/poi-001/content')).status,401)
    assert.equal((await fetch(api+'explore/places')).status,401)
    assert.equal((await fetch(root+'/internal/v1/explore/places')).headers.get('content-type')?.includes('application/json'),false)
    await p.goto(root,{waitUntil:'domcontentloaded'})
    await p.locator('.hotspot').waitFor()
    assert.equal(await p.locator('.entry').count(),first.places.length)
    const names=new Set()
    for(let i=0;i<first.places.length;i++){
      names.add(await p.locator('.hotspot span').textContent())
      await click('Địa điểm tiếp theo')
    }
    assert.deepEqual(names,new Set(first.places.map(item=>item.name)))
    await click('Địa điểm trước')
    await click('Địa điểm tiếp theo')
    assert.equal(await p.locator('.hotspot span').textContent(),'Khuê Văn Các')
    const search=p.getByRole('searchbox')
    await search.fill('khong-co-dia-diem-nay')
    await p.getByText('Không tìm thấy địa điểm phù hợp.').waitFor()
    const count=p.locator('.place-heading small')
    assert.equal(await count.innerText(),'(0/'+first.places.length+')')
    await click('Xem tất cả địa điểm')
    assert.equal(await search.inputValue(),'')
    assert.ok(await search.evaluate(el=>document.activeElement===el))
    assert.equal(await p.locator('.entry').count(),first.places.length)
    await search.fill('hau lau')
    assert.equal(await count.innerText(),'(1/'+first.places.length+')')
    assert.equal(await p.locator('.entry').count(),1)
    await p.locator('.entry').click()
    await dialog.getByRole('heading',{name:'Hậu Lâu'}).waitFor()
    await click('Xem trên bản đồ',dialog)
    await p.locator('.map-stop').first().waitFor()
    assert.equal(await p.locator('.map-stop').count(),first.places.length)
    await click('Toàn cảnh')
    await p.locator('.map-stop[title="Chùa Một Cột"]').click()
    await dialog.getByRole('heading',{name:'Chùa Một Cột'}).waitFor()
    await p.keyboard.press('Escape')
    await search.fill('')
    for(const width of [320,360,390,768,1024,1366]){
      await p.setViewportSize({width,height:844})
      assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'Overflow '+width)
    }
    console.log('PASS public fields, carousel, Vietnamese search, map, dialogs and six viewport widths')
    // Leave the pointer over Play while the icon changes to Pause.
    await click('Tự chuyển tranh')
    await p.locator('.hotspot span').filter({hasText:'Điện Kính Thiên'}).waitFor()
    await click('Dừng chuyển tranh')
    await p.locator('.hotspot').press('ArrowLeft')
    assert.equal(await p.locator('.hotspot span').textContent(),'Khuê Văn Các')
    console.log('PASS manual playback with reduced motion, pause and keyboard navigation')
    async function refresh(){
      const result=p.waitForResponse(api+'explore')
      await p.evaluate(()=>window.dispatchEvent(new Event('focus')))
      await result
    }
    const created=await admin('POST','pois',point)
    await refresh()
    await p.getByText(point.name,{exact:true}).first().waitFor()
    const draft=await admin('POST','tours/admin',{name:id,quests:[{poiId:id,expectedPoints:10}]})
    assert(!(await preview()).tours.some(t=>t.tourId===draft.tourId))
    await admin('POST','tours/admin/'+draft.tourId+'/publish?revision='+draft.revision)
    await refresh()
    const card=p.locator('.entry').filter({hasText:point.name})
    await card.click()
    await dialog.getByText(id,{exact:true}).waitFor()
    assert.equal(await dialog.getByText(point.story).count(),0)
    await admin('DELETE','pois/'+id+'?revision='+created.revision)
    await refresh()
    await card.waitFor({state:'detached'})
    const hidden=await preview()
    assert(!hidden.places.some(place=>place.poiId===id))
    assert(!hidden.tours.some(t=>t.tourId===draft.tourId))
    await p.keyboard.press('Escape')
    console.log('PASS live updates, unpublished tour, publication and hiding a stop')
    await p.route('**/api/v1/explore',r=>r.fulfill({status:503,json:{success:false}}),{times:1})
    await p.reload({waitUntil:'domcontentloaded'})
    await click('Thử lại')
    await p.locator('.hotspot').waitFor()
    await click('Địa điểm tiếp theo')
    await click('Vào trải nghiệm')
    await p.locator('.tour-choice').waitFor()
    assert.equal(await p.locator('.tour-choice').getAttribute('value'),'tour-102')
    await click('Khám phá')
    await p.locator('.entry').filter({hasText:'Chùa Một Cột'}).first().click()
    await click('Vào trải nghiệm',dialog)
    await p.locator('.tour-choice').waitFor()
    assert.equal(await p.locator('.tour-choice').getAttribute('value'),'tour-103')
    assert.deepEqual(errors,[])
    console.log('PASS retry on 503, route selection, guest re-entry and switching tours')

    await p.context().clearCookies()
    const actions=[]
    p.on('request',r=>{
      if(r.url().startsWith(api+'auth/'))actions.push(r.url().split('/').pop())
    })
    async function retryEntry(tour,failures){
      const message='Tạm thời không thể kiểm tra phiên.'
      await p.route('**/api/v1/auth/refresh',r=>r.fulfill({
        status:503,json:{success:false,error:{code:'AUTH_UNAVAILABLE',message}}
      }),{times:failures})
      await p.reload({waitUntil:'domcontentloaded'})
      await p.locator('.hero').getByText(message,{exact:true}).waitFor()
      await p.locator('.postcard').filter({hasText:tour.name}).click()
      if(failures===2){
        const retry=p.waitForResponse(api+'auth/refresh')
        await click('Vào trải nghiệm',dialog)
        assert.equal((await retry).status(),503)
        await dialog.getByText(message,{exact:true}).waitFor()
        assert.deepEqual(actions,['refresh','refresh'])
      }
      await click('Vào trải nghiệm',dialog)
      await p.locator('.tour-choice').waitFor()
      assert.equal(await p.locator('.tour-choice').getAttribute('value'),tour.tourId)
    }
    await retryEntry(sample[1],2)
    assert.deepEqual(actions,['refresh','refresh','refresh','guest'])
    actions.length=0
    await retryEntry(sample[2],1)
    assert.deepEqual(actions,['refresh','refresh'])
    assert.deepEqual(errors,[])
    console.log('PASS startup 503 recovery, one guest only and selected tour on saved session')
  }finally{await browser.close()}
}
main().catch(e=>{console.error(e.message.slice(0,1200));process.exitCode=1})
