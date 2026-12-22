import {useEffect, useState} from 'react'
import {Award} from 'lucide-react'
import type {FormEvent} from 'react'
import {api,roleOf,errorText} from './catalog'

type BadgeRule = 'QUEST_COUNT' | 'TOUR_COMPLETED'
type EarnedBadge = {code: string; name: string; description: string}
type Summary = {totalPoints: number; badges: EarnedBadge[]}
type Ranking = {rank: number; userId: string; points: number}
type Badge = EarnedBadge & {rule: BadgeRule; threshold: number; active: boolean}

const emptyBadge: Badge = {
  code: '', name: '', description: '', rule: 'QUEST_COUNT', threshold: 1, active: true
}

async function rewardRequest<T>(token:string,path:string,options?:RequestInit):Promise<T>{
  return api<T>(token,'rewards'+path,options)
}

const rewardRefreshMs = import.meta.env.MODE==='edge'?60000:5000

function useRewardData<T>(token: string, path: string, autoRefresh = false, scope='rewards') {
  const [data, setData] = useState<T>()
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const request = new AbortController()
    setData(undefined)
    setError('')
    let loading = false
    let refreshQueued = false

    async function load() {
      if (loading) {refreshQueued=true;return}
      loading = true
      try {
        const result = await api<T>(token, scope+path, {signal: request.signal})
        if (!request.signal.aborted) {
          setData(result)
          setError('')
        }
      } catch (error) {
        if (!request.signal.aborted) {
          setError(errorText(error))
        }
      } finally {
        loading = false
        if(refreshQueued&&!request.signal.aborted){
          refreshQueued=false
          void load()
        }
      }
    }

    void load()
    if(autoRefresh)window.addEventListener('hq-checkin',load)
    // Points may arrive after the check-in response.
    const timer = autoRefresh ? window.setInterval(() => {
      if (!document.hidden) void load()
    }, rewardRefreshMs) : undefined

    return () => {
      window.removeEventListener('hq-checkin',load)
      if (timer !== undefined) window.clearInterval(timer)
      request.abort()
    }
  }, [token, path, autoRefresh, scope, attempt])
  const failure = error && <div role="alert">
    <p>{error}</p>
    <button type="button" className="secondary-action" onClick={()=>setAttempt(n=>n+1)}>Thử lại</button>
  </div>
  return {data, failure, setData}
}

export function CompletionBadges({token}:{token:string}){
  const {data,failure}=useRewardData<Summary>(token,'/me',true)
  return <div className="finish-badges" aria-live="polite">
    {failure?<p>Chưa tải được huy hiệu. Xem lại trong Thành tích.</p>:
      !data?<p>Đang tải huy hiệu…</p>:
      !data.badges.length?<p>Chưa có huy hiệu trong sổ</p>:<>
        <p>Huy hiệu trong sổ của bạn</p>
        <ul>{data.badges.map(b=><li key={b.code}><Award aria-hidden/>{b.name}</li>)}</ul>
      </>}
  </div>
}

function Achievements({token}: {token: string}) {
  const {data, failure} = useRewardData<Summary>(token, '/me', true)
  if (failure) return failure
  if (!data) return <p role="status">Đang tải thành tích…</p>
  return <div className="achievements">
    <p className="reward-points">
      <strong key={data.totalPoints}>{data.totalPoints.toLocaleString('vi-VN')}</strong> điểm thưởng
    </p>
    <div>
      <h3>Huy hiệu đã nhận</h3>
      {data.badges.length === 0 ? <p>Bạn chưa có huy hiệu</p> :
        <ul className="badges">{data.badges.map(badge =>
          <li key={badge.code}><Award/><strong>{badge.name}</strong>{badge.description}</li>
        )}</ul>}
    </div>
  </div>
}

function Leaderboard({token, tourId}: {token: string; tourId: string}) {
  const {data, failure} = useRewardData<Ranking[]>(token, '/tours/' + encodeURIComponent(tourId) + '/leaderboard', true)
  if (failure) return failure
  if (!data) return <p role="status">Đang tải bảng xếp hạng…</p>
  if (data.length === 0) return <p>Chưa có người chơi nào nhận điểm trên hành trình này</p>
  return <table className="ranking">
    <thead><tr><th>Hạng</th><th>Người chơi</th><th>Điểm</th></tr></thead>
    <tbody>{data.map(row => <tr key={row.userId}>
      <td>{row.rank}</td><td className="reward-user">{row.userId}</td><td>{row.points.toLocaleString('vi-VN')}</td>
    </tr>)}</tbody>
  </table>
}

