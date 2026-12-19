// Run only against the isolated local stack. Creates a point, a published tour and a disabled badge.
const {chromium} = require('playwright')
const {execFileSync} = require('node:child_process')
const {join} = require('node:path')
const assert = require('node:assert/strict')

async function main() {
  const base = new URL(process.argv[2])
  assert.ok(['localhost','127.0.0.1'].includes(base.hostname) && base.protocol==='http:')
  const stamp = Date.now()
  const testName = 'Tour kiểm thử '+stamp
  const browser = await chromium.launch({channel:'chrome',headless:true})
  try {
    const p = await browser.newPage({viewport:{width:390,height:844}})
    p.setDefaultTimeout(20000)
    const errors = []
    p.on('pageerror',e=>errors.push(e.message))
    p.on('dialog',d=>d.accept())
    const click = name=>p.getByRole('button',{name,exact:true}).click()
    async function checkWidth(){
      const [width,viewport] = await p.evaluate(()=>[document.documentElement.scrollWidth,innerWidth])
      assert.ok(width<=viewport,'Horizontal overflow at '+viewport+'px')
    }
    await p.goto(base.origin,{waitUntil:'domcontentloaded'})
    await checkWidth()
    await click('Mở menu')
    assert.ok(await p.locator('#menu a').first().evaluate(el=>el===document.activeElement))
    await p.keyboard.press('Escape')
    await click('Cách chơi')
    const dialog=p.getByRole('dialog')
    await dialog.waitFor()
    await p.keyboard.press('Escape')
    await dialog.waitFor({state:'hidden'})
    await p.locator('.postcard').first().click()
    await dialog.getByText('Khuê Văn Các',{exact:true}).waitFor()
    await dialog.getByRole('button',{name:'Vào trải nghiệm'}).click()
    await p.locator('.tour-picker select').waitFor()
    assert.equal(await p.locator('.tour-picker select').inputValue(),'tour-101')
    console.log('PASS mobile guide, preview and route selection')
    await p.getByRole('button',{name:/Tham gia hành trình/}).click()
    await click('Trong vùng')
    await p.locator('.user-location').waitFor()
    let original
    await p.route('**/api/v1/checkin/verify',async route=>{
      const request=route.request()
      const attempt={key:request.headers()['idempotency-key'],body:request.postData()}
      if(!original){
        original=attempt
        const response=await route.fetch()
        assert.equal(response.status(),201)
        await route.fulfill({status:200,contentType:'application/json',body:'{}'})
      }else{
        assert.deepEqual(attempt,original)
        await route.continue()
      }
    })
    await click('Check-in')
    await click('Gửi lại')
    await p.locator('.celebrate').waitFor()
    await p.locator('#library button').first().waitFor()
    await checkWidth()
    assert.equal(await p.locator('progress').getAttribute('value'),'25')
    assert.ok(await p.locator('.stops').evaluate(el=>el.scrollWidth<=el.clientWidth))
    assert.ok(await p.locator('.stops .checked').first().getAttribute('aria-label').then(label=>label.includes('đã hoàn thành')))
    assert.ok(await p.locator('.landmark img').evaluate(i=>i.naturalWidth>0))
    assert.equal(await p.locator('#routes').count(),0)
    await p.locator('#library button').first().click()
    await p.locator('#library .reader').waitFor()
    console.log('PASS tourist, image, check-in, progress and library')

    await click('Đổi tài khoản')
    await p.locator('summary').click()
    const jwt = execFileSync('pwsh',['-NoProfile','-File',join(__dirname,'token.ps1'),
      '-Role','ADMIN','-UserId','qa-'+stamp],{encoding:'utf8'}).trim()
    await p.locator('#token').fill(jwt)
    await click('Kết nối')
    await p.locator('#routes').waitFor()
    await checkWidth()
    const point = p.locator('#points')
    const input = {poiId:'poi-'+stamp,name:'Điểm '+stamp,description:'Tham quan',story:'Bài đọc',
      latitude:'21.0285866',longitude:'105.8358909',imageUrl:'/images/poi-001.jpg'}
    for(const [key,value] of Object.entries(input))await point.locator('[name="'+key+'"]').fill(value)
    await click('Lưu điểm')
    await point.getByText('Đã lưu '+input.name+'.').waitFor()
    await point.locator('[name=hidden]').check()
    await click('Lưu điểm')
    await point.getByText(new RegExp(input.poiId+' .*Đã ẩn')).waitFor()
    await point.locator('[name=hidden]').uncheck()
    await click('Lưu điểm')
    await point.getByText(new RegExp(input.poiId+' .*Đang mở')).waitFor()
    console.log('PASS admin POI create, hide and restore')

    await p.locator('#routes input').first().fill(testName)
    await click('Thêm chặng')
    await p.locator('#routes select').first().selectOption(input.poiId)
    await click('Thêm chặng')
    await p.locator('#routes select').nth(1).selectOption('poi-002')
    await p.locator('#routes .stage').nth(1).getByRole('button',{name:'Lên',exact:true}).click()
    assert.equal(await p.locator('#routes select').first().inputValue(),'poi-002')
    await click('Lưu bản nháp')
    await p.getByText('Đã lưu bản nháp.').waitFor()
    await checkWidth()
    await p.setViewportSize({width:1366,height:850})
    await click('Xuất bản')
    await p.getByText(/Đã xuất bản. Tour đã có/).waitFor()
    await p.locator('.tour-picker select').selectOption({label:testName})
    await p.getByRole('heading',{name:'Nhà bia Tiến sĩ',exact:true}).waitFor()
    await checkWidth()
    console.log('PASS admin reorder, publish and switch tour, desktop and mobile widths')

    await click('Quản lý huy hiệu')
    const rewards = p.locator('section[aria-labelledby=reward-heading]')
    await rewards.getByLabel('Mã huy hiệu').fill('TEST_'+stamp)
    await rewards.getByLabel('Tên',{exact:true}).fill('Huy hiệu '+stamp)
    await rewards.getByLabel('Mô tả').fill('Kiểm thử')
    await rewards.getByLabel('Bật huy hiệu').uncheck()
    await click('Lưu huy hiệu')
    await rewards.getByText('Đã lưu huy hiệu.').waitFor()
    await rewards.getByText('Huy hiệu '+stamp).waitFor()
    assert.deepEqual(errors,[])
    console.log('PASS admin badge management and no browser exceptions')

    await click('Thêm điểm')
    await point.locator('[name=name]').fill('Chưa lưu')
    await click('Thêm điểm')
    assert.equal(await point.locator('[name=name]').inputValue(),'')
    await point.locator('.point-list button').filter({hasText:input.poiId}).click()
    await point.locator('[name=name]').fill('Nội dung đang sửa')
    const external=await p.request.get(base.origin+'/api/v1/pois/'+input.poiId,
      {headers:{Authorization:'Bearer '+jwt}})
    assert.equal(external.status(),200)
    const {ownerId,contentId,...updated}=(await external.json()).data
    const updatePoint=data=>p.request.put(base.origin+'/api/v1/pois/'+input.poiId,{
      headers:{Authorization:'Bearer '+jwt},data
    })
    const invalid=await updatePoint({...updated,ownerId,contentId})
    assert.equal(invalid.status(),400)
    const put=await updatePoint({...updated,name:'Người khác đã sửa'})
    assert.equal(put.status(),200)
    await p.locator('.tour-picker select').selectOption('tour-101')
    await p.getByRole('heading',{name:'Khuê Văn Các',exact:true}).waitFor()
    assert.equal(await point.locator('[name=name]').inputValue(),'Nội dung đang sửa')
    await click('Lưu điểm')
    await point.getByText(/Dữ liệu đã thay đổi/).waitFor()
    await point.getByRole('button',{name:'Tải lại',exact:true}).click()
    await point.getByText('Đã tải lại danh sách.').waitFor()
    assert.equal(await point.locator('[name=name]').inputValue(),'Người khác đã sửa')
    console.log('PASS POI reset, concurrent edit and draft preservation across tour changes')

    const lostName='Mất phản hồi '+stamp
    await p.locator('#routes input').first().fill(lostName)
    await click('Thêm chặng')
    await p.locator('#routes select').first().selectOption('poi-001')
    await click('Lưu bản nháp')
    await p.getByText('Đã lưu bản nháp.').waitFor()
    let published=0
    await p.route('**/publish?revision=*',async route=>{
      const reply=await route.fetch()
      assert.equal(reply.status(),200)
      published++
      await route.abort('failed')
    })
    await click('Xuất bản')
    await p.getByText(/Đã xuất bản. Tour đã có/).waitFor()
    assert.equal(published,1)
    assert.equal(await p.locator('.tour-picker option').filter({hasText:lostName}).count(),1)
    assert.deepEqual(errors,[])
    console.log('PASS publication recovered after lost response with one POST')
  } finally {
    await browser.close()
  }
}
main().catch(e=>{console.error(e.message.slice(0,500));process.exitCode=1})
