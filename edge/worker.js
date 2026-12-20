import {auth,authenticate} from './auth.js'
import {loadCatalog,explore,edit,view} from './catalog.js'
import {result,fail,notFound,alias} from './http.js'
import {verify,completed,journal} from './checkin.js'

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
    await db.prepare('SELECT 1 FROM sessions,visits,accounts,catalog,journeys,awards LIMIT 0').all()
    await db.prepare('SELECT id FROM catalog LIMIT 1').first()
    return result({status:'UP'})
  }
  if(login&&req.method==='POST')return auth(req,env,path.slice(5))
  if(get&&path==='explore')return explore(await loadCatalog(db))
  const actor=await authenticate(req,env),player=actor.userId
  const c=await loadCatalog(db)
  const {points,tours,poi,route,quest,badges}=c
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
    const {results}=await db.prepare('SELECT player,SUM(points) AS score FROM visits WHERE tour=? GROUP BY player ORDER BY score DESC,player LIMIT 50').bind(board[1]).all()
    return result(results.map((r,i)=>({userId:alias(r.player),rank:i+1,points:r.score})))
  }
  const {results:visits}=await db.prepare('SELECT quest,tour,points,checked_at FROM visits WHERE player=? ORDER BY checked_at DESC,quest DESC').bind(player).all()
  const membership=tid=>db.prepare('SELECT joined_at FROM journeys WHERE player=? AND tour=?').bind(player,tid).first()
  if(scope==='tours'&&route(id)){
    const {tourId,name,quests}=route(id)
    if(action==='quests')return result(quests)
    if(!action){
      const done=visits.filter(v=>v.tour===id).map(v=>v.quest).reverse()
      return result({tourId,name,quests,joined:!!(await membership(id)),completed:done,progressPercent:Math.floor(100*done.length/quests.length)})
    }
  }
  if(path==='tours/mine'){
    const joined=(await db.prepare('SELECT tour FROM journeys WHERE player=?').bind(player).all()).results
    return result(joined.map(r=>({tourId:r.tour,name:route(r.tour).name})))
  }
  if(scope==='pois'&&poi(id)){
    if(!action&&view(actor,poi(id)))return result(view(actor,poi(id)))
    if(action==='content'){
      if(!visits.some(v=>quest(v.quest).poiId===id))fail(403,'LOCKED','Hãy check-in để mở bài đọc.')
      return result({story:poi(id).story})
    }
  }
  const finished=tours.filter(t=>completed(t,visits))
  if(path==='progress/unlocked-content'){
    const library=visits.filter(v=>poi(quest(v.quest).poiId).contentId).map(v=>({contentId:poi(quest(v.quest).poiId).contentId,source:'CHECKIN',tourId:v.tour,unlockedAt:v.checked_at}))
    for(const t of finished)library.push({contentId:'award-'+t.tourId,source:'TOUR_COMPLETED',tourId:t.tourId,unlockedAt:visits.find(v=>v.tour===t.tourId).checked_at})
    return result(library)
  }
  if(path==='rewards/me'){
    const earned=new Set((await db.prepare('SELECT code FROM awards WHERE player=?').bind(player).all()).results.map(r=>r.code))
    const fresh=badges.filter(b=>!earned.has(b.code)&&b.active&&(b.rule==='TOUR_COMPLETED'?finished.length:visits.length)>=b.threshold)
    if(fresh.length){
      await db.batch(fresh.map(b=>db.prepare('INSERT OR IGNORE INTO awards VALUES(?,?,?)').bind(player,b.code,new Date().toISOString())))
      for(const b of fresh)earned.add(b.code)
    }
    return result({badges:badges.filter(b=>earned.has(b.code)),totalPoints:visits.reduce((sum,v)=>sum+v.points,0)})
  }
  if(path==='progress/history'){
    const tour=route(url.searchParams.get('tourId'))
    if(!tour)notFound()
    return result(journal(tour,visits,await membership(tour.tourId),Math.max(0,parseInt(url.searchParams.get('page'),10)||0),c))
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
      if(e instanceof Response)return e
      console.error('Request failed',e?.name,req.headers.get('cf-ray'))
      return result({code:'UNAVAILABLE',message:'Dịch vụ tạm gián đoạn. Vui lòng thử lại.'},503)
    }
  }
}
