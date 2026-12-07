// Khớp với ItemDto / DayDtos ở backend.

export type Item = {
  taskId: number | null // null = buổi lặp ảo, chưa có dòng trong DB
  seriesId: number | null // khác null = thuộc chuỗi lặp
  occurrenceDate: string | null // ngày gốc của buổi lặp; null với việc một lần
  repeatWeekdays: number[] | null // các thứ lặp của chuỗi; null với việc một lần
  date: string // ngày hiển thị thật
  title: string
  startTime: string | null
  endTime: string | null
  labelId: number | null
  isDeadline: boolean
  remindMinutes: number | null
  note: string | null
  done: boolean
}

export type TaskInput = {
  title?: string
  date?: string
  startTime?: string | null
  endTime?: string | null
  labelId?: number | null
  isDeadline?: boolean
  remindMinutes?: number | null
  note?: string | null
  repeatWeekdays?: number[]
  done?: boolean
}

export type Label = { id: number; name: string; color: string }

export type Today = {
  date: string
  overdue: Item[]
  deadlines: { item: Item; daysLeft: number }[]
  items: Item[]
  note: string
}

export type Day = { date: string; items: Item[]; note: string }

export type Week = { days: Day[] }

export type Scope = 'THIS' | 'FOLLOWING'
