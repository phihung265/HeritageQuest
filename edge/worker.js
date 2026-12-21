import {auth,authenticate} from './auth.js'
import {loadCatalog,explore,edit,view,forbidden} from './catalog.js'
import {result,fail,notFound,alias} from './http.js'
import {verify} from './checkin.js'
import {integerParam,progress,summary} from './progress.js'

// Only wrap the two public, side-effect-free reads. Never replay an auth or
// check-in request, or retry quotas, bad SQL, missing configuration or schema.
function transientReadError(e){
  const reason=[e?.message,e?.cause?.message].join(' ')
  return /SQLITE_BUSY|database is locked|network connection lost|D1 DB.*reset|(?:export|backup) (?:is )?in progress/i.test(reason)
}
async function publicRead(read){
  try{return await read()}
  catch(e){
    if(!transientReadError(e))throw e
    await new Promise(resolve=>setTimeout(resolve,250+Math.random()*250))
    return read()
  }
}

async function api(req,env,url){
  const path=url.pathname.slice('/api/v1/'.length)
  const get=req.method==='GET', login=path.startsWith('auth/')
  if(!get&&(!['POST','DELETE','PUT'].includes(req.method)||req.headers.get('Origin')!==url.origin))
    fail(403,'ORIGIN','Vui lòng mở trang HeritageQuest chính thức.')
  if(Number(req.headers.get('Content-Length'))>32768)fail(413,'TOO_LARGE','Nội dung quá dài.')
  const limiter=login&&path!=='auth/refresh'?env.AUTH_LIMIT:env.API_LIMIT
  if(!(await limiter.limit({key:req.headers.get('CF-Connecting-IP')||'local'})).success)
    fail(429,'RATE_LIMITED','Bạn thao tác quá nhanh. Hãy thử lại sau một phút.')
  const db=env.DB
  if(get&&path==='health'){
    if(!env.AUTH_SECRET||!env.PASSWORD_PEPPER)throw Error('Config')
    const [,trigger]=await publicRead(()=>db.batch([
      db.prepare('SELECT visits.checkin_id FROM sessions,visits,accounts,catalog,journeys,awards LIMIT 0'),
      db.prepare("SELECT 1 FROM sqlite_schema WHERE type='trigger' AND name='visit_awards'")
    ]))
    if(!trigger.results.length)throw Error('Schema')
    return result({status:'UP'})
  }
  if(login&&req.method==='POST')return auth(req,env,path.slice(5))
  if(get&&path==='explore')return explore(await publicRead(()=>loadCatalog(db)))
  const actor=await authenticate(req,env),player=actor.userId
  if(path==='checkin/verify'&&!['TOURIST','ADMIN'].includes(actor.role))forbidden()
  if(get&&path==='rewards/me'){
    const [scores,earned]=await db.batch([
      db.prepare('SELECT COALESCE(SUM(points),0) AS total FROM visits WHERE player=?').bind(player),
      db.prepare(`SELECT b.doc,a.earned_at FROM awards a JOIN catalog b ON b.kind='badge' AND b.id=a.code
        WHERE a.player=? ORDER BY a.earned_at DESC,a.code`).bind(player)
    ])
    const badges=earned.results.map(r=>{
      const {code,name,description}=JSON.parse(r.doc)
      return {code,name,description,awardedAt:r.earned_at}
    })
    return result({userId:player,totalPoints:scores.results[0].total,badges})
  }
  const c=await loadCatalog(db)
  const {points,tours,poi,route,quest}=c
  if(path.startsWith('tours/admin')||path.startsWith('rewards/admin')||!get&&path.startsWith('pois'))
    return edit(db,actor,req,path,url,c)
  if(get&&path==='pois')return result(points.map(p=>view(actor,p)).filter(Boolean))
  if(get&&path==='tours')return result(tours.map(({tourId,name})=>({tourId,name})))
  if(req.method==='POST'&&path==='checkin/verify')return verify(req,db,player,c)
  const [,scope,id,action]=/^([a-z]+)\/([a-zA-Z0-9_-]+)(?:\/([a-z]+))?$/.exec(path)||[]
  if(scope==='tours'&&route(id)&&action==='join'&&req.method==='POST'){
    await db.prepare('INSERT OR IGNORE INTO journeys(player,tour,joined_at) VALUES(?,?,?)').bind(player,id,new Date().toISOString()).run()
    return result({joined:true})
  }
  if(!get)notFound()
  const board=/^rewards\/tours\/(tour-[a-z0-9-]+)\/leaderboard$/.exec(path)
  if(board&&route(board[1])){
    const limit=integerParam(url.searchParams,'limit',20,1,100)
    const {results}=await db.prepare(`SELECT player,SUM(points) AS score,RANK() OVER (ORDER BY SUM(points) DESC) AS place
      FROM visits WHERE tour=? GROUP BY player ORDER BY score DESC,player LIMIT ?`).bind(board[1],limit).all()
    return result(results.map(r=>({userId:alias(r.player),rank:r.place,points:r.score})))
  }
  const {results:visits}=await db.prepare('SELECT quest,tour,points,checked_at FROM visits WHERE player=? ORDER BY checked_at DESC,rowid DESC').bind(player).all()
  if(path.startsWith('progress/')||path==='tours/mine'){
    const joined=path==='progress/history'||path==='tours/mine'?
      (await db.prepare('SELECT tour,joined_at FROM journeys WHERE player=? ORDER BY joined_at DESC').bind(player).all()).results:[]
    if(path==='tours/mine')return result(joined.map(r=>({tourId:r.tour,name:route(r.tour).name,joined:true,joinedAt:r.joined_at})))
    return progress(path,url.searchParams,visits,joined,c)
  }
  if(scope==='tours'&&route(id)){
    const tour=route(id)
    const quests=tour.quests.map((q,i)=>({...q,questOrder:i+1}))
    if(action==='quests')return result(quests)
    if(!action){
      const completed=visits.filter(v=>v.tour===id).map(v=>v.quest).reverse()
      const joined=await db.prepare('SELECT 1 FROM journeys WHERE player=? AND tour=?').bind(player,id).first()
      return result({...summary(tour,visits),name:tour.name,quests,joined:!!joined,completed})
    }
  }
  if(scope==='pois'&&poi(id)){
    if(!action&&view(actor,poi(id)))return result(view(actor,poi(id)))
    if(action==='content'){
      if(!visits.some(v=>quest(v.quest).poiId===id))fail(403,'CONTENT_LOCKED','Hãy check-in để mở bài đọc.')
      const {contentId,story}=poi(id)
      if(!contentId)notFound()
      return result({poiId:id,contentId,story})
    }
  }
  notFound()
}
export default {
  async scheduled(event,env){
    // Bound scheduled cleanup to protect the daily D1 write allowance.
    await env.DB.prepare('DELETE FROM sessions WHERE id IN (SELECT id FROM sessions WHERE expires<=? ORDER BY expires LIMIT 500)').bind(Math.floor(event.scheduledTime/1000)).run()
  },
  async fetch(req,env){
    const url=new URL(req.url)
    if(!url.pathname.startsWith('/api/'))return env.ASSETS.fetch(req)
    try{
      if(!url.pathname.startsWith('/api/v1/'))notFound()
      return await api(req,env,url)
    }catch(e){
      if(e instanceof Response){
        if(e.status===429)e.headers.set('Retry-After','60')
        return e
      }
      const route=['/api/v1/health','/api/v1/explore'].includes(url.pathname)?url.pathname:'other'
      const category=transientReadError(e)?'transient':/^D1_/.test(e?.message)?'database':'unexpected'
      console.error('Request failed',route,category,req.headers.get('cf-ray'))
      const response=result({code:'UNAVAILABLE',message:'Dịch vụ tạm gián đoạn. Vui lòng thử lại.'},503)
      if(category==='transient')response.headers.set('Retry-After','2')
      return response
    }
  }
}
