function result(data,status=200){
  return Response.json(status<400?{success:true,data}:{success:false,error:data},{
    status,headers:{'Cache-Control':'no-store','X-Content-Type-Options':'nosniff'}
  })
}
function fail(status,code,message){throw result({code,message},status)}
const notFound=()=>fail(404,'NOT_FOUND','Không tìm thấy nội dung.')
const unauthorized=()=>fail(401,'SESSION_ENDED','Vui lòng mở lại sổ của bạn.')
async function digest(value){
  const hash=await crypto.subtle.digest('SHA-256',new TextEncoder().encode(value))
  return Array.from(new Uint8Array(hash),n=>n.toString(16).padStart(2,'0')).join('')
}
function alias(player){return 'Du khách '+player.slice(-8).toUpperCase()}
async function body(req){
  if(!req.headers.get('content-type')?.startsWith('application/json')||Number(req.headers.get('content-length'))>32768)
    fail(400,'FORMAT','Yêu cầu không hợp lệ.')
  if(!req.body)fail(400,'FORMAT','Thiếu nội dung.')
  const reader=req.body.getReader()
  let bytes=0,text=''
  const decoder=new TextDecoder()
  while(true){
    const {done,value}=await reader.read()
    if(done)break
    bytes+=value.byteLength
    if(bytes>32768){
      await reader.cancel()
      fail(413,'TOO_LARGE','Nội dung quá dài.')
    }
    text+=decoder.decode(value,{stream:true})
  }
  let data
  try{data=JSON.parse(text+decoder.decode())}catch{fail(400,'FORMAT','Dữ liệu không hợp lệ.')}
  if(!data||typeof data!=='object'||Array.isArray(data))fail(400,'FORMAT','Dữ liệu không hợp lệ.')
  return data
}
export {result,fail,notFound,unauthorized,digest,alias,body}
