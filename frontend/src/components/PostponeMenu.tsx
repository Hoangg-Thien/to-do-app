import { useState } from 'react'
import type { Item } from '../api/types'
import { addDays } from '../lib/dates'

type Props = { item: Item; today: string; onPick: (date: string | null) => void }

/** Dời việc chưa xong sang hôm nay, ngày mai hoặc một ngày khác. */
export default function PostponeMenu({ item, today, onPick }: Props) {
  const [custom, setCustom] = useState(false)
  const [date, setDate] = useState(addDays(today, 2))
  const title = `Dời “${item.title}” sang`

  return (
    <div className="backdrop center" onClick={(e) => e.target === e.currentTarget && onPick(null)}
      onKeyDown={(e) => e.key === 'Escape' && onPick(null)}>
      <div className="dialog" role="dialog" aria-modal="true" aria-label={title}>
        <h2>{title}</h2>
        <div className="stack">
          {!custom ? (
            <>
              <button type="button" className="btn btn-primary" autoFocus onClick={() => onPick(today)}>Hôm nay</button>
              <button type="button" className="btn" onClick={() => onPick(addDays(today, 1))}>Ngày mai</button>
              <button type="button" className="btn" onClick={() => setCustom(true)}>Chọn ngày…</button>
            </>
          ) : (
            <>
              <label className="field">
                <span>Ngày mới</span>
                <input className="input" type="date" value={date} min={today} onChange={(e) => setDate(e.target.value)} />
              </label>
              <button type="button" className="btn btn-primary" disabled={!date} onClick={() => onPick(date)}>Dời sang ngày này</button>
            </>
          )}
          <button type="button" className="btn btn-ghost" onClick={() => onPick(null)}>Hủy</button>
        </div>
      </div>
    </div>
  )
}
