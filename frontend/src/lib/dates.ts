// Ngày luôn ở dạng chuỗi "YYYY-MM-DD" theo giờ Việt Nam; tính toán qua UTC để không lệch múi giờ máy.

const VN_DAY = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' })
const WEEKDAY_NAMES = ['Chủ nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy']
export const WEEKDAY_SHORT = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'] // chỉ số 0 = thứ Hai

const DAY_MS = 86_400_000

function toUtc(date: string): number {
  const [y, m, d] = date.split('-').map(Number)
  return Date.UTC(y, m - 1, d)
}

function fromUtc(ms: number): string {
  return new Date(ms).toISOString().slice(0, 10)
}

export function todayVN(): string {
  return VN_DAY.format(new Date())
}

export function addDays(date: string, n: number): string {
  return fromUtc(toUtc(date) + n * DAY_MS)
}

export function daysBetween(a: string, b: string): number {
  return Math.round((toUtc(b) - toUtc(a)) / DAY_MS)
}

/** 1 = thứ Hai … 7 = Chủ nhật (giống java.time.DayOfWeek). */
export function weekdayOf(date: string): number {
  const js = new Date(toUtc(date)).getUTCDay()
  return js === 0 ? 7 : js
}

export function mondayOf(date: string): string {
  return addDays(date, 1 - weekdayOf(date))
}

/** "Thứ Ba, 8/12" */
export function formatDayTitle(date: string): string {
  const d = new Date(toUtc(date))
  return `${WEEKDAY_NAMES[d.getUTCDay()]}, ${d.getUTCDate()}/${d.getUTCMonth() + 1}`
}
