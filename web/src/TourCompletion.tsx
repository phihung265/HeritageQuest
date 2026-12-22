import {useLayoutEffect,useRef} from 'react'
import {ArrowRight,X} from 'lucide-react'
import type {Route} from './catalog'
import {CompletionBadges} from './RewardPanel'
import './TourCompletion.css'

type Props={
  token:string
  name:string
  route:Route
  close:()=>void
  achievements:()=>void
  explore:()=>void
}

export function TourCompletion({token,name,route,close,achievements,explore}:Props){
  const dialog=useRef<HTMLDialogElement>(null)
  useLayoutEffect(()=>{
    const el=dialog.current!
    el.showModal()
    return ()=>el.close()
  },[])
  // The route defines the score for this tour. rewards/me is cumulative across tours.
  const points=route.quests.reduce((sum,q)=>sum+q.expectedPoints,0)
  return <dialog ref={dialog} className="tour-finish" aria-labelledby="finish-title" aria-describedby="finish-tour"
    onCancel={e=>{e.preventDefault();close()}} onClick={e=>{if(e.target===e.currentTarget)close()}}>
    <div className="finish-page">
      <button type="button" className="icon-btn finish-close" aria-label="Đóng" onClick={close}><X/></button>
      <div className="finish-seal" aria-hidden="true">
        <img src="/pavilion.svg" alt="" width="48" height="45"/>
        <span>HÀ NỘI</span>
      </div>
      <h2 id="finish-title">Hoàn thành hành trình!</h2>
      <p id="finish-tour">{name}</p>
      <dl className="finish-tally">
        <div><dt>Chặng đã đi</dt><dd>{route.completed.length}/{route.quests.length}</dd></div>
        <div><dt>Điểm hành trình</dt><dd>{points.toLocaleString('vi-VN')}</dd></div>
      </dl>
      <CompletionBadges token={token}/>
      <div className="finish-actions">
        <button type="button" onClick={achievements}>Xem thành tích</button>
        <button type="button" className="secondary-action" onClick={explore}>Khám phá tour khác <ArrowRight aria-hidden/></button>
      </div>
    </div>
  </dialog>
}