function BadgeAdmin({token}: {token: string}) {
  const {data, failure, setData} = useRewardData<Badge[]>(token, '/admin/badges')
  const [draft, setDraft] = useState<Badge>(emptyBadge)
  const [editing, setEditing] = useState(false)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState('')

  function reset() {
    setDraft(emptyBadge)
    setEditing(false)
    setMessage('')
  }

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setMessage('')
    try {
      const path = editing ? '/admin/badges/' + encodeURIComponent(draft.code) : '/admin/badges'
      const badge = await rewardRequest<Badge>(token, path, {
        method: editing ? 'PUT' : 'POST',
        body: JSON.stringify(draft)
      })
      setData(items => [...(items ?? []).filter(item => item.code !== badge.code), badge]
        .sort((a, b) => a.code.localeCompare(b.code)))
      reset()
      setMessage('Đã lưu huy hiệu.')
    } catch (error) {
      setMessage(errorText(error))
    } finally {
      setSaving(false)
    }
  }

  if (failure) return failure
  if (!data) return <p role="status">Đang tải danh mục huy hiệu…</p>
  return <div className="edit-layout badge-editor">
    <div className="badge-list"><table>
      <thead><tr><th>Huy hiệu</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
      <tbody>{data.map(badge => <tr key={badge.code} data-editing={editing&&badge.code===draft.code}>
        <td>{badge.name}</td><td>{badge.active ? 'Đang bật' : 'Đã tắt'}</td>
        <td><button aria-pressed={editing&&badge.code===draft.code} type="button" className="quiet" disabled={saving} onClick={() => {
          setDraft(badge)
          setEditing(true)
          setMessage('')
        }}>Sửa</button></td>
      </tr>)}</tbody>
    </table></div>
    <form onSubmit={save}>
      <h3>{editing ? 'Sửa huy hiệu' : 'Tạo huy hiệu'}</h3>
      <fieldset disabled={saving}>
        <label>Mã huy hiệu<input required pattern="[A-Z][A-Z0-9_]{0,39}" maxLength={40} value={draft.code}
          readOnly={editing} onChange={e => setDraft({...draft, code: e.target.value.toUpperCase()})}/></label>
        <label>Tên<input required maxLength={100} value={draft.name}
          onChange={e => setDraft({...draft, name: e.target.value})}/></label>
        <label>Mô tả<input required maxLength={500} value={draft.description}
          onChange={e => setDraft({...draft, description: e.target.value})}/></label>
        <label>Điều kiện<select value={draft.rule} onChange={e => setDraft({
          ...draft, rule: e.target.value as BadgeRule, threshold: 1
        })}>
          <option value="QUEST_COUNT">Số nhiệm vụ hoàn thành</option>
          <option value="TOUR_COMPLETED">Hoàn thành một tour</option>
        </select></label>
        {draft.rule === 'QUEST_COUNT' && <label>Số nhiệm vụ<input required type="number" min={1} max={2147483647}
          value={draft.threshold || ''} onChange={e => setDraft({...draft, threshold: Number(e.target.value)})}/></label>}
        <label className="reward-check"><input type="checkbox" checked={draft.active}
          onChange={e => setDraft({...draft, active: e.target.checked})}/> Bật huy hiệu</label>
        <button>{saving ? 'Đang lưu…' : 'Lưu huy hiệu'}</button>
        {editing && <button type="button" className="quiet" onClick={reset}>Hủy</button>}
      </fieldset>
      <p role="status">{message}</p>
    </form>
  </div>
}

type HistoryPage = {items:{title:string;detail:string;createdAt:string}[]; totalPages:number}

function Journal({token,tourId}:{token:string;tourId:string}) {
  const [page,setPage]=useState(0)
  const path='/history?tourId='+encodeURIComponent(tourId)+'&size=6&page='+page
  const {data,failure}=useRewardData<HistoryPage>(token,path,page===0,'progress')
  if(failure)return failure
  if(!data)return <p role="status">Đang tải lịch sử…</p>
  if(!data.items.length)return <p>Chưa có hoạt động trên hành trình này</p>
  return <>
    <ul className="journal">{data.items.map((item,i)=><li key={i}>
      <small>{new Date(item.createdAt).toLocaleString('vi-VN')}</small>
      <strong>{item.title}</strong><div>{item.detail}</div>
    </li>)}</ul>
    {data.totalPages>1&&<div className="pagination">
      <button disabled={!page} onClick={()=>setPage(page-1)}>Trang trước</button>
      <span> {page+1} / {data.totalPages} </span>
      <button disabled={page+1>=data.totalPages} onClick={()=>setPage(page+1)}>Trang sau</button>
    </div>}
  </>
}

export function RewardPanel({token, tourId, fixture, achievementButton}: {achievementButton:React.Ref<HTMLButtonElement>; token: string; tourId: string; fixture?:boolean}) {
  const [section, setSection] = useState<'achievements' | 'leaderboard' | 'journal' | 'admin'>('achievements')
  const admin = roleOf(token)==='ADMIN'
  return <section className="reward-panel" aria-labelledby="reward-heading">
    <h2 id="reward-heading">Phần thưởng</h2>
    <nav aria-label="Phần thưởng">
      <button ref={achievementButton} type="button" aria-pressed={section === 'achievements'} onClick={() => setSection('achievements')}>Thành tích</button>
      <button type="button" aria-pressed={section === 'leaderboard'} onClick={() => setSection('leaderboard')}>Bảng xếp hạng</button>
      {!fixture&&<button type="button" aria-pressed={section==='journal'} onClick={()=>setSection('journal')}>Lịch sử tour</button>}
      {admin && <button type="button" aria-pressed={section === 'admin'} onClick={() => setSection('admin')}>Quản lý huy hiệu</button>}
    </nav>
    {section === 'achievements' && <Achievements token={token}/>}
    {section === 'leaderboard' && <Leaderboard token={token} tourId={tourId}/>}
    {section==='journal'&&<Journal key={tourId} token={token} tourId={tourId}/>}
    {admin && section === 'admin' && <BadgeAdmin token={token}/>}
  </section>
}
