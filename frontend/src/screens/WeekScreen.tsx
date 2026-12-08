import { useEffect, useState } from 'react'
import { api } from '../api/client'
import type { Week } from '../api/types'
import Icon from '../components/Icon'
import { addDays, formatDayTitle, mondayOf } from '../lib/dates'
import { bookedMinutes, formatBooked } from '../lib/week'

const FULL_DAY_MINUTES = 12 * 60 // thanh "độ kín" đầy khi có 12 tiếng lịch

const shortDate = (d: string) => `${Number(d.slice(8))}/${Number(d.slice(5, 7))}`

type Props = { today: string; onOpenDay: (date: string) => void; /** đổi giá trị = tải lại */ refresh?: number }

export default function WeekScreen({ today, onOpenDay, refresh }: Props) {
  const [monday, setMonday] = useState(() => mondayOf(today))
  const [week, setWeek] = useState<Week | null>(null)
  const [loadError, setLoadError] = useState(false)

  useEffect(() => {
    let cancelled = false
    api<Week>(`/week?start=${monday}`)
      .then((w) => { if (!cancelled) { setWeek(w); setLoadError(false) } })
      .catch(() => { if (!cancelled) setLoadError(true) })
    return () => { cancelled = true }
  }, [monday, refresh])

  const isThisWeek = monday === mondayOf(today)
  const days = week?.days[0]?.date === monday ? week.days : null

  return (
    <main className="screen">
      <header className="screen-header" style={{ justifyContent: 'space-between' }}>
        <div>
          <p className="muted" style={{ margin: 0 }}>{isThisWeek ? 'Tuần này' : 'Tuần'}</p>
          <h1 className="screen-title">{shortDate(monday)} – {shortDate(addDays(monday, 6))}</h1>
        </div>
        <div className="row-gap" style={{ flexWrap: 'nowrap' }}>
          <button type="button" className="icon-btn" aria-label="Tuần trước" onClick={() => setMonday(addDays(monday, -7))}>
            <Icon name="back" />
          </button>
          <button type="button" className="icon-btn" aria-label="Tuần sau" onClick={() => setMonday(addDays(monday, 7))}>
            <Icon name="next" />
          </button>
        </div>
      </header>
      {!isThisWeek && (
        <button type="button" className="btn btn-sm" style={{ marginBottom: 12 }} onClick={() => setMonday(mondayOf(today))}>
          Về tuần này
        </button>
      )}
      {loadError && <p role="alert" className="error">Không tải được lịch tuần. Thử lại sau.</p>}

      {days?.map((day) => {
        const booked = bookedMinutes(day.items)
        const timed = day.items.filter((i) => i.startTime)
        const untimed = day.items.length - timed.length
        return (
          <button key={day.date} type="button" className={`week-day${day.date === today ? ' is-today' : ''}`}
            aria-current={day.date === today ? 'date' : undefined} onClick={() => onOpenDay(day.date)}>
            <div className="week-day-head">
              <strong>{formatDayTitle(day.date)}</strong>
              <span className="muted" style={{ fontWeight: 500, fontSize: '0.875rem' }}>{formatBooked(booked)}</span>
            </div>
            <div className="week-load" aria-hidden="true">
              <span style={{ width: `${Math.min(100, (booked / FULL_DAY_MINUTES) * 100)}%` }} />
            </div>
            {timed.map((i) => (
              <div key={`${i.taskId}-${i.seriesId}-${i.occurrenceDate}`} className="week-item">
                <time>{i.startTime}</time><span>{i.title}</span>
              </div>
            ))}
            {untimed > 0 && <div className="week-item muted">{untimed} việc không giờ</div>}
          </button>
        )
      })}
    </main>
  )
}
