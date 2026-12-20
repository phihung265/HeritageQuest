// Public targets are read-only. Browser profiles are disposable.
const assert=require('node:assert/strict')
const {chromium,firefox,webkit}=require('playwright')
const root=new URL(process.argv[2])
if(root.protocol!=='https:'&&!['localhost','127.0.0.1'].includes(root.hostname))throw Error('HTTPS required')
async function main(){
  for(const name of process.argv.slice(3).length?process.argv.slice(3):['chrome']){
    const engine={firefox,webkit}[name]||chromium
    const b=await engine.launch(engine===chromium?{channel:name,headless:true}:{headless:true})
    try{
      const p=await b.newPage({hasTouch:true,reducedMotion:'reduce',ignoreHTTPSErrors:root.hostname==='localhost'})
      p.setDefaultTimeout(18000)
      const errors=[]
      p.on('pageerror',e=>errors.push(e.message))
      await p.goto(root.href,{waitUntil:'domcontentloaded'})
      await p.locator('.hotspot').waitFor()
      const check=async(label)=>{
        await p.evaluate(()=>document.fonts.ready)
        const over=await p.evaluate(()=>Math.max(document.documentElement.scrollWidth,document.body.scrollWidth)-innerWidth)
        assert.ok(over<=1,label+' overflow '+over)
      }
      for(const width of [320,375,390,414,768,1024,1366,1440,1920,844]){
        await p.setViewportSize({width,height:width===844?390:width<500?780:900})
        await check('home '+width)
        await p.getByRole('button',{name:'Cách chơi',exact:true}).tap()
        await p.getByRole('dialog').waitFor()
        await check('dialog '+width)
        await p.keyboard.press('Escape')
        await p.getByRole('dialog').waitFor({state:'hidden'})
        await p.getByRole('searchbox').fill('hau lau')
        await p.locator('.entry').first().waitFor()
        assert.equal(await p.locator('.entry').count(),1)
        await p.getByRole('searchbox').fill('')
        await p.getByRole('button',{name:'Đăng nhập',exact:true}).first().tap()
        await p.locator('.identity-sheet').waitFor()
        await check('account '+width)
        await p.keyboard.press('Escape')
        await p.getByRole('dialog').waitFor({state:'hidden'})
        console.log('PASS',name,width)
      }
      assert.deepEqual(errors,[])
    }finally{await b.close()}
  }
}
main().catch(e=>{console.error(e.message.slice(0,600));process.exitCode=1})
