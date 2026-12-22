// One disposable synthetic player. No public check-ins or leaderboard entries.
const {chromium}=require('playwright')
const {randomUUID}=require('node:crypto')
const assert=require('node:assert/strict')
const host=process.argv[2]||'http://127.0.0.1:18771'
if(!['http://127.0.0.1:18771','https://hanoi.heritagequest-vn.workers.dev'].includes(host))throw Error('Unexpected target')
async function run(){
  const browser=await chromium.launch({channel:'chrome'})
  try{
    const p=await browser.newPage({viewport:{width:390,height:844},hasTouch:true})
    p.setDefaultTimeout(18000)
    const errors=[]
    p.on('pageerror',e=>errors.push(e.name))
    p.on('response',r=>{if(r.url().includes('/api/')&&r.status()>=400)console.log(new URL(r.url()).pathname,r.status())})
    await p.goto(host,{waitUntil:'domcontentloaded'})
    const click=name=>p.getByRole('button',{name,exact:true}).first().tap()
    const dialog=p.getByRole('dialog')
    const field=(name,value)=>dialog.locator('[name="'+name+'"]').fill(value)
    const submit=name=>dialog.getByRole('button',{name,exact:true}).tap()
    const email='qa-'+randomUUID()+'@example.invalid',pass=randomUUID()
    const local=host==='http://127.0.0.1:18771'
    if(local){
      const password=dialog.locator('[name=password]')
      for(const close of [()=>p.keyboard.press('Escape'),()=>submit('Đóng'),()=>p.touchscreen.tap(4,4)]){
        await click('Đăng nhập')
        await dialog.locator('[name=email]:focus').waitFor()
        assert.equal(await password.inputValue(),'')
        assert.equal(await password.getAttribute('type'),'password')
        await field('password','sample-only')
        await submit('Hiện mật khẩu')
        assert.equal(await password.getAttribute('type'),'text')
        await close()
        await password.waitFor({state:'detached'})
      }
      console.log('PASS login focus and password reset after Escape, close button and backdrop')
    }
    await click('Vào trải nghiệm')
    await p.locator('.tour-choice').waitFor()
    await p.getByRole('button',{name:/Tham gia hành trình/}).tap()
    await p.locator('progress').first().waitFor()
    // Never submit simulated positions or scores to a public deployment.
    if(local){
      await p.context().grantPermissions(['geolocation'],{origin:host})
      const {data}=await (await p.request.get(host+'/api/v1/explore')).json()
      const point=data.places.find(p=>p.poiId==='poi-001')
      await p.context().setGeolocation({latitude:21.02,longitude:105.83589,accuracy:5})
      await click('Lấy vị trí')
      await p.locator('.fix-info').waitFor()
      const rejected=p.waitForResponse(r=>r.url().endsWith('/api/v1/checkin/verify'))
      await click('Check-in')
      const outside=await rejected
      assert.equal(outside.status(),422)
      assert.equal((await outside.json()).error.code,'GEOFENCE_OUT_OF_RANGE')
      const notice=p.locator('.visit-body [role=status]')
      await notice.filter({hasText:/ngoài vùng check-in.*Lấy vị trí/}).waitFor()
      assert.doesNotMatch(await notice.innerText(),/GEOFENCE_OUT_OF_RANGE/)
      assert.equal(await p.locator('progress').first().getAttribute('value'),'0')
      await p.context().setGeolocation({latitude:point.latitude,longitude:point.longitude,accuracy:4})
      await click('Lấy vị trí')
      await p.locator('.fix-info').filter({hasText:point.latitude.toFixed(5)}).waitFor()
      let first,retries=0
      await p.route('**/api/v1/checkin/verify',async r=>{
        const sent={key:r.request().headers()['idempotency-key'],payload:r.request().postData()}
        if(!first){
          first=sent
          const saved=await r.fetch()
          assert.equal(saved.status(),201)
          await r.abort('failed')
        }else{
          assert.deepEqual(sent,first)
          if(++retries===1){
            await r.fulfill({status:503,json:{success:false,error:{code:'UNAVAILABLE',message:'Tạm gián đoạn.'}}})
          }else if(retries===2){
            await r.fulfill({status:429,json:{success:false,error:{code:'RATE_LIMITED',message:'Hãy thử lại sau.'}}})
          }else await r.continue()
        }
      })
      await click('Check-in')
      await click('Gửi lại')
      await p.getByText(/Tạm gián đoạn/).first().waitFor()
      assert.match(await notice.innerText(),/Gửi lại.*vị trí đã gửi/)
      await click('Gửi lại')
      await p.getByText(/RATE_LIMITED|Hãy thử lại sau/).first().waitFor()
      await click('Gửi lại')
      await p.locator('progress[value="25"]').waitFor()
      assert.equal(retries,3)
      await p.locator('.reward-points strong').filter({hasText:/^50$/}).waitFor()
      await p.locator('#library button').first().tap()
      await p.locator('#library .reader').waitFor()
      console.log('PASS local geolocation, lost receipt, 503, 429, same-key retry, 25%, 50 points and opened reading')
    }
    await p.reload({waitUntil:'domcontentloaded'})
    await p.locator('.tour-choice').waitFor()
    await click('Khách')
    await submit('Đăng ký và giữ tiến độ')
    await field('name','Kiểm thử')
    await field('email',email)
    await field('password',pass)
    await field('confirmation',pass)
    await submit('Tạo tài khoản')
    await dialog.getByText(/Đã lưu toàn bộ tiến độ/).waitFor()
    // A tap can finish before the server clears the session cookie. Never reload mid-logout.
    const logout=p.waitForResponse(r=>r.url().endsWith('/auth/logout'))
    await submit('Đăng xuất')
    assert.equal((await logout).status(),200)
    await p.getByRole('button',{name:'Đăng nhập',exact:true}).first().waitFor()
    assert.ok(!(await p.context().cookies(host)).some(c=>c.name==='__Host-hq'))
    const unavailable=r=>r.fulfill({status:503,json:{success:false,error:{code:'UNAVAILABLE',message:'Phiên tạm gián đoạn.'}}})
    async function retryRestore(authenticated){
      await p.route('**/api/v1/auth/refresh',unavailable,{times:1})
      await p.reload({waitUntil:'domcontentloaded'})
      await p.locator('.hero').getByText('Phiên tạm gián đoạn.').waitFor()
      assert.equal(await p.getByRole('button',{name:'Đăng nhập',exact:true}).count(),0)
      const restored=p.waitForResponse(r=>r.url().endsWith('/auth/refresh'))
      await click('Thử lại phiên đăng nhập')
      const reply=await restored
      assert.equal(reply.status(),200)
      assert.equal((await reply.json()).data.authenticated,authenticated)
    }
    if(local)await retryRestore(false)
    await click('Đăng nhập')
    await field('email',email)
    await field('password',pass)
    if(local){
      await p.route('**/api/v1/auth/login',unavailable,{times:1})
      await submit('Đăng nhập')
      await dialog.getByRole('alert').filter({hasText:'Phiên tạm gián đoạn.'}).waitFor()
    }
    await submit('Đăng nhập')
    await p.locator('.tour-choice').waitFor()
    if(local){
      const actions=[]
      p.on('request',req=>{
        if(req.url().startsWith(host+'/api/v1/auth/'))actions.push(req.url().split('/').pop())
      })
      await retryRestore(true)
      await p.locator('.tour-choice').waitFor()
      assert.deepEqual(actions,['refresh','refresh'])
      console.log('PASS 503 on login and startup with and without a session, no duplicate login or guest')
    }
    assert.equal(await p.getByRole('button',{name:/Tham gia hành trình/}).count(),0)
    if(host==='http://127.0.0.1:18771')await p.locator('progress[value="25"]').waitFor()
    await click('Hồ sơ')
    assert.equal(await dialog.locator('[name=name]').inputValue(),'Kiểm thử')
    await submit('Đăng xuất')
    await p.getByRole('button',{name:'Đăng nhập',exact:true}).first().waitFor()
    assert.deepEqual(errors,[])
    console.log('PASS Chrome 390px guest, join, reload, register, logout, login, profile and restored membership')
  }finally{await browser.close()}
}
run().catch(e=>{console.error(e.message);process.exitCode=1})
