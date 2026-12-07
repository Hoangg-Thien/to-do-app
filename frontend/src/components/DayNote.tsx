import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../api/client'

const SAVE_AFTER_MS = 800

/** Ghi chú chung của một ngày: tự lưu khi ngừng gõ 800ms, lưu ngay khi rời màn hình hoặc app xuống nền. */
export default function DayNote({ date, initial }: { date: string; initial: string }) {
  const [value, setValue] = useState(initial)
  const [failed, setFailed] = useState(false)
  const latest = useRef(initial)
  const saved = useRef(initial)
  const timer = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)

  const flush = useCallback(() => {
    clearTimeout(timer.current)
    const content = latest.current
    if (content === saved.current) return
    saved.current = content
    // keepalive: request vẫn đi tiếp khi trang đang đóng
    api(`/days/${date}/note`, { method: 'PUT', body: JSON.stringify({ content }), keepalive: true })
      .then(() => setFailed(false))
      .catch(() => {
        if (saved.current === content) saved.current = '\u0000' // đánh dấu chưa lưu để lần sau thử lại
        setFailed(true)
      })
  }, [date])

  useEffect(() => {
    const onVisibility = () => document.visibilityState === 'hidden' && flush()
    document.addEventListener('visibilitychange', onVisibility)
    window.addEventListener('pagehide', flush)
    return () => {
      document.removeEventListener('visibilitychange', onVisibility)
      window.removeEventListener('pagehide', flush)
      flush()
    }
  }, [flush])

  function change(v: string) {
    setValue(v)
    latest.current = v
    clearTimeout(timer.current)
    timer.current = setTimeout(flush, SAVE_AFTER_MS)
  }

  return (
    <section className="section" aria-label="Ghi chú">
      <h2 className="section-title">Ghi chú</h2>
      <textarea className="input" aria-label="Ghi chú trong ngày" placeholder="Ghi chú hôm nay…" value={value}
        onChange={(e) => change(e.target.value)} onBlur={flush} />
      {failed && <p role="alert" className="error">Chưa lưu được ghi chú. Sẽ thử lại khi bạn gõ tiếp.</p>}
    </section>
  )
}
