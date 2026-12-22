// Disposable loopback stacks only. Map previews never write. Sample check-ins persist.
const assert=require('node:assert/strict')
const {chromium}=require('playwright')
const {join}=require('node:path')
const base=process.argv[2]||'http://127.0.0.1:18771'
assert.match(base,/^http:\/\/127\.0\.0\.1:1877[12]$/)
async function main(){
  const browser=await chromium.launch({channel:'chrome'})
  try{
    const p=await browser.newPage({viewport:{width:1540,height:880},hasTouch:true,reducedMotion:'no-preference'})
    p.setDefaultTimeout(12000)
    const errors=[],writes=[]
    p.on('pageerror',e=>errors.push(e.message))
    const button=name=>p.getByRole('button',{name,exact:true}).first()
    const click=name=>button(name).click()
    const snap=async name=>{
      if(process.env.HQ_EVIDENCE)await p.screenshot({path:join(process.env.HQ_EVIDENCE,name+'.png')})
    }
    await p.goto(base,{waitUntil:'domcontentloaded'})
    const title=p.locator('.hotspot span')
    await title.waitFor()
    await p.evaluate(()=>document.fonts.ready)
    await p.mouse.move(4,5)
    await p.waitForTimeout(1100)
    await snap('album')
    const progress=()=>p.locator('.album-track i').evaluate(e=>e.getAnimations()[0].currentTime)
    await p.locator('.painting').hover({position:{x:1200,y:220}})
    const moving=await progress()
    await p.waitForTimeout(250)
    assert.ok(await progress()>moving,'moving the mouse over the picture must not pause slides')
    await p.locator('.painting figcaption').hover()
    await p.waitForTimeout(150)
    const held=await progress()
    await p.waitForTimeout(320)
    assert.ok(Math.abs(await progress()-held)<40,'progress should stop over the controls')
    await p.mouse.move(1,1)
    await p.locator('.hotspot').focus()
    await button('Tự chuyển tranh').waitFor()
    await p.keyboard.press('ArrowLeft')
    const catalog=(await (await p.request.get(base+'/api/v1/explore')).json()).data
    const ids=[...new Set([...catalog.tours.map(t=>t.stops[0]),...catalog.tours.flatMap(t=>t.stops),...catalog.places.map(t=>t.poiId)])]
    assert.equal(await title.innerText(),catalog.places.find(p=>p.poiId===ids.at(-1)).name)
    assert.equal(await p.locator('.painting small').innerText(),ids.length+'/'+ids.length)
    const prev=await p.locator('.prev').boundingBox(),next=await p.locator('.next').boundingBox()
    assert.ok(prev.x<next.x&&prev.width>=44&&next.width>=44)
    await click('Tự chuyển tranh')
    await title.filter({hasText:'Khuê Văn Các'}).waitFor()
    await click('Dừng chuyển tranh')
    const swipe=async delta=>p.locator('.painting').evaluate((el,d)=>{
      for(const [type,x] of [['touchstart',300],['touchend',300+d]]){
        const touch=new Touch({identifier:1,target:el,clientX:x,clientY:90})
        el.dispatchEvent(new TouchEvent(type,{bubbles:true,touches:[touch],changedTouches:[touch]}))
      }
    },delta)
    await swipe(-100)
    assert.equal(await title.innerText(),'Điện Kính Thiên')
    await p.waitForTimeout(850)
    await snap('next')
    await swipe(100)
    assert.equal(await title.innerText(),'Khuê Văn Các')
    const dots=p.locator('.album-dots button')
    assert.equal(await dots.count(),Math.min(9,ids.length))
    // Sample both pictures at the same point during a real slide.
    async function slideTo(i,direction){
      await dots.nth(i).tap()
      const name=catalog.places.find(place=>place.poiId===ids[i]).name
      assert.equal(await title.innerText(),name)
      assert.equal(await dots.nth(i).getAttribute('aria-current'),'true')
      const movement=await p.locator('.album-window').evaluate(el=>{
        const current=el.querySelector('.current'),previous=el.querySelector('.departing')
        for(const scene of [current,previous]){
          const [animation]=scene.getAnimations()
          animation.currentTime=animation.effect.getTiming().duration*.4
        }
        const offset=scene=>(scene.getBoundingClientRect().left-el.getBoundingClientRect().left)/el.clientWidth
        return [offset(current),offset(previous)]
      })
      assert.ok(movement[0]*direction>0&&movement[1]*direction<0,'pictures slide in opposite sides of the viewport')
      assert.ok(Math.abs(movement[0]-movement[1]-direction)<.01,'pictures stay one width apart')
    }
    await slideTo(2,1)
    await slideTo(0,-1)
    await p.setViewportSize({width:390,height:844})
    assert.equal(await p.locator('.album-track').isVisible(),false)
    assert.ok(await dots.first().isVisible()&&await p.locator('.next').isVisible())
    await p.setViewportSize({width:1540,height:880})
    assert.ok(await p.locator('.album-track').isVisible())
    await p.emulateMedia({reducedMotion:'reduce'})
    await p.locator('.scene.departing').waitFor({state:'detached'})
    await button('Tự chuyển tranh').waitFor()
    assert.equal(await p.locator('.scene.current>:first-child').evaluate(e=>e.getAnimations().length),0)
    assert.equal(await p.locator('.scene.current').evaluate(e=>e.getAnimations().length),0)
    await click('Địa điểm tiếp theo')
    await title.filter({hasText:'Điện Kính Thiên'}).waitFor()
    assert.ok(await p.locator('.scene.current').evaluate(e=>e.getAnimations().length>0))
    assert.equal(await p.locator('.painting').getAttribute('data-running'),'false')
    await click('Địa điểm trước')
    assert.equal(await title.innerText(),'Khuê Văn Các')
    await p.locator('.scene.departing').waitFor({state:'detached'})
    assert.equal(await p.locator('.scene.current').evaluate(e=>e.getAnimations().length),0)
    console.log('PASS hover, focus, autoplay wrap, keyboard, tap zones, both swipes, dots, slide direction and reduced motion')
    await click('Vào trải nghiệm')
    await button('Tham gia hành trình').click()
    await button('Lấy vị trí').waitFor()
    await p.evaluate(()=>{
      Object.defineProperty(navigator,'geolocation',{value:{
        getCurrentPosition(ok,fail){window.reply=ok;window.deny=()=>fail({code:1})}
      }})
    })
    p.on('request',r=>{if(r.method()!=='GET'&&r.url().includes('/api/v1/')&&!r.url().endsWith('/auth/refresh'))writes.push(r.url())})
    await click('Lấy vị trí')
    await click('Thử trên bản đồ')
    await p.evaluate(()=>window.reply({timestamp:Date.now(),coords:{latitude:10,longitude:100,accuracy:4}}))
    const coords=p.getByLabel('Vĩ độ, kinh độ')
    assert.match(await coords.inputValue(),/^21\.02859/)
    assert.equal(await button('Check-in').count(),0)
    await coords.fill('91, 105')
    await click('Đặt điểm')
    await p.locator('.simulation [role=alert]').waitFor()
    await coords.fill('21.03, 105.835')
    await click('Đặt điểm')
    await p.locator('.simulation output').filter({hasText:'Ngoài vùng'}).waitFor()
    const map=p.locator('.map-panel .map')
    const readout='.simulation form input'
    const initial='21.03000, 105.83500'
    // Leaflet moves the pin and React formats the coordinate field in separate effects.
    await p.waitForFunction(({field,value})=>document.querySelector(field)?.value===value,
      {field:readout,value:initial})
    async function expectMove(previous,x,y){
      await p.waitForFunction(({field,previous,x,y})=>{
        const value=document.querySelector(field)?.value
        const rect=document.querySelector('.map-panel .map')?.getBoundingClientRect()
        const pin=document.querySelector('.demo-pin')?.getBoundingClientRect()
        return value&&value!==previous&&rect&&pin&&
          Math.abs(pin.x+pin.width/2-rect.x-x)<2&&Math.abs(pin.y+pin.height/2-rect.y-y)<2
      },{field:readout,previous,x,y})
      const value=await coords.inputValue()
      assert.notEqual(value,previous)
      return value
    }
    await map.click({position:{x:135,y:142}})
    const before=await expectMove(initial,135,142)
    const pin=await p.locator('.demo-pin').boundingBox()
    await p.mouse.move(pin.x+12,pin.y+12)
    await p.mouse.down()
    await p.mouse.move(pin.x+72,pin.y+30,{steps:10})
    await p.mouse.up()
    await expectMove(before,195,160)
    await p.locator('.stop-chips button').first().click()
    await p.locator('.simulation output').filter({hasText:'Trong vùng'}).waitFor()
    await p.getByLabel('Tốc độ phát').selectOption('2')
    await click('Phát tuyến')
    await p.waitForTimeout(350)
    await click('Tạm dừng')
    assert.notEqual(await coords.inputValue(),'21.02859, 105.83589')
    await p.locator('.map-panel').scrollIntoViewIfNeeded()
    await snap('gps')
    await click('Đặt lại tuyến')
    await p.locator('.simulation output').filter({hasText:'Trong vùng'}).waitFor()
    await p.waitForFunction(field=>document.querySelector(field)?.value==='21.02859, 105.83589',readout)
    assert.match(await coords.inputValue(),/^21\.02859/)
    for(const width of [320,390,768,1366]){
      await p.setViewportSize({width,height:844})
      assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'overflow '+width)
      const badge=await p.locator('.demo-notice').boundingBox()
      assert.equal(badge.y,0)
      assert.ok(badge.height>=44)
      if(width===390){
        await p.locator('.simulation').scrollIntoViewIfNeeded()
        await snap('mobile')
      }
    }
    await click('Về GPS thật')
    await p.evaluate(()=>window.deny())
    await p.getByText(/Bạn đã từ chối quyền/).waitFor()
    assert.equal(await button('Check-in').isDisabled(),true)
    await click('Lấy vị trí')
    await p.evaluate(()=>window.reply({timestamp:Date.now(),coords:{latitude:21,longitude:105,accuracy:4}}))
    await p.locator('.fix-info').filter({hasText:'GPS thiết bị'}).waitFor()
    await click('Thử trên bản đồ')
    await p.reload({waitUntil:'domcontentloaded'})
    await button('Thử trên bản đồ').waitFor()
    assert.equal(await button('Check-in').isDisabled(),true)
    assert.equal(await p.locator('progress').getAttribute('value'),'0')
    assert.deepEqual(writes,[])
    console.log('PASS late GPS, invalid coordinates, map, drag, route, pause, reset, denied permission, real GPS and reload with zero writes')
    if(base.endsWith(':18771')){
      await p.evaluate(()=>Object.defineProperty(navigator,'geolocation',{value:undefined}))
      const endpoint=base+'/api/v1/checkin/verify'
      const receipts=new Set()
      const finish=p.getByRole('dialog',{name:'Hoàn thành hành trình!'})
      for(const percent of [25,50,75,100]){
        assert.ok(await button('Check-in').isDisabled())
        await click('Giả lập vị trí')
        await p.locator('.visit-body .fix-info').filter({hasText:'Vị trí giả lập'}).waitFor()
        assert.equal(writes.length,receipts.size)
        const accepted=p.waitForResponse(r=>r.url()===endpoint)
        await click('Check-in')
        const response=await accepted
        assert.equal(response.status(),201)
        const {data}=await response.json()
        assert.ok(data.checkInId)
        assert.equal(data.distance,0)
        receipts.add(data.checkInId)
        await p.locator('progress[value="'+percent+'"]').waitFor()
        if(percent===25){
          await p.locator('.reward-points strong').filter({hasText:/^50$/}).waitFor()
          await p.locator('.badges li').first().waitFor()
          await p.locator('#library button').first().click()
          await p.locator('#library .reader p').filter({hasNotText:'Đang mở bài đọc',hasNot:p.locator('button')}).waitFor()
        }
        if(percent<100){
          assert.equal(await finish.count(),0)
          await click('Đến chặng tiếp theo')
        }else{
          await finish.waitFor()
          assert.match(await finish.innerText(),/Văn Miếu/)
          assert.deepEqual(await finish.locator('dd').allTextContents(),['4/4','180'])
          await finish.locator('.finish-badges li').first().waitFor()
          await click('Xem thành tích')
          await p.locator('.reward-panel nav button[aria-pressed=true]:focus').waitFor()
          await finish.waitFor({state:'detached'})
        }
      }
      await p.reload({waitUntil:'domcontentloaded'})
      await p.locator('progress[value="100"]').waitFor()
      await p.locator('.reward-points strong').filter({hasText:/^180$/}).waitFor()
      await p.locator('#library button').nth(3).waitFor()
      await p.locator('.badges li').first().waitFor()
      assert.equal(await finish.count(),0)
      console.log('PASS one completion stamp at 100%, reward focus and no repeated dialog on reload')
      assert.equal(receipts.size,4)
      assert.deepEqual(writes,Array(4).fill(endpoint))
      console.log('PASS saved simulated check-ins without GPS, 4 readings, badge and 180 points after reload')
    }
    assert.deepEqual(errors,[])
  }finally{await browser.close()}
}
main().catch(e=>{console.error(e.stack.slice(0,800));process.exitCode=1})
