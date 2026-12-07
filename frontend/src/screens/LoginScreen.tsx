import { useState, type FormEvent } from 'react'
import { ApiError, api, json } from '../api/client'

export default function LoginScreen({ onLoggedIn }: { onLoggedIn: () => void }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api('/auth/login', json('POST', { username, password }))
      onLoggedIn()
    } catch (err) {
      const status = err instanceof ApiError ? err.status : 0
      setError(
        status === 401 ? 'Sai tên đăng nhập hoặc mật khẩu.'
          : status === 429 ? 'Nhập sai nhiều lần. Thử lại sau 15 phút.'
            : 'Không kết nối được máy chủ. Thử lại sau.',
      )
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="login">
      <h1 className="login-title">Hôm nay</h1>
      <p className="muted">Đăng nhập một lần, lần sau mở là vào thẳng.</p>
      <form onSubmit={submit} className="stack">
        <label className="field">
          <span>Tên đăng nhập</span>
          <input className="input" autoComplete="username" autoCapitalize="none" value={username}
            onChange={(e) => setUsername(e.target.value)} required />
        </label>
        <label className="field">
          <span>Mật khẩu</span>
          <input className="input" type="password" autoComplete="current-password" value={password}
            onChange={(e) => setPassword(e.target.value)} required />
        </label>
        {error && <p role="alert" className="error">{error}</p>}
        <button className="btn btn-primary" disabled={busy}>{busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
      </form>
    </main>
  )
}
