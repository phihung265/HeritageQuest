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

export async function api<T>(token:string, path:string, init:RequestInit={}):Promise<T> {
  const headers = new Headers(init.headers)
  if(token) headers.set('Authorization','Bearer '+token)
  if(init.body) headers.set('Content-Type','application/json')
  const timeout=AbortSignal.timeout(15000)
  const signal=init.signal && AbortSignal.any ? AbortSignal.any([init.signal,timeout]) : timeout
  const response = await fetch('/api/v1/'+path, {...init,headers,cache:'no-store',signal})
  const result = await response.json().catch(()=>null)
  if(!response.ok) {
    const issue = result?.error
    const message = response.status===401?'Phiên không hợp lệ hoặc đã hết hạn. Hãy đăng nhập lại.':
      issue?.message??'Dịch vụ chưa sẵn sàng. Vui lòng thử lại.'
    throw new RequestError(response.status,message,issue?.code)
  }
  if(path==='demo/session'&&typeof result?.accessToken==='string'&&result.accessToken)return result
  if(result?.success!==true||result.data==null) {
    throw new RequestError(502,'Phản hồi máy chủ không hợp lệ. Hãy thử lại.')
  }
  return result.data
}

export function errorText(e:unknown) {
  return e instanceof RequestError ? e.message : 'Không kết nối được máy chủ. Hãy thử lại.'
}

export function roleOf(token:string):string {
  try {
    const payload=token.split('.')[1].replace(/-/g,'+').replace(/_/g,'/')
    return JSON.parse(atob(payload)).role
  } catch {return ''}
}
