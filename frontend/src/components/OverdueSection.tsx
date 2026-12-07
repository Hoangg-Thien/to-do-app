import { useState } from 'react'
import { api, json } from '../api/client'
import type { Item, Label } from '../api/types'
import { formatDayTitle } from '../lib/dates'
import PostponeMenu from './PostponeMenu'

type Props = {
  items: Item[]
  today: string
  labels: Label[]
  onChanged: () => void
  onOpen: (item: Item) => void
}

/** Việc một lần và deadline chưa xong của các ngày trước; nằm ở đầu màn Hôm nay cho tới khi xong hoặc xóa. */
export default function OverdueSection({ items, today, labels, onChanged, onOpen }: Props) {
  const [postponing, setPostponing] = useState<Item | null>(null)
  const [error, setError] = useState('')

  async function patch(item: Item, body: object) {
    setError('')
    try {
      await api(`/tasks/${item.taskId}`, json('PATCH', body))
      onChanged()
    } catch {
      setError('Chưa cập nhật được. Thử lại sau.')
    }
  }

  return (
    <section className="section" aria-label="Việc chưa xong">
      <h2 className="section-title">Việc chưa xong</h2>
      <ul className="card" style={{ listStyle: 'none', margin: 0, padding: 0 }}>
        {items.map((item) => {
          const label = labels.find((l) => l.id === item.labelId)
          return (
            <li key={item.taskId} className="item">
              <button type="button" className="item-body" style={{ paddingLeft: 14 }} onClick={() => onOpen(item)}>
                <span className="item-main">
                  <span className="item-title">{item.title}</span>
                  <span className="item-meta">
                    {label && <><span className="label-dot" style={{ background: label.color }} />{label.name}</>}
                    <span>{formatDayTitle(item.date)}</span>
                    {item.isDeadline && <span>· Deadline</span>}
                  </span>
                </span>
              </button>
              <div className="item-actions">
                <button type="button" className="btn btn-sm" onClick={() => patch(item, { done: true })}>Xong</button>
                <button type="button" className="btn btn-sm" onClick={() => setPostponing(item)}>Dời</button>
              </div>
            </li>
          )
        })}
      </ul>
      {error && <p role="alert" className="error">{error}</p>}
      {postponing && (
        <PostponeMenu item={postponing} today={today} onPick={(date) => {
          const item = postponing
          setPostponing(null)
          if (date) patch(item, { date })
        }} />
      )}
    </section>
  )
}
