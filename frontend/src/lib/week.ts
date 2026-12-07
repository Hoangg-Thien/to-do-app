import type { Item } from '../api/types'

const DEFAULT_MINUTES = 60 // thiếu giờ kết thúc thì tính 1 tiếng, giống lúc xét trùng

const toMin = (hhmm: string) => {
  const [h, m] = hhmm.split(':').map(Number)
  return h * 60 + m
}

/** Tổng số phút đã có lịch trong ngày; các khoảng đè nhau được gộp, không đếm hai lần. */
export function bookedMinutes(items: Item[]): number {
  const spans = items
    .filter((i) => i.startTime)
    .map((i) => {
      const s = toMin(i.startTime!)
      return [s, i.endTime ? toMin(i.endTime) : s + DEFAULT_MINUTES] as const
    })
    .sort((a, b) => a[0] - b[0])
  let total = 0
  let curStart = -1
  let curEnd = -1
  for (const [s, e] of spans) {
    if (s > curEnd) {
      total += curEnd - curStart
      curStart = s
      curEnd = e
    } else {
      curEnd = Math.max(curEnd, e)
    }
  }
  return total + (curEnd - curStart)
}

export function formatBooked(minutes: number): string {
  if (minutes === 0) return 'Chưa có lịch'
  const h = Math.floor(minutes / 60)
  const m = minutes % 60
  return `${[h && `${h} giờ`, m && `${m} phút`].filter(Boolean).join(' ')} có lịch`
}
