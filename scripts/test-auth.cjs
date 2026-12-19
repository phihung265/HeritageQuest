// Run only against an isolated Compose project. No credentials are written to disk.
const assert=require('node:assert/strict')
const {execFileSync}=require('node:child_process')
const {randomUUID}=require('node:crypto')
const {join}=require('node:path')

async function main(){
  const project=process.argv[2]
  assert.match(project,/^hq-[a-z0-9-]+-test$/)
  const services=execFileSync('docker',['ps','--filter','label=com.docker.compose.project='+project,
    '--format','{{.Label "com.docker.compose.service"}}'],{encoding:'utf8'}).trim().split(/\r?\n/)
  assert.ok(services.includes('gateway'),'Gateway must be running')
  assert.ok(!services.includes('auth'),'Auth must run inside Gateway')
  const address=execFileSync('docker',['compose','-p',project,'-f','compose.yaml','port','web','80'],{encoding:'utf8'}).trim()
  assert.match(address,/^127\.0\.0\.1:\d+$/)
  const root='http://'+address+'/api/v1/'
  const form={email:'auth-'+randomUUID()+'@example.com',password:randomUUID()}
  async function post(action,body={},session={},status=200,client=true){
    const headers={'Content-Type':'application/json'}
    if(session.cookie)headers.Cookie=session.cookie
    if(session.id)headers['X-HQ-Session']=session.id
    if(client)headers['X-HQ-Auth']='1'
    const res=await fetch(root+'auth/'+action,{method:'POST',headers,body:JSON.stringify(body)})
    assert.equal(res.status,status,action+' HTTP '+res.status)
    const json=await res.json()
    assert.equal(json.success,status===200)
    if(status!==200)return json.error.code
    const data=json.data
    assert.equal(data.account?.passwordHash,undefined)
    if(!data.authenticated)return null
    const sc=res.headers.get('set-cookie')
    assert.ok(sc.includes('HttpOnly')&&sc.includes('SameSite=Strict')&&sc.includes('Path=/api/v1/auth/'))
    assert.ok(res.headers.get('cache-control').includes('no-store'))
    return {cookie:sc.split(';')[0],id:data.sessionId,account:data.account,token:data.accessToken}
  }
  async function check(s,route,status){
    const r=await fetch(root+route,{headers:{Authorization:'Bearer '+s.token}})
    assert.equal(r.status,status,route+' HTTP '+r.status)
  }
  function role(s,role){
    execFileSync('pwsh',['-NoProfile','-File',join(__dirname,'set-auth-role.ps1'),
      '-Role',role,'-UserId',s.account.userId,'-Project',project])
  }
  const registration={...form,name:'Người thử'}
  await post('guest',{}, {},403,false)
  await post('register',{...registration,role:'ADMIN'}, {},400)
  await post('register',{...registration,password:'weak'}, {},400)
  await post('register',{...registration,password:'đ'.repeat(37)}, {},400)
  await post('register',{...registration,email:'invalid'}, {},400)
  const guest=await post('guest')
  assert.equal(guest.account.email,null)
  await check(guest,'tours/admin',403)
  await post('register',registration,{...guest,id:randomUUID()},401)
  const member=await post('register',registration,guest)
  assert.equal(member.account.userId,guest.account.userId)
  assert.equal(member.account.role,'TOURIST')
  await check(guest,'tours',401)
  await check(member,'tours',200)
  await post('register',{...registration,email:form.email.toUpperCase()}, {},409)
  await post('login',{...form,password:randomUUID()}, {},401)
  console.log('PASS guest ownership, role restrictions, email uniqueness and password requirements')
  const next=await post('refresh',{},member)
  assert.ok(next.cookie!==member.cookie&&next.token!==member.token)
  await post('refresh',{},member,401)
  await check(next,'rewards/admin/badges',403)
  const other=await post('login',{...form,email:form.email.toUpperCase()})
  const newPassword=randomUUID()
  await post('password',{currentPassword:randomUUID(),password:newPassword},next,400)
  const changed=await post('password',{currentPassword:form.password,password:newPassword},next)
  await check(next,'tours',401)
  await check(other,'tours',401)
  await post('refresh',{},other,401)
  await post('login',form,{},401)
  await check(changed,'tours',200)
  await post('logout',{},changed)
  await check(changed,'tours',401)
  await post('refresh',{},changed,401)
  console.log('PASS rotating refresh cookie, logout, password change and multi-session revocation')
  form.password=newPassword
  role(changed,'ORGANIZER')
  const organizer=await post('login',form)
  await check(organizer,'tours/admin',200)
  await check(organizer,'rewards/admin/badges',403)
  role(organizer,'ADMIN')
  await check(organizer,'tours/admin',401)
  const admin=await post('login',form)
  await check(admin,'rewards/admin/badges',200)
  await post('logout',{},admin)
  console.log('PASS operator role changes, organizer and admin permissions')
}
main().catch(e=>{console.error(e.message.slice(0,200));process.exitCode=1})
