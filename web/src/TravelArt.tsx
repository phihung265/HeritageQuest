import {useState} from 'react'
import {MapPin} from 'lucide-react'
import type {Place} from './discovery'

// Only the coordinates of the artwork on the two-row watercolor sheet are static.
const plates=new Map(['poi-002','poi-003','poi-004','poi-011','poi-012','poi-013','poi-021','poi-022']
  .map((id,i)=>[id,(i%4)*100/3+'% '+Math.floor(i/4)*100+'%']))

export function TravelArt({place,hero=false,className=''}:{place:Place;hero?:boolean;className?:string}){
  const [failed,setFailed]=useState<string>()
  const src=place.imageUrl
  const position=plates.get(place.poiId)
  const [missingCover,hideCover]=useState(false)
  if(hero&&place.poiId==='poi-001'&&!missingCover)
    return <img className="panorama" fetchPriority="high" onError={()=>hideCover(true)} src="/images/van-mieu.png" alt={'Tranh minh họa '+place.name} width="1881" height="836"/>
  if(src&&src!==failed&&/^(https:\/\/|\/images\/)/.test(src))
    return <img src={src} className={'place-photo '+className} alt={place.name} referrerPolicy="no-referrer"
      loading={hero?'eager':'lazy'} onError={()=>setFailed(src)}/>
  return <span className={'place-art '+className} role="img"
    aria-label={position?'Tranh minh họa '+place.name:'Chưa có ảnh '+place.name}>
    {position?<span className="plate" style={{backgroundPosition:position}}/>:<MapPin/>}
  </span>
}
