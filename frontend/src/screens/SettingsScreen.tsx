import { useEffect, useState } from 'react'
import { api, json } from '../api/client'
import type { Label } from '../api/types'
import Icon from '../components/Icon'
import LabelEditor from '../components/LabelEditor'
import PushToggle from '../components/PushToggle'

type Props = { labels: Label[]; onLabelsChanged: () => void; onLoggedOut: () => void }
type Editing = { kind: 'new' } | { kind: 'edit'; id: number } | null

export default function SettingsScreen({ labels, onLabelsChanged, onLoggedOut }: Props) {
  const [editing, setEditing] = useState<Editing>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [morning, setMorning] = useState('')
  const [morningStatus, setMorningStatus] = useState<'' | 'saving' | 'saved' | 'save-error' | 'load-error'>('')
  const [logoutError, setLogoutError] = useState('')

  useEffect(() => {
    // Người dùng đã chọn giờ trước khi phản hồi về thì giữ giờ đã chọn
    api<{ morningTime: string }>('/settings').then(
      (s) => setMorning((m) => m || s.morningTime),
      () => setMorningStatus((st) => st || 'load-error'),
    )
  }, [])

  async function run(action: () => Promise<unknown>) {
    setBusy(true)
    setError('')
    try {
      await action()
      setEditing(null)
      onLabelsChanged()
    } catch {
      setError('Không lưu được nhãn. Thử lại sau.')
    } finally {
      setBusy(false)
    }
  }

  function remove(label: Label) {
    if (!window.confirm(`Xóa nhãn “${label.name}”? Các việc đang gắn nhãn này sẽ không còn nhãn.`)) return
    void run(() => api(`/labels/${label.id}`, { method: 'DELETE' }))
  }

  async function changeMorning(value: string) {
    setMorning(value)
    if (!value) return
    setMorningStatus('saving')
    try {
      await api('/settings', json('PUT', { morningTime: value }))
      setMorningStatus('saved')
    } catch {
      setMorningStatus('save-error')
    }
  }

  async function logout() {
    if (!window.confirm('Đăng xuất khỏi app trên máy này?')) return
    setLogoutError('')
    try {
      await api('/auth/logout', { method: 'POST' })
      onLoggedOut()
    } catch {
      setLogoutError('Chưa đăng xuất được. Thử lại sau.')
    }
  }

  return (
    <main className="screen">
      <h1 className="screen-title">Cài đặt</h1>

      <section className="section" aria-labelledby="labels-title">
        <h2 id="labels-title" className="section-title">Nhãn</h2>
        <div className="card">
          {labels.map((l) =>
            editing?.kind === 'edit' && editing.id === l.id ? (
              <LabelEditor
                key={l.id}
                label={l}
                busy={busy}
                onSave={(v) => run(() => api(`/labels/${l.id}`, json('PATCH', v)))}
                onDelete={() => remove(l)}
                onCancel={() => setEditing(null)}
              />
            ) : (
              <div key={l.id} className="item settings-row">
                <span className="label-dot" style={{ background: l.color }} aria-hidden="true" />
                <span className="item-main">{l.name}</span>
                <button type="button" className="btn btn-ghost btn-sm" aria-label={`Sửa nhãn ${l.name}`} onClick={() => setEditing({ kind: 'edit', id: l.id })}>
                  Sửa
                </button>
              </div>
            ),
          )}
          {editing?.kind === 'new' ? (
            <LabelEditor
              busy={busy}
              onSave={(v) => run(() => api('/labels', json('POST', v)))}
              onCancel={() => setEditing(null)}
            />
          ) : (
            <button type="button" className="item settings-row settings-add" onClick={() => setEditing({ kind: 'new' })}>
              <Icon name="plus" />
              Thêm nhãn
            </button>
          )}
        </div>
        {error && <p className="error" role="alert">{error}</p>}
      </section>

      <section className="section" aria-labelledby="morning-title">
        <h2 id="morning-title" className="section-title">Tóm tắt buổi sáng</h2>
        <div className="card settings-pad">
          <label className="field">
            Giờ gửi tóm tắt buổi sáng
            <input className="input" type="time" value={morning} onChange={(e) => changeMorning(e.target.value)} />
          </label>
          <p className="hint" aria-live="polite">
            {morningStatus === 'saving' ? 'Đang lưu…'
              : morningStatus === 'saved' ? 'Đã lưu'
              : morningStatus === 'save-error' ? 'Không lưu được, thử lại sau.'
              : morningStatus === 'load-error' ? 'Không tải được giờ đã lưu.'
              : 'Mỗi sáng app gửi danh sách việc trong ngày vào giờ này.'}
          </p>
          <PushToggle />
        </div>
      </section>

      <section className="section" aria-labelledby="account-title">
        <h2 id="account-title" className="section-title">Tài khoản</h2>
        <button type="button" className="btn btn-danger settings-logout" onClick={logout}>Đăng xuất</button>
        {logoutError && <p className="error" role="alert">{logoutError}</p>}
      </section>
    </main>
  )
}
