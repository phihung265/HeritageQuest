import { SignJWT, jwtVerify } from 'jose'
import { body, digest, fail, notFound, result, unauthorized } from './http.js'

const encode = s => new TextEncoder().encode(s)
const now = () => Math.floor(Date.now()/1000)
const cookieName = '__Host-hq'
const lifetime = account => (account.email?30:7)*86400
const uuid = () => crypto.randomUUID()
const invalid = () => fail(400,'INVALID','Vui lòng kiểm tra lại thông tin.')
const denied = () => fail(401,'BAD_CREDENTIALS','Email hoặc mật khẩu không đúng.')
const conflict = () => fail(409,'CONFLICT','Tài khoản hoặc phiên đăng nhập đã thay đổi.')
const sessionSql = 'SELECT a.*,s.id FROM accounts a JOIN sessions s ON a.userId=s.owner WHERE s.expires>? AND '
const publicAccount = ({userId,name,email,role}) => ({userId,name,email,role})

async function verifier(env,email,password){
  // Client PBKDF2 output is a password equivalent. Pepper stays in Worker secrets.
  if(typeof password!=='string'||!/^[A-Za-z0-9+/]{43}=$/.test(password))invalid()
  const key=await crypto.subtle.importKey('raw',encode(env.PASSWORD_PEPPER),{name:'HMAC',hash:'SHA-256'},false,['sign'])
  return btoa(String.fromCharCode(...new Uint8Array(await crypto.subtle.sign('HMAC',key,encode(email+'|'+password)))))
}
async function validate(env,account,email,password){
  const computed=await verifier(env,email,password)
  if(!account?.verifier||!crypto.subtle.timingSafeEqual(encode(computed),encode(account.verifier)))denied()
}
function reply(data,secret=''){
  const res=result(data)
  res.headers.set('Set-Cookie',cookieName+'='+secret+'; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age='+(secret?lifetime(data.account):0))
  return res
}
export async function authenticate(req,env){
  const jwt=req.headers.get('Authorization')?.match(/^Bearer (\S{1,2048})$/)?.[1]
  if(!jwt)unauthorized()
  let claims
  try{
    claims=(await jwtVerify(jwt,encode(env.AUTH_SECRET),{algorithms:['HS256'],issuer:'hq',audience:'web'})).payload
  }catch{unauthorized()}
  const account=await env.DB.prepare(sessionSql+'s.id=? AND a.userId=?').bind(now(),claims.sid,claims.sub).first()
  if(!account||account.role!==claims.role)unauthorized()
  return publicAccount(account)
}
export async function auth(req,env,action){
  if(req.headers.get('X-HQ-Auth')!=='1')unauthorized()
  if(!env.AUTH_SECRET||!env.PASSWORD_PEPPER)throw Error('Config')
  const db=env.DB, stmt=(sql,...args)=>db.prepare(sql).bind(...args)
  const secret=req.headers.get('cookie')?.match(/(?:^|;\s*)__Host-hq=([a-f0-9-]{36})(?:;|$)/)?.[1]
  const refresh=secret?await digest(secret):null
  const old=refresh?await stmt(sessionSql+'s.refresh=?',now(),refresh).first():null
  const expected=req.headers.get('X-HQ-Session')
  if(expected&&expected!==old?.id)unauthorized()
  if(old&&action==='login')conflict()
  if(old&&['register','profile','password','logout'].includes(action)&&!expected)unauthorized()
  if(action==='logout'){
    if(old)await stmt('DELETE FROM sessions WHERE refresh=?',refresh).run()
    return reply({authenticated:false})
  }
  const data=['register','login','profile','password'].includes(action)?await body(req):{}
  const email=typeof data.email==='string'?data.email.trim().toLowerCase():''
  const name=typeof data.name==='string'?data.name.trim():''
  if(['register','login'].includes(action)&&(!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)||email.length>254))invalid()
  if(['register','profile'].includes(action)&&(!name||name.length>80))invalid()
  let account=old
  let sid=uuid()
  const writes=[]
  switch(action){
    case 'refresh':
      if(!old)return result({authenticated:false})
      sid=old.id
      break
    case 'guest':
      if(old)conflict()
      account={userId:'guest-'+uuid(),name:'Du khách',email:null,role:'TOURIST'}
      writes.push(stmt('INSERT INTO accounts(userId,name) VALUES(?,?)',account.userId,account.name))
      break
    case 'register': {
      if(old&&(old.email||old.role!=='TOURIST'))conflict()
      const proof=await verifier(env,email,data.password)
      account={userId:old?.userId??'user-'+uuid(),name,email,role:'TOURIST'}
      writes.push(old?
        stmt('UPDATE accounts SET name=?,email=?,verifier=? WHERE userId=? AND email IS NULL AND role=\'TOURIST\'',name,email,proof,old.userId):
        stmt('INSERT INTO accounts(userId,name,email,verifier) VALUES(?,?,?,?)',account.userId,name,email,proof))
      break
    }
    case 'login':
      account=await stmt('SELECT * FROM accounts WHERE email=?',email).first()
      await validate(env,account,email,data.password)
      break
    case 'password':
      if(!old?.email)unauthorized()
      await validate(env,old,old.email,data.currentPassword)
      writes.push(stmt('UPDATE accounts SET verifier=? WHERE userId=? AND verifier=?',await verifier(env,old.email,data.password),old.userId,old.verifier))
      break
    case 'profile':
      if(!old?.email)unauthorized()
      account={...old,name}
      writes.push(stmt('UPDATE accounts SET name=? WHERE userId=?',name,old.userId))
      break
    default: notFound()
  }
  const next=uuid(), hash=await digest(next)
  if(action==='refresh'){
    const updated=await stmt('UPDATE sessions SET refresh=?,expires=? WHERE id=? AND refresh=? AND expires>?',hash,now()+lifetime(account),sid,refresh,now()).run()
    if(!updated.meta.changes)unauthorized()
    return issue(env,account,sid,next)
  }
  // The old session must still exist when changing credentials.
  // A failed compare-and-swap violates the NOT NULL constraint and rolls back the batch.
  if(old){
    writes.unshift(stmt('UPDATE sessions SET refresh=? WHERE id=? AND refresh=?',hash,old.id,refresh))
    writes.splice(1,0,stmt('INSERT INTO sessions(id,owner,refresh,expires) VALUES(?,(SELECT owner FROM sessions WHERE id=? AND refresh=?),?,?)',
      uuid(),old.id,hash,'guard-'+hash,0))
    writes.push(stmt('DELETE FROM sessions WHERE refresh=?','guard-'+hash))
    writes.push(stmt(action==='password'?'DELETE FROM sessions WHERE owner=?':'DELETE FROM sessions WHERE id=?',action==='password'?old.userId:old.id))
  }
  const proof=action==='login'?account.verifier:null
  writes.push(stmt('INSERT INTO sessions(id,owner,refresh,expires) VALUES(?,(SELECT userId FROM accounts WHERE userId=? AND (? IS NULL OR verifier=?)),?,?)',
    sid,account.userId,proof,proof,hash,now()+lifetime(account)))
  try{await db.batch(writes)}catch(e){
    if(/UNIQUE constraint failed: accounts.email/.test(e.message))fail(409,'EMAIL_TAKEN','Email đã được đăng ký.')
    if(/NOT NULL constraint failed: sessions.owner/.test(e.message))unauthorized()
    throw e
  }
  return issue(env,account,sid,next)
}
async function issue(env,account,sid,next){
  const accessToken=await new SignJWT({sid,role:account.role}).setProtectedHeader({alg:'HS256'})
    .setSubject(account.userId).setIssuer('hq').setAudience('web').setIssuedAt().setExpirationTime('10m').sign(encode(env.AUTH_SECRET))
  return reply({authenticated:true,accessToken,expiresIn:600,sessionId:sid,account:publicAccount(account)},next)
}
