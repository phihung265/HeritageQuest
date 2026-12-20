export type Poi = {
  poiId:string; name:string; description:string; latitude:number; longitude:number
  geofenceRadius:number; status:'ACTIVE'|'INACTIVE'; revision:number
  contentId?:string; story?:string; ownerId?:string; imageUrl?:string; hidden?:boolean
}
export type Tour = {tourId:string; name:string}
export type Quest = {questId:string; poiId:string; expectedPoints:number; active:boolean}
export type Route = {tourId:string; quests:Quest[]; joined:boolean; completed:string[]; fixture?:boolean}

export class RequestError extends Error {
  constructor(readonly status:number, message:string, readonly code?:string) {
    super(message)
  }
}

export type Account={userId:string;name:string;email:string|null;role:'ADMIN'|'ORGANIZER'|'TOURIST'}
export type Login={authenticated:true;account:Account;accessToken:string;sessionId:string;expiresIn:number}
type Action='register'|'login'|'guest'|'refresh'|'password'|'profile'|'logout'
let active:Login|undefined
let renewAt=0
let refreshing:Promise<Login|undefined>|undefined
const events=typeof BroadcastChannel==='function'?new BroadcastChannel('hq-account'):null
events?.addEventListener('message',()=>location.reload())

function expired(){
  active=undefined
  window.dispatchEvent(new Event('hq-expired'))
}

export async function auth(action:Action, data?:Record<string,string>):Promise<Login|undefined>{
  const expected=active?.sessionId
  async function send(){
    const headers=new Headers({'X-HQ-Auth':'1'})
    if(expected)headers.set('X-HQ-Session',expected)
    try{
      // On Workers Free the browser handles the expensive password derivation.
      // The resulting credential is still sensitive and is sent over HTTPS only.
      if(import.meta.env.MODE==='edge'&&data?.password) {
        const email=(data.email||active?.account.email||'').trim().toLowerCase()
        const encoder=new TextEncoder()
        const derive=async(value:string)=>{
          const key=await crypto.subtle.importKey('raw',encoder.encode(value),'PBKDF2',false,['deriveBits'])
          const salt=encoder.encode('heritagequest:v1:'+email)
          const bytes=await crypto.subtle.deriveBits({name:'PBKDF2',hash:'SHA-256',salt,iterations:600000},key,256)
          return btoa(String.fromCharCode(...new Uint8Array(bytes)))
        }
        data={...data,password:await derive(data.password)}
        if(data.currentPassword)data.currentPassword=await derive(data.currentPassword)
      }
      const result=await request<Login|{authenticated:false}>('', 'auth/'+action,{
        method:'POST',headers,body:data?JSON.stringify(data):undefined
      })
      active=result.authenticated?result:undefined
      renewAt=active?Date.now()+1000*(active.expiresIn-60):0
      if(action!=='refresh')events?.postMessage('changed')
      return active
    }catch(e){
      if(e instanceof RequestError&&e.code==='SESSION_ENDED')expired()
      throw e
    }
  }
  return navigator.locks?navigator.locks.request('hq-account',send):send()
}

export async function api<T>(token:string,path:string,init:RequestInit={}):Promise<T>{
  const user=claims(token).sub
  if(!active||active.account.userId!==user)throw new RequestError(401,'Phiên đã thay đổi.')
  if(Date.now()>=renewAt){
    refreshing??=auth('refresh').finally(()=>{refreshing=undefined})
    await refreshing
  }
  if(!active||active.account.userId!==user)throw new RequestError(401,'Phiên đã thay đổi.')
  const current=active.accessToken
  try{return await request<T>(current,path,init)}
  catch(e){
    if(e instanceof RequestError&&e.status===401&&active?.accessToken===current)expired()
    throw e
  }
}

export async function request<T>(token:string, path:string, init:RequestInit={}):Promise<T> {
  const headers = new Headers(init.headers)
  if(token) headers.set('Authorization','Bearer '+token)
  if(init.body) headers.set('Content-Type','application/json')
  const timeout=AbortSignal.timeout(15000)
  const signal=init.signal && AbortSignal.any ? AbortSignal.any([init.signal,timeout]) : timeout
  const response = await fetch('/api/v1/'+path, {...init,headers,cache:'no-store',signal})
  const result = await response.json().catch(()=>null)
  if(!response.ok) {
    const issue = result?.error
    const message = issue?.code==='BAD_CREDENTIALS'?'Email hoặc mật khẩu không đúng.':
      response.status===401?'Phiên không hợp lệ hoặc đã hết hạn. Hãy đăng nhập lại.':
      issue?.message??'Dịch vụ chưa sẵn sàng. Vui lòng thử lại.'
    throw new RequestError(response.status,message,issue?.code)
  }
  if(result?.success!==true||result.data==null) {
    throw new RequestError(502,'Phản hồi máy chủ không hợp lệ. Hãy thử lại.')
  }
  return result.data
}

export function errorText(e:unknown) {
  return e instanceof RequestError ? e.message : 'Không kết nối được máy chủ. Hãy thử lại.'
}

function claims(token:string) {
  try {
    const payload=token.split('.')[1].replace(/-/g,'+').replace(/_/g,'/')
    return JSON.parse(atob(payload))
  } catch {return {}}
}

export function roleOf(token:string):string {return claims(token).role??''}
