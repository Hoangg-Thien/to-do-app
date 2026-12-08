import { useEffect, useRef, useState, type FormEvent, type RefObject } from 'react'
import { api, json } from '../api/client'
import type { Day, Item, Label, Scope, TaskInput } from '../api/types'
import { checkDates, findConflicts } from '../lib/conflicts'
import { WEEKDAY_SHORT, formatDayTitle } from '../lib/dates'
import type { AskScope } from '../lib/useAskScope'
import Icon from './Icon'

const REMIND_OPTIONS: [string, string][] = [
  ['', 'Không nhắc'], ['15', '15 phút'], ['30', '30 phút'], ['60', '1 tiếng'], ['120', '2 tiếng'],
]

type Form = {
  title: string
  /** null = chưa tự chọn ngày: theo ngày của màn (màn Hôm nay đổi ngày khi app hiện lại hôm sau) */
  date: string | null
  startTime: string
  endTime: string
  labelId: string
  isDeadline: boolean
  remind: string
  note: string
  weekdays: number[]
}

function fromItem(item: Item | undefined): Form {
  if (!item) {
    return { title: '', date: null, startTime: '', endTime: '', labelId: '', isDeadline: false, remind: '30', note: '', weekdays: [] }
  }
  return {
    title: item.title,
    date: item.date,
    startTime: item.startTime ?? '',
    endTime: item.endTime ?? '',
    labelId: item.labelId == null ? '' : String(item.labelId),
    isDeadline: item.isDeadline,
    remind: item.remindMinutes == null ? '' : String(item.remindMinutes),
    note: item.note ?? '',
    weekdays: item.repeatWeekdays ?? [],
  }
}

const orNull = (s: string) => (s === '' ? null : s)
const numOrNull = (s: string) => (s === '' ? null : Number(s))
const sameDays = (a: number[], b: number[]) => a.length === b.length && a.every((d, i) => d === b[i])

/** Body POST cho việc mới: chỉ gửi trường đã điền, để thêm nhanh chỉ còn {title, date}. */
function createBody(f: Form, date: string): TaskInput {
  const body: TaskInput = { title: f.title.trim(), date }
  if (f.startTime) {
    body.startTime = f.startTime
    if (f.endTime) body.endTime = f.endTime
    body.remindMinutes = numOrNull(f.remind)
  }
  if (f.labelId) body.labelId = Number(f.labelId)
  if (f.isDeadline) body.isDeadline = true
  if (f.note.trim()) body.note = f.note
  if (!f.isDeadline && f.weekdays.length > 0) body.repeatWeekdays = f.weekdays
  return body
}

/** Body PATCH khi sửa: chỉ các trường khác với item. */
function changedFields(item: Item, f: Form): TaskInput {
  const body: TaskInput = {}
  if (f.title.trim() !== item.title) body.title = f.title.trim()
  if (f.date != null && f.date !== item.date) body.date = f.date
  if (orNull(f.startTime) !== item.startTime) body.startTime = orNull(f.startTime)
  if (orNull(f.endTime) !== item.endTime) body.endTime = orNull(f.endTime)
  if (numOrNull(f.labelId) !== item.labelId) body.labelId = numOrNull(f.labelId)
  if (item.seriesId == null && f.isDeadline !== item.isDeadline) body.isDeadline = f.isDeadline
  if (numOrNull(f.remind) !== item.remindMinutes) body.remindMinutes = numOrNull(f.remind)
  const note = f.note.trim() ? f.note : null
  if (note !== item.note) body.note = note
  if (item.repeatWeekdays && !sameDays(f.weekdays, item.repeatWeekdays)) body.repeatWeekdays = f.weekdays
  return body
}

const occurrenceUrl = (item: Item, scope: Scope) => `/series/${item.seriesId}/occurrences/${item.occurrenceDate}?scope=${scope}`

type Props = {
  open: boolean
  date: string
  item?: Item
  labels: Label[]
  onSaved: () => void
  onClose: () => void
  /** Ô tên luôn nằm trong DOM để màn gọi focus() ngay trong lúc bấm nút + (iOS mới bật bàn phím). */
  inputRef: RefObject<HTMLInputElement | null>
  /** Hỏi "Chỉ lần này / Từ giờ về sau" khi sửa hoặc xóa buổi lặp; null = Hủy. */
  askScope?: AskScope
}

