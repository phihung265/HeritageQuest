import {useEffect, useState} from 'react'
import type {FormEvent} from 'react'

type BadgeRule = 'QUEST_COUNT' | 'TOUR_COMPLETED'
type EarnedBadge = {code: string; name: string; description: string}
type Summary = {totalPoints: number; badges: EarnedBadge[]}
type Ranking = {rank: number; userId: string; points: number}
type Badge = EarnedBadge & {rule: BadgeRule; threshold: number; active: boolean}

const emptyBadge: Badge = {
  code: '', name: '', description: '', rule: 'QUEST_COUNT', threshold: 1, active: true
}

function isAdmin(token: string) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(payload)).role === 'ADMIN'
  } catch {
    return false
  }
}

export async function rewardRequest<T>(token: string, path: string, options?: RequestInit): Promise<T> {
  const headers = new Headers(options?.headers)
  headers.set('Authorization', 'Bearer ' + token)
  if (options?.body) headers.set('Content-Type', 'application/json')
  const response = await fetch('/api/v1/rewards' + path, {...options, headers})
  const result = await response.json().catch(() => null)
  if (!response.ok || result?.success !== true) {
    throw new Error(result?.error?.message || 'Không kết nối được API phần thưởng.')
  }
  return result.data as T
}

const rewardRefreshMs = 5000

function useRewardData<T>(token: string, path: string, autoRefresh = false) {
  const [data, setData] = useState<T>()
  const [error, setError] = useState('')
  useEffect(() => {
    const request = new AbortController()
    setData(undefined)
    setError('')
    let loading = false

    async function load() {
      if (loading) return
      loading = true
      try {
        const result = await rewardRequest<T>(token, path, {signal: request.signal, cache: 'no-store'})
        if (!request.signal.aborted) {
          setData(result)
          setError('')
        }
      } catch (error) {
        if (!request.signal.aborted) {
          setError(error instanceof Error ? error.message : 'Không tải được dữ liệu phần thưởng.')
        }
      } finally {
        loading = false
      }
    }

    void load()
    // Tải lại khi trang đang mở để thấy điểm mới.
    const timer = autoRefresh ? window.setInterval(() => {
      if (!document.hidden) void load()
    }, rewardRefreshMs) : undefined

    return () => {
      if (timer !== undefined) window.clearInterval(timer)
      request.abort()
    }
  }, [token, path, autoRefresh])
  return {data, error, setData}
}

function Achievements({token}: {token: string}) {
  const {data, error} = useRewardData<Summary>(token, '/me', true)
  if (error) return <p role="alert">{error}</p>
  if (!data) return <p role="status">Đang tải thành tích…</p>
  return <>
    <h2>Thành tích của tôi</h2>
    <p className="points-summary"><strong>{data.totalPoints.toLocaleString('vi-VN')}</strong> điểm thưởng</p>
    <h3>Huy hiệu đã nhận</h3>
    {data.badges.length === 0 ? <p>Bạn chưa có huy hiệu.</p> :
      <ul className="badge-list">{data.badges.map(badge =>
        <li key={badge.code}><strong>{badge.name}</strong><span>{badge.description}</span></li>
      )}</ul>}
  </>
}

function Leaderboard({token}: {token: string}) {
  const [entry, setEntry] = useState('tour-101')
  const [tourId, setTourId] = useState('tour-101')

  function chooseTour(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const id = entry.trim()
    if (id) setTourId(id)
  }

  return <>
    <h2>Bảng xếp hạng theo tour</h2>
    <form className="tour-form" onSubmit={chooseTour}>
      <label>Mã tour<input required maxLength={128} value={entry}
        onChange={event => setEntry(event.target.value)}/></label>
      <button type="submit">Xem bảng xếp hạng</button>
    </form>
    <LeaderboardResults key={tourId} token={token} tourId={tourId}/>
  </>
}

function LeaderboardResults({token, tourId}: {token: string; tourId: string}) {
  const {data, error} = useRewardData<Ranking[]>(token, '/tours/' + encodeURIComponent(tourId) + '/leaderboard', true)
  if (error) return <p role="alert">{error}</p>
  if (!data) return <p role="status">Đang tải bảng xếp hạng…</p>
  if (data.length === 0) return <p>Tour này chưa có người chơi nhận điểm.</p>
  return <table>
    <thead><tr><th>Hạng</th><th>Người chơi</th><th>Điểm</th></tr></thead>
    <tbody>{data.map(row => <tr key={row.userId}>
      <td>{row.rank}</td><td className="reward-user">{row.userId}</td><td>{row.points}</td>
    </tr>)}</tbody>
  </table>
}

function BadgeAdmin({token}: {token: string}) {
  const {data, error, setData} = useRewardData<Badge[]>(token, '/admin/badges')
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
      setMessage(error instanceof Error ? error.message : 'Không lưu được huy hiệu.')
    } finally {
      setSaving(false)
    }
  }

  if (error) return <p role="alert">{error}</p>
  if (!data) return <p role="status">Đang tải danh mục huy hiệu…</p>
  return <>
    <h2>Danh mục huy hiệu</h2>
    <table>
      <thead><tr><th>Huy hiệu</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
      <tbody>{data.map(badge => <tr key={badge.code}>
        <td>{badge.name}</td><td>{badge.active ? 'Đang bật' : 'Đã tắt'}</td>
        <td><button type="button" className="quiet" disabled={saving} onClick={() => {
          setDraft(badge)
          setEditing(true)
          setMessage('')
        }}>Sửa</button></td>
      </tr>)}</tbody>
    </table>
    <form className="badge-form" onSubmit={save}>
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
    </form>
    <p role="status">{message}</p>
  </>
}

export function RewardPanel({token}: {token: string}) {
  const admin = isAdmin(token)
  const [section, setSection] = useState<'achievements' | 'leaderboard' | 'admin'>(admin ? 'admin' : 'achievements')
  return <section className="reward-panel" aria-label="Phần thưởng">
    <nav aria-label="Phần thưởng">
      <button type="button" aria-pressed={section === 'achievements'} onClick={() => setSection('achievements')}>Thành tích</button>
      <button type="button" aria-pressed={section === 'leaderboard'} onClick={() => setSection('leaderboard')}>Bảng xếp hạng</button>
      {admin && <button type="button" aria-pressed={section === 'admin'} onClick={() => setSection('admin')}>Quản lý huy hiệu</button>}
    </nav>
    {section === 'achievements' && <Achievements token={token}/>}
    {section === 'leaderboard' && <Leaderboard token={token}/>}
    {admin && section === 'admin' && <BadgeAdmin token={token}/>}
  </section>
}
