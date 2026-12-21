import {fail,notFound,result} from './http.js'

export function integerParam(params,key,fallback,min,max){
  const raw=params.get(key)
  if(raw===null)return fallback
  const n=Number(raw)
  if(!/^\d+$/.test(raw)||!Number.isSafeInteger(n)||n<min||n>max)
    fail(400,'BAD_REQUEST','Tham số phân trang không hợp lệ.')
  return n
}

export function summary(tour,visits){
  const entries=visits.filter(v=>v.tour===tour.tourId)
  const totalQuests=tour.quests.length,completedQuests=entries.length
  const complete=completedQuests===totalQuests
  return {
    tourId:tour.tourId,totalQuests,completedQuests,
    progressPercent:Math.round(completedQuests*1000/totalQuests)/10,
    status:complete?'COMPLETED':completedQuests?'IN_PROGRESS':'NOT_STARTED',
    startedAt:entries.at(-1)?.checked_at??null,
    completedAt:complete?entries[0].checked_at:null
  }
}

export function progress(path,params,visits,joined,{tours,poi,quest,route}){
  const records=tours.map(t=>summary(t,visits)).filter(s=>s.completedQuests)
  if(path==='progress/tours')return result(records)
  if(path.startsWith('progress/tours/')){
    const id=path.slice('progress/tours/'.length)
    const record=records.find(s=>s.tourId===id)
    if(!record)notFound()
    const quests=visits.filter(v=>v.tour===id).reverse().map(v=>({
      questId:v.quest,poiId:quest(v.quest).poiId,status:'COMPLETED',
      earnedPoints:v.points,completedAt:v.checked_at
    }))
    return result({...record,quests})
  }
  const filter=params.get('tourId')
  const included=id=>filter===null||filter===id
  if(path==='progress/unlocked-content'){
    const library=[]
    // SQL stores one unlock per player and content. Attribute it before filtering by tour.
    const opened=new Set()
    for(const v of [...visits].reverse()){
      const {contentId}=poi(quest(v.quest).poiId)
      if(!contentId||opened.has(contentId))continue
      opened.add(contentId)
      if(included(v.tour))library.push({contentId,source:'QUEST_COMPLETED',questId:v.quest,tourId:v.tour,unlockedAt:v.checked_at})
    }
    for(const r of records)if(included(r.tourId)&&r.completedAt)
      library.push({contentId:'award-'+r.tourId,source:'TOUR_COMPLETED',questId:null,tourId:r.tourId,unlockedAt:r.completedAt})
    library.sort((a,b)=>filter?a.unlockedAt.localeCompare(b.unlockedAt):b.unlockedAt.localeCompare(a.unlockedAt))
    return result(library)
  }
  if(path!=='progress/history')notFound()
  const page=integerParam(params,'page',0,0,2147483647)
  const size=integerParam(params,'size',20,1,100)
  const items=[]
  for(const r of records)if(included(r.tourId)&&r.completedAt)
    items.push({tourId:r.tourId,questId:null,eventType:'TOUR_COMPLETED',title:'Hoàn thành hành trình',
      detail:route(r.tourId).name,createdAt:r.completedAt})
  for(const v of visits)if(included(v.tour)){
    const p=poi(quest(v.quest).poiId)
    items.push({tourId:v.tour,questId:v.quest,eventType:'CHECKIN',title:'Check-in tại '+p.name,
      detail:'Nhận '+v.points+' điểm'+(p.contentId?' và mở bài đọc.':'.'),createdAt:v.checked_at})
  }
  for(const j of joined)if(included(j.tour)&&route(j.tour))
    items.push({tourId:j.tour,questId:null,eventType:'JOIN',title:'Tham gia hành trình',detail:route(j.tour).name,createdAt:j.joined_at})
  items.sort((a,b)=>b.createdAt.localeCompare(a.createdAt))
  return result({items:items.slice(page*size,(page+1)*size),page,size,totalElements:items.length,totalPages:Math.ceil(items.length/size)})
}