export default function TaskSheet({ open, date, item, labels, onSaved, onClose, inputRef, askScope = async () => 'THIS' }: Props) {
  const [form, setForm] = useState<Form>(() => fromItem(item))
  const [details, setDetails] = useState(!!item)
  const [warnings, setWarnings] = useState<string[]>([])
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const dayCache = useRef(new Map<string, Promise<Item[]>>())

  useEffect(() => {
    if (!open) return
    setForm(fromItem(item))
    setDetails(!!item)
    setError('')
    setWarnings([])
    dayCache.current = new Map()
    // Chỉ dựng lại form khi mở sheet hoặc đổi việc; ngày của màn đổi (app hiện lại hôm sau) không được xóa chữ đang gõ
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, item])

  const formDate = form.date ?? date
  const isSeries = item?.seriesId != null
  const weekdaysChanged = isSeries && !sameDays(form.weekdays, item!.repeatWeekdays ?? [])
  const dateChanged = isSeries && form.date !== item!.date
  const repeatDays = !item ? (form.isDeadline ? [] : form.weekdays) : weekdaysChanged ? form.weekdays : []
  const showRepeat = !form.isDeadline && (!item || isSeries)

  // Xét trùng theo đúng ngày trong form (và các thứ lặp đã chọn), đợi 300ms sau lần đổi cuối.
  const checkKey = `${formDate}|${form.startTime}|${form.endTime}|${repeatDays.join(',')}`
  useEffect(() => {
    if (!open || !form.startTime) {
      setWarnings([])
      return
    }
    let cancelled = false
    const base = weekdaysChanged ? item!.occurrenceDate! : formDate
    const dates = checkDates(base, repeatDays)
    const load = (d: string) => {
      let p = dayCache.current.get(d)
      if (!p) {
        p = api<Day>(`/days/${d}`).then((day) => day.items)
        dayCache.current.set(d, p)
      }
      return p
    }
    const timer = setTimeout(async () => {
      try {
        const days = await Promise.all(dates.map(load))
        const lines: string[] = []
        dates.forEach((d, i) => {
          const hits = findConflicts(days[i], { date: d, startTime: form.startTime, endTime: orNull(form.endTime), taskId: item?.taskId, seriesId: item?.seriesId })
          if (hits.length === 0) return
          const names = hits.map((h) => `${h.title} (${h.startTime})`).join(', ')
          lines.push(repeatDays.length === 0 ? `Trùng giờ với: ${names}` : `${formatDayTitle(d)}: trùng giờ với ${names}`)
        })
        if (!cancelled) setWarnings(lines)
      } catch {
        if (!cancelled) setWarnings([])
      }
    }, 300)
    return () => {
      cancelled = true
      clearTimeout(timer)
    }
    // checkKey gom các giá trị form ảnh hưởng tới việc xét trùng
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, checkKey, item])

  const set = <K extends keyof Form>(key: K, value: Form[K]) => setForm((f) => ({ ...f, [key]: value }))

  function setStart(v: string) {
    // Vừa thêm giờ cho việc chưa có giờ: mặc định nhắc trước 30 phút
    // Xóa giờ bắt đầu thì xóa luôn giờ kết thúc (ô kết thúc bị khóa, server cũng không nhận kết thúc khi thiếu bắt đầu)
    setForm((f) => ({ ...f, startTime: v, endTime: v ? f.endTime : '', remind: !f.startTime && v && !item?.startTime ? '30' : f.remind }))
  }

  function toggleDay(d: number) {
    setForm((f) => ({ ...f, weekdays: f.weekdays.includes(d) ? f.weekdays.filter((x) => x !== d) : [...f.weekdays, d].sort() }))
  }

  async function remove() {
    if (!item || busy) return
    let url: string
    if (item.seriesId == null) {
      if (!window.confirm(`Xóa “${item.title}”?`)) return
      url = `/tasks/${item.taskId}`
    } else {
      const scope = await askScope('Xóa buổi này hay cả chuỗi?')
      if (!scope) return
      url = occurrenceUrl(item, scope)
    }
    setBusy(true)
    try {
      await api(url, { method: 'DELETE' })
      onSaved()
    } catch {
      setError('Chưa xóa được. Thử lại sau.')
    } finally {
      setBusy(false)
    }
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (!form.title.trim() || busy) return
    if (dateChanged && weekdaysChanged) {
      setError('Đổi ngày và đổi thứ lặp cần lưu riêng từng lần.')
      return
    }
    if (isSeries && form.weekdays.length === 0) {
      setError('Chọn ít nhất một thứ. Muốn ngừng lặp thì xóa "Từ giờ về sau".')
      return
    }
    setBusy(true)
    setError('')
    try {
      if (!item) {
        await api('/tasks', json('POST', createBody(form, formDate)))
      } else {
        const body = changedFields(item, form)
        if (Object.keys(body).length > 0) {
          if (item.seriesId == null) {
            await api(`/tasks/${item.taskId}`, json('PATCH', body))
          } else {
            // Đổi ngày chỉ áp cho buổi này, đổi thứ lặp áp từ buổi này về sau; còn lại thì hỏi
            const scope = dateChanged ? 'THIS' : weekdaysChanged ? 'FOLLOWING' : await askScope()
            if (!scope) return
            await api(occurrenceUrl(item, scope), json('PATCH', body))
          }
        }
      }
      onSaved()
    } catch {
      setError('Chưa lưu được. Kiểm tra lại giờ và thử lại.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="backdrop" data-open={open} aria-hidden={!open} onClick={(e) => e.target === e.currentTarget && onClose()}
      onKeyDown={(e) => e.key === 'Escape' && onClose()}>
      <form className="sheet" role="dialog" aria-modal="true" aria-label={item ? 'Sửa việc' : 'Thêm việc'} onSubmit={submit}>
        <div className="sheet-handle" />
        <div className="sheet-head">
          <h2 className="sheet-title">{item ? 'Sửa việc' : 'Thêm việc'}</h2>
          <button type="button" className="icon-btn" aria-label="Đóng" onClick={onClose}><Icon name="close" /></button>
        </div>
        <div className="stack">
          <label className="field">
            <span>Tên việc</span>
            <input ref={inputRef} className="input" value={form.title} onChange={(e) => set('title', e.target.value)}
              enterKeyHint="done" autoComplete="off" placeholder="Ví dụ: Soạn giáo án" />
          </label>

          {!details ? (
            <button type="button" className="btn btn-ghost" onClick={() => setDetails(true)}>Thêm chi tiết</button>
          ) : (
            <>
              <label className="field">
                <span>Ngày</span>
                <input className="input" type="date" value={formDate} required onChange={(e) => set('date', e.target.value)} />
              </label>
              <div className="grid-2">
                <label className="field">
                  <span>Bắt đầu</span>
                  <input className="input" type="time" value={form.startTime} onChange={(e) => setStart(e.target.value)} />
                </label>
                <label className="field">
                  <span>Kết thúc</span>
                  <input className="input" type="time" value={form.endTime} disabled={!form.startTime}
                    onChange={(e) => set('endTime', e.target.value)} />
                </label>
              </div>
              {form.startTime && (
                <label className="field">
                  <span>Nhắc trước</span>
                  <select className="input" value={form.remind} onChange={(e) => set('remind', e.target.value)}>
                    {REMIND_OPTIONS.map(([v, text]) => <option key={v} value={v}>{text}</option>)}
                  </select>
                </label>
              )}
              <label className="field">
                <span>Nhãn</span>
                <select className="input" value={form.labelId} onChange={(e) => set('labelId', e.target.value)}>
                  <option value="">Không nhãn</option>
                  {labels.map((l) => <option key={l.id} value={l.id}>{l.name}</option>)}
                </select>
              </label>
              {!isSeries && (
                <label className="toggle">
                  <span>Đây là deadline</span>
                  <input type="checkbox" checked={form.isDeadline} onChange={(e) => set('isDeadline', e.target.checked)} />
                </label>
              )}
              {showRepeat && (
                <div role="group" aria-label="Lặp lại hằng tuần" className="field">
                  <span>Lặp lại hằng tuần</span>
                  <div className="chips">
                    {WEEKDAY_SHORT.map((name, i) => (
                      <button key={name} type="button" className="chip" aria-pressed={form.weekdays.includes(i + 1)}
                        onClick={() => toggleDay(i + 1)}>{name}</button>
                    ))}
                  </div>
                </div>
              )}
              <label className="field">
                <span>Ghi chú</span>
                <textarea className="input" value={form.note} onChange={(e) => set('note', e.target.value)} />
              </label>
            </>
          )}

          {dateChanged && <p className="hint">Đổi ngày chỉ áp dụng cho buổi này</p>}
          {weekdaysChanged && <p className="hint">Đổi thứ lặp áp dụng từ buổi này về sau</p>}
          {warnings.map((w) => (
            <p key={w} className="warning"><Icon name="alert" size={18} /><span>{w}</span></p>
          ))}
          {error && <p role="alert" className="error">{error}</p>}
          <button className="btn btn-primary" disabled={!form.title.trim() || busy}>Lưu</button>
          {item && <button type="button" className="btn btn-ghost btn-danger" disabled={busy} onClick={remove}>
            <Icon name="trash" size={18} />Xóa</button>}
        </div>
      </form>
    </div>
  )
}
