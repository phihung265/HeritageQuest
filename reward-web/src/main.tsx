import {useState} from 'react'
import type {FormEvent} from 'react'
import {createRoot} from 'react-dom/client'
import {RewardPanel, rewardRequest} from './RewardPanel'
import './style.css'

function App() {
  const [token, setToken] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function connect(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const candidate = String(new FormData(event.currentTarget).get('token') ?? '').trim()
    if (!candidate) {
      setError('Bạn cần nhập JWT demo.')
      return
    }

    setBusy(true)
    setError('')
    try {
      await rewardRequest(candidate, '/me')
      setToken(candidate)
    } catch (error) {
      setError(error instanceof Error ? error.message : 'Không kết nối được Reward Service.')
    } finally {
      setBusy(false)
    }
  }

  return <>
    <header className="topbar">
      <div className="topbar-inner">
        <span className="brand">HeritageQuest</span>
        {token && <button type="button" className="quiet" onClick={() => setToken('')}>Đổi tài khoản</button>}
      </div>
    </header>
    <main>
      <h1>Phần thưởng</h1>
      {token ? <RewardPanel token={token}/> : (
        <form className="connect-card" onSubmit={connect}>
          <h2>Kết nối tài khoản</h2>
          <label htmlFor="token">JWT demo</label>
          <input id="token" name="token" type="password" required autoComplete="off" spellCheck={false}/>
          <button disabled={busy}>{busy ? 'Đang kết nối…' : 'Kết nối'}</button>
          {error && <p role="alert">{error}</p>}
        </form>
      )}
    </main>
  </>
}

createRoot(document.getElementById('root')!).render(<App/>)
