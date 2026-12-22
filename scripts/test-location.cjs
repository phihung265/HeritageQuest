// Only run against a local QA project. Creates one new guest and checks in twice.
const {chromium}=require('playwright')
const assert=require('node:assert/strict')
const {execFileSync}=require('node:child_process')
const {join}=require('node:path')
const project=process.argv[2]
assert.match(project,/^hq-[a-z0-9-]+-test$/)
const addr=execFileSync('docker',['port',project+'-web-1','80/tcp'],{encoding:'utf8'}).trim()
assert.match(addr,/^127\.0\.0\.1:\d+$/)
const base='http://'+addr
;(async()=>{
  const browser=await chromium.launch({channel:'chrome'})
  try{
    const p=await browser.newPage({viewport:{width:390,height:850},reducedMotion:'reduce'})
    p.setDefaultTimeout(20000)
    const errors=[],calls=[]
    p.on('pageerror',e=>errors.push(e.message))
    await p.addInitScript(()=>Object.defineProperty(navigator,'geolocation',{value:undefined}))
    const click=name=>p.getByRole('button',{name,exact:true}).click()
    await p.route('**/api/v1/checkin/verify',async route=>{
      const req=route.request()
      calls.push([req.headers()['idempotency-key'],req.postData()])
      const res=await route.fetch()
      if(res.status()!==201)errors.push('HTTP '+res.status())
      if(calls.length===1)await route.abort('failed')
      else await route.fulfill({response:res})
    })
    await p.goto(base,{waitUntil:'domcontentloaded'})
    await click('Vào trải nghiệm')
    await click('Tham gia hành trình')
    for(const [index,title] of ['Khuê Văn Các','Nhà bia Tiến sĩ'].entries()){
      const button=p.getByRole('button',{name:'Check-in',exact:true})
      await button.waitFor()
      assert.ok(await button.isDisabled())
      await click('Giả lập vị trí')
      await p.locator('.visit-body .sim-label').filter({hasText:title}).waitFor()
      assert.equal(calls.length,index*2)
      if(process.env.HQ_EVIDENCE)await p.locator('.visit-body').screenshot({path:join(process.env.HQ_EVIDENCE,'gps-'+index+'.png')})
      await click('Check-in')
      if(!index){
        await click('Gửi lại')
        assert.ok(calls[0][0])
        assert.deepEqual(calls[0],calls[1])
      }
      await p.locator('progress[value="'+(index+1)*25+'"]').waitFor()
      if(!index){
        await p.locator('.reward-points strong').filter({hasText:/^50$/}).waitFor()
        await p.locator('#library button').first().waitFor()
        await p.setViewportSize({width:1366,height:850})
        await click('Đến chặng tiếp theo')
      }
    }
    assert.equal(calls.length,3)
    assert.notEqual(calls[1][0],calls[2][0])
    assert.notEqual(JSON.parse(calls[1][1]).latitude,JSON.parse(calls[2][1]).latitude)
    await p.reload({waitUntil:'domcontentloaded'})
    await p.locator('progress[value="50"]').waitFor()
    assert.ok(await p.getByRole('button',{name:'Check-in',exact:true}).isDisabled())
    assert.deepEqual(errors,[])
    console.log('PASS two simulated stops without GPS, replay, 50 points on first stop, reading and reload at 50%')
  }finally{await browser.close()}
})().catch(e=>{console.error(e.message.slice(0,450));process.exitCode=1})
