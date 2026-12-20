import {useEffect,useState} from 'react'
import {request,type Poi,type Tour} from './catalog'

export type Place=Pick<Poi,'poiId'|'name'|'description'|'latitude'|'longitude'|'imageUrl'>
export type Preview=Tour & {stops:Place[]}
type Catalog={places:Place[];tours:Preview[];toursAvailable:boolean}
type Payload={places:Place[];tours:(Tour & {stops:string[]})[];toursAvailable:boolean}

function normalize(data:Payload):Catalog {
  const byId=new Map(data.places.map(p=>[p.poiId,p]))
  const tours=data.tours.map(t=>({...t,stops:t.stops.map(id=>{
    const place=byId.get(id)
    if(!place)throw new Error('Unknown public stop')
    return place
  })})).filter(t=>t.stops.length)
  // Read in itinerary order, but also show new places before a tour is assigned.
  const places=Array.from(new Set([...tours.flatMap(t=>t.stops),...data.places]))
  return {...data,places,tours}
}

export function useDiscovery(){
  const [catalog,setCatalog]=useState<Catalog>()
  const [failed,setFailed]=useState(false)
  const [key,setKey]=useState(0)
  useEffect(()=>{
    const abort=new AbortController()
    let loading=false
    async function load(){
      if(loading||abort.signal.aborted)return
      loading=true
      try{
        const payload=await request<Payload>('','explore',{signal:abort.signal,credentials:'omit'})
        if(abort.signal.aborted)return
        const next=normalize(payload)
        setCatalog(old=>JSON.stringify(old)===JSON.stringify(next)?old:next)
        setFailed(false)
      }catch{
        if(!abort.signal.aborted)setFailed(true)
      }finally{loading=false}
    }
    function refresh(){if(!document.hidden)void load()}
    void load()
    const timer=window.setInterval(refresh,import.meta.env.MODE==='edge'?120000:30000)
    window.addEventListener('focus',refresh)
    document.addEventListener('visibilitychange',refresh)
    return ()=>{
      abort.abort()
      clearInterval(timer)
      window.removeEventListener('focus',refresh)
      document.removeEventListener('visibilitychange',refresh)
    }
  },[key])
  return {catalog,failed,retry:()=>setKey(k=>k+1)}
}
