// Writes only to the isolated HTTPS preflight stack. Never accepts an external URL.
const {request}=require('playwright')
const {randomUUID}=require('node:crypto')
const {execFileSync}=require('node:child_process')
const assert=require('node:assert/strict')
const origin='https://localhost:17443'
const project='hq-preflight-test'
async function run(){
  const port=execFileSync('docker',['port',project+'-edge-1','443/tcp'],{encoding:'utf8'})
  assert.equal(port.trim(),'127.0.0.1:17443')
  const session=()=>request.newContext({baseURL:origin,ignoreHTTPSErrors:true,extraHTTPHeaders:{Origin:origin,'X-HQ-Auth':'1'}})
  let ctx=await session()
  async function api(method,path,data,token,expected=200){
    const headers=token?{Authorization:'Bearer '+token}:{}
    if(path==='checkin/verify')headers['Idempotency-Key']=randomUUID()
    const r=await ctx.fetch('/api/v1/'+path,{method,data,headers,maxRedirects:0})
    assert.equal(r.status(),expected,path+' returned '+r.status())
    if(path==='auth/register'){
      for(const flag of ['secure','httponly','samesite'])assert.ok(r.headers()['set-cookie'].toLowerCase().includes(flag))
    }
    return (await r.json()).data
  }
  try{
    const id='qa-'+randomUUID()
    const credentials={email:id+'@example.com',password:randomUUID()}
    const user=await api('POST','auth/register',{...credentials,name:'Thử nghiệm'})
    await api('GET','tours/admin',undefined,user.accessToken,403)
    execFileSync('pwsh',['-NoProfile','-File',__dirname+'/set-auth-role.ps1','-Project',project,'-UserId',user.account.userId,'-Role','ORGANIZER'])
    await api('GET','pois',undefined,user.accessToken,401)
    const owner=(await api('POST','auth/login',credentials)).accessToken
    const location={latitude:21.02858,longitude:105.83589}
    await api('POST','pois',{poiId:id,name:'Di tích',description:'Sân',...location,geofenceRadius:50,status:'ACTIVE',story:'Chuyện xưa'},owner,201)
    const tour=await api('POST','tours/admin',{name:'Tham quan',quests:[{poiId:id,expectedPoints:42}]},owner,201)
    const path='tours/'+tour.tourId
    await api('POST','tours/admin/'+tour.tourId+'/publish?revision=1',undefined,owner)
    await ctx.dispose()
    ctx=await session()
    const player=(await api('POST','auth/guest')).accessToken
    await api('POST',path+'/join',undefined,player)
    const q=(await api('GET',path,undefined,player)).quests[0]
    await api('POST','checkin/verify',{...location,tourId:tour.tourId,questId:q.questId,accuracy:5,capturedAt:new Date().toISOString()},player,201)
    for(let i=0;i<30;i++){
      await new Promise(r=>setTimeout(r,2000))
      const reward=await api('GET','rewards/me',undefined,player)
      const result=await api('GET',path,undefined,player)
      if(reward.totalPoints===42&&result.progressPercent===100){
        assert.equal((await api('GET','pois/'+id+'/content',undefined,player)).story,'Chuyện xưa')
        console.log('PASS HTTPS, cookie, role revocation, publish, guest, check-in, unlock, 100%, 42 points')
        return
      }
    }
    throw Error('Sync timeout')
  }finally{await ctx.dispose()}
}
run().catch(e=>{console.error(e);process.exitCode=1})
