// Run with Node and Playwright. No database or running service is required.
const assert = require('node:assert/strict')
const {join} = require('node:path')
const {chromium} = require('playwright')

async function main() {
  const browser = await chromium.launch({channel:'chrome', headless:true})
  try {
    const p = await browser.newPage({viewport:{width:320,height:844}, reducedMotion:'reduce'})
    p.setDefaultTimeout(5000)
    const root = join(__dirname, '../progress/src/main/resources/static')
    const errors = []
    const pages = []
    const tour = {tourId:'tour-101',status:'IN_PROGRESS',completedQuests:1,totalQuests:4,progressPercent:25}
    const quest = {questId:'quest-201',status:'COMPLETED',earnedPoints:50}
    let release
    const delay = new Promise(resolve => { release = resolve })
    p.on('pageerror', e => errors.push(e.message))
    await p.route('**/*', async route => {
      const request = route.request()
      const url = new URL(request.url())
      if (url.hostname !== 'progress.test') return route.abort()
      const path = url.pathname
      if (['/index.html','/app.js','/styles.css','/pavilion.svg'].includes(path))
        return route.fulfill({path:join(root,path.slice(1))})
      const user = request.headers()['x-user-id']
      let data
      if (path.endsWith('/tours')) data = user==='empty' ? [] : [tour]
      else if (path.endsWith('/tours/tour-101')) data = {...tour,quests:[quest]}
      else if (path.endsWith('/unlocked-content')) data = [{contentId:'cnt-001-secret-audio'}]
      else if (path.endsWith('/history')) {
        if (user==='slow') await delay
        const page = Number(url.searchParams.get('page'))
        pages.push(page)
        if (page===1 && pages.filter(n=>n===1).length===1)
          return route.fulfill({status:503,json:{success:false,error:{message:'Thử lại'}}})
        data = {page,totalPages:2,items:[{title:user+' / '+page}]}
      } else return route.abort()
      await route.fulfill({json:{success:true,data}})
    })
    await p.goto('http://progress.test/index.html')
    await p.getByText('usr-888 / 0').waitFor()
    assert.equal(await p.getByRole('progressbar').getAttribute('aria-valuenow'),'25')
    assert.equal(await p.locator('#progressFill').evaluate(el=>getComputedStyle(el).transitionDuration),'0s')
    assert.equal((await p.locator('.quest-sub').innerText()).match(/50 điểm/g).length,1)
    assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth))
    const more = p.getByRole('button',{name:'Xem thêm'})
    await more.click()
    await p.getByRole('alert').waitFor()
    await more.click()
    await p.getByText('usr-888 / 1').waitFor()
    assert.deepEqual(pages,[0,1,1])
    assert.equal(await more.isVisible(),false)

    async function load(user) {
      await p.locator('#userIdInput').fill(user)
      await p.locator('#loadBtn').click()
    }
    const pending = p.waitForRequest(r=>r.url().includes('/history?'))
    await load('slow')
    await pending
    await load('empty')
    await p.locator('#questList .empty').waitFor()
    release()
    await p.waitForLoadState('networkidle')
    assert.equal(await p.locator('#historyList li,#unlockList .unlock-card,.quest-item').count(),0)
    assert.equal(await p.locator('#tourSummary').isVisible(),false)
    assert.equal(await p.getByRole('alert').isVisible(),false)
    assert.deepEqual(errors,[])
    console.log('PASS Progress UI, reduced motion, earned points, retry after 503, stale history and empty account')
  } finally {
    await browser.close()
  }
}

main().catch(e=>{console.error(e);process.exitCode=1})
