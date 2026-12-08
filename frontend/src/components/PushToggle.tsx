import { useState } from 'react'
import { enablePush, type PushResult } from '../push/enablePush'

const MESSAGES: Record<PushResult | 'error', string> = {
  enabled: 'Đã bật thông báo trên máy này. Bạn sẽ nhận được thông báo “Đã bật thông báo” ngay sau đây.',
  'need-install': 'Trên iPhone, cần thêm app vào màn hình chính trước: trong Safari bấm Chia sẻ → Thêm vào MH chính, rồi mở app từ biểu tượng và bật lại.',
  denied: 'Thông báo đang bị chặn. Mở Cài đặt iPhone → Thông báo → Hôm nay để cho phép, rồi bật lại.',
  unsupported: 'Trình duyệt này không hỗ trợ thông báo.',
  error: 'Chưa bật được thông báo. Thử lại sau.',
}

/** Nút bật thông báo. iOS chỉ cho xin quyền khi người dùng bấm, nên không tự bật. */
export default function PushToggle() {
  const [result, setResult] = useState<PushResult | 'error' | ''>('')
  const [busy, setBusy] = useState(false)

  async function enable() {
    setBusy(true)
    try {
      setResult(await enablePush())
    } catch {
      setResult('error')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="stack">
      <button type="button" className="btn" disabled={busy} onClick={enable}>{busy ? 'Đang bật…' : 'Bật thông báo'}</button>
      <p className={result && result !== 'enabled' ? 'error' : 'hint'} aria-live="polite">
        {result ? MESSAGES[result] : 'Nhận nhắc trước giờ làm việc và bản tóm tắt mỗi sáng.'}
      </p>
    </div>
  )
}
