import { useCallback, useEffect, useRef, useState } from 'react'
import { api } from '../api/client'
import type { Day, Item, Label, Today } from '../api/types'
import Icon from '../components/Icon'
import DayNote from '../components/DayNote'
import OverdueSection from '../components/OverdueSection'
import TaskRow from '../components/TaskRow'
import TaskSheet from '../components/TaskSheet'
import { formatDayTitle } from '../lib/dates'
import { setDone } from '../lib/taskApi'
import { useAskScope } from '../lib/useAskScope'

type Props = { date: string; isToday: boolean; labels: Label[]; onBack?: () => void; /** đổi giá trị = tải lại */ refresh?: number }

export default function DayScreen({ date, isToday, labels, onBack, refresh }: Props) {
  const [data, setData] = useState<(Day & Partial<Today>) | null>(null)
  const [dataFor, setDataFor] = useState('') // data đang giữ là của ngày nào
  const [loadError, setLoadError] = useState(false)
  const [toggleError, setToggleError] = useState('')
  const [sheetOpen, setSheetOpen] = useState(false)
  const [editing, setEditing] = useState<Item | undefined>()
  const inputRef = useRef<HTMLInputElement>(null)
  const [askScope, scopeDialog] = useAskScope()

  const load = useCallback(() => {
    api<Day & Partial<Today>>(isToday ? '/today' : `/days/${date}`)
      .then((d) => { setData(d); setDataFor(date); setLoadError(false) })
      .catch(() => setLoadError(true))
  }, [date, isToday])

  useEffect(() => load(), [load, refresh])

  function openAdd() {
    setEditing(undefined)
    setSheetOpen(true)
    inputRef.current?.focus() // phải gọi ngay trong lúc bấm thì iOS mới bật bàn phím
  }

  function openEdit(item: Item) {
    setEditing(item)
    setSheetOpen(true)
  }

  async function toggle(item: Item) {
    const same = (i: Item) => i.taskId === item.taskId && i.seriesId === item.seriesId && i.occurrenceDate === item.occurrenceDate
    const mark = (done: boolean) => {
      const set = (i: Item) => (same(i) ? { ...i, done } : i)
      setData((d) => d && { ...d, items: d.items.map(set), overdue: d.overdue?.map(set) })
    }
    mark(!item.done)
    setToggleError('')
    try {
      await setDone(item, !item.done)
      load()
    } catch {
      mark(item.done)
      setToggleError('Chưa cập nhật được. Thử lại sau.')
    }
  }

  const timed = data?.items.filter((i) => i.startTime) ?? []
  const untimed = data?.items.filter((i) => !i.startTime) ?? []

  return (
    <main className="screen">
      <header className="screen-header">
        {onBack && <button type="button" className="icon-btn" aria-label="Quay lại" onClick={onBack}><Icon name="back" /></button>}
        <div>
          {isToday && <p className="muted" style={{ margin: 0 }}>Hôm nay</p>}
          <h1 className="screen-title">{formatDayTitle(date)}</h1>
        </div>
      </header>

      {loadError && <p role="alert" className="error">Không tải được dữ liệu. Mở lại app để thử lại.</p>}
      {toggleError && <p role="alert" className="error">{toggleError}</p>}

      {data?.overdue && data.overdue.length > 0 && (
        <OverdueSection items={data.overdue} today={data.date} labels={labels} onChanged={load} onOpen={openEdit} />
      )}

      {data?.deadlines?.map(({ item, daysLeft }) => (
        <button key={item.taskId} type="button" className="deadline-banner" style={{ width: '100%', textAlign: 'left' }}
          onClick={() => openEdit(item)}>
          <Icon name="alert" />
          <span>{item.title}: {daysLeft === 0 ? 'hạn hôm nay' : `còn ${daysLeft} ngày`}</span>
        </button>
      ))}

      <section className="section" aria-label="Lịch">
        <h2 className="section-title">Lịch</h2>
        {timed.length === 0 ? <p className="empty">Chưa có lịch.</p> : (
          <ul className="card" style={{ listStyle: 'none', margin: 0, padding: 0 }}>
            {timed.map((i) => (
              <TaskRow key={`${i.taskId}-${i.seriesId}-${i.occurrenceDate}`} item={i} labels={labels} showTime onToggle={toggle} onOpen={openEdit} />
            ))}
          </ul>
        )}
      </section>

      <section className="section" aria-label="Việc cần làm">
        <h2 className="section-title">Việc cần làm</h2>
        {untimed.length === 0 ? <p className="empty">Chưa có việc.</p> : (
          <ul className="card" style={{ listStyle: 'none', margin: 0, padding: 0 }}>
            {untimed.map((i) => (
              <TaskRow key={`${i.taskId}-${i.seriesId}-${i.occurrenceDate}`} item={i} labels={labels} onToggle={toggle} onOpen={openEdit} />
            ))}
          </ul>
        )}
      </section>

      {/* Chờ có dữ liệu của đúng ngày, kẻo ghi chú ngày cũ hiện (và bị lưu) sang ngày mới */}
      {data && dataFor === date && <DayNote key={date} date={date} initial={data.note} />}

      <button type="button" className="fab" aria-label="Thêm việc" onClick={openAdd}>
        <Icon name="plus" size={22} />Thêm
      </button>

      <TaskSheet open={sheetOpen} date={date} item={editing} labels={labels} inputRef={inputRef}
        askScope={askScope} onClose={() => setSheetOpen(false)} onSaved={() => { setSheetOpen(false); load() }} />
      {scopeDialog}
    </main>
  )
}
