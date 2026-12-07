import type { Item } from '../api/types'
import { addDays, weekdayOf } from './dates'

const DEFAULT_MINUTES = 60 // thiếu giờ kết thúc thì tạm coi là 1 tiếng, chỉ để xét trùng

export type Candidate = {
  date: string
  startTime: string | null
  endTime: string | null
  taskId?: number | null
  seriesId?: number | null
}

function minutes(hhmm: string): number {
  const [h, m] = hhmm.split(':').map(Number)
  return h * 60 + m
}

function span(startTime: string, endTime: string | null): [number, number] {
  const start = minutes(startTime)
  return [start, endTime ? minutes(endTime) : start + DEFAULT_MINUTES]
}

/** Các việc cùng ngày bị đè giờ với c. Không tính chính nó (cùng taskId hoặc cùng chuỗi lặp). */
export function findConflicts(items: Item[], c: Candidate): Item[] {
  if (!c.startTime) return []
  const [s, e] = span(c.startTime, c.endTime)
  return items.filter((i) => {
    if (i.date !== c.date || !i.startTime) return false
    if (c.taskId != null && i.taskId === c.taskId) return false
    if (c.seriesId != null && i.seriesId === c.seriesId) return false
    const [is, ie] = span(i.startTime, i.endTime)
    return is < e && s < ie
  })
}

/** Ngày cần xét trùng: ngày đã chọn, hoặc các ngày của tuần đầu chuỗi lặp. */
export function checkDates(date: string, repeatWeekdays: number[]): string[] {
  if (repeatWeekdays.length === 0) return [date]
  return Array.from({ length: 7 }, (_, i) => addDays(date, i)).filter((d) => repeatWeekdays.includes(weekdayOf(d)))
}
