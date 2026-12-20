// Real local guest and tour API. Failed responses are injected only into this browser.
const assert=require('node:assert/strict')
const {chromium,firefox,webkit}=require('playwright')
const tls=process.env.HQ_LOCAL_HTTPS==='true'
const base=(tls?'https':'http')+'://127.0.0.1:18771/'

async function run(name){
  const engine={firefox,webkit}[name]||chromium
  const browser=await engine.launch(engine===chromium?{channel:name}:{})
  try{
    const p=await browser.newPage({viewport:{width:1366,height:850},hasTouch:true,ignoreHTTPSErrors:tls})
    p.setDefaultTimeout(10000)
    const errors=[]
    p.on('pageerror',e=>errors.push(e.message))
    await p.goto(base,{waitUntil:'domcontentloaded'})
    await p.locator('.hotspot').waitFor()
    const active=id=>p.locator('#menu [aria-current][href="#'+id+'"]').waitFor({state:'attached'})
    const nav=id=>p.locator('#menu a[href="#'+id+'"]').click()
    await nav('hanh-trinh')
    await active('hanh-trinh')
    await nav('dia-diem')
    await active('dia-diem')
    await p.goBack()
    await active('hanh-trinh')
    await p.goForward()
    await active('dia-diem')
    await p.reload({waitUntil:'domcontentloaded'})
    await p.locator('.hotspot').waitFor()
    await active('dia-diem')
    await nav('top')
    await active('top')
    await p.setViewportSize({width:390,height:780})
    const menu=p.locator('.menu-toggle')
    await menu.tap()
    await p.keyboard.press('Escape')
    assert.ok(await menu.evaluate(e=>e===document.activeElement))
    await menu.tap()
    await nav('hanh-trinh')
    await active('hanh-trinh')
    assert.equal(await menu.getAttribute('aria-expanded'),'false')
    await p.emulateMedia({reducedMotion:'reduce'})
    await p.locator('header .brand').click()
    await active('top')
    await p.locator('.logout').click()
    const dialog=p.locator('.identity-sheet')
    await dialog.getByRole('link',{name:'Đăng ký'}).press('Enter')
    await dialog.getByRole('link',{name:'Đăng nhập'}).tap()
    await dialog.locator('input[type=email]').waitFor()
    await p.keyboard.press('Escape')
    await p.getByRole('button',{name:'Vào trải nghiệm',exact:true}).first().tap()
    const field=p.getByRole('combobox',{name:'Hành trình của bạn'})
    const options=p.locator('.tour-options')
    const current=()=>field.getAttribute('value')
    await field.waitFor()
    for(const width of [320,375,390,414,768,844,1024,1366,1440,1920]){
      await p.setViewportSize({width,height:width===844?390:780})
      await p.evaluate(()=>document.fonts.ready)
      await field.tap()
      await options.waitFor()
      const rect=await options.boundingBox()
      assert.ok(rect.x>=0&&rect.x+rect.width<=width+1&&rect.y>=0&&rect.y+rect.height<=p.viewportSize().height,width+' list bounds')
      assert.equal(await options.getByRole('option',{selected:true}).count(),1)
      assert.equal(await options.evaluate(e=>getComputedStyle(e).animationName),'none')
      assert.ok(await field.evaluate(e=>e.scrollWidth<=e.clientWidth+1&&document.body.scrollWidth<=innerWidth))
      if(process.env.HQ_SHOTS&&name==='chrome'&&[320,390,1366].includes(width))
        await p.screenshot({path:process.env.HQ_SHOTS+'/picker-'+width+'.png',clip:{x:0,y:0,width,height:450}})
      await p.keyboard.press('Escape')
      await options.waitFor({state:'hidden'})
    }
    const previous=await current()
    await field.press('Enter')
    await field.press('End')
    await field.press('Escape')
    assert.equal(await current(),previous)
    await field.click()
    await p.locator('.tour-progress').click()
    await options.waitFor({state:'hidden'})
    const target=previous==='tour-102'?'tour-103':'tour-102'
    const path='**/api/v1/tours/'+target
    async function choose(){
      await field.tap()
      await options.locator('[data-tour="'+target+'"]').tap()
    }
    for(const failure of ['offline','unavailable','empty']){
      await p.route(path,r=>failure==='offline'?r.abort('internetdisconnected'):r.fulfill(failure==='empty'?
        {json:{success:true,data:{tourId:target,quests:[]}}}:{status:503,json:{error:{message:'Dịch vụ chưa sẵn sàng'}}}),{times:1})
      await choose()
      await p.locator('.itinerary [role=alert]').waitFor()
      assert.equal(await current(),previous)
    }
    let requests=0
    await p.route(path,async r=>{
      requests++
      await new Promise(resolve=>setTimeout(resolve,250))
      await r.continue()
    })
    await field.press('Enter')
    await field.press(target==='tour-102'?'h':'c')
    await field.press('Enter')
    await field.press('Enter')
    await p.locator('.tour-choice[value="'+target+'"]').waitFor()
    assert.equal(requests,1)
    assert.equal(await p.locator('.itinerary [role=alert]').count(),0)
    await p.reload({waitUntil:'domcontentloaded'})
    await field.waitFor()
    assert.equal(await current(),target)
    assert.deepEqual(errors,[])
    console.log('PASS',name,'history, menu, login links, picker at 10 sizes, offline/503/empty, retry once and reload')
  }finally{await browser.close()}
}
;(async()=>{for(const name of process.argv.length>2?process.argv.slice(2):['chrome'])await run(name)})()
  .catch(e=>{console.error(e);process.exitCode=1})
