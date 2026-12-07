import { describe, expect, it } from 'vitest'
import type { Item } from '../api/types'
import { checkDates, findConflicts } from './conflicts'

function item(p: Partial<Item>): Item {
  return {
    taskId: 1, seriesId: null, occurrenceDate: null, repeatWeekdays: null, date: '2026-12-08', title: 'Việc',
    startTime: null, endTime: null, labelId: null, isDeadline: false, remindMinutes: null, note: null, done: false, ...p,
  }
}
const at = (startTime: string | null, endTime: string | null = null) => ({ date: '2026-12-08', startTime, endTime })

describe('findConflicts', () => {
  it('đè giờ thì trùng', () => {
    expect(findConflicts([item({ startTime: '17:30', endTime: '18:30' })], at('18:00', '19:00'))).toHaveLength(1)
  })

  it('chạm đầu mút thì không trùng', () => {
    expect(findConflicts([item({ startTime: '17:30', endTime: '18:30' })], at('18:30', '19:00'))).toHaveLength(0)
  })

  it('thiếu giờ kết thúc thì coi là 1 tiếng', () => {
    const items = [item({ startTime: '17:30' })]
    expect(findConflicts(items, at('18:15'))).toHaveLength(1)
    expect(findConflicts(items, at('18:30'))).toHaveLength(0)
  })

  it('việc không giờ không bao giờ trùng', () => {
    expect(findConflicts([item({ startTime: null })], at('17:30'))).toHaveLength(0)
    expect(findConflicts([item({ startTime: '17:30' })], at(null))).toHaveLength(0)
  })

  it('không tự trùng với chính mình', () => {
    expect(findConflicts([item({ taskId: 9, startTime: '17:30' })], { ...at('17:30'), taskId: 9 })).toHaveLength(0)
    expect(findConflicts([item({ taskId: null, seriesId: 5, startTime: '17:30' })], { ...at('17:30'), seriesId: 5 })).toHaveLength(0)
  })

  it('việc đã xong vẫn tính', () => {
    expect(findConflicts([item({ startTime: '17:30', done: true })], at('17:45'))).toHaveLength(1)
  })

  it('ngày khác thì không trùng dù cùng giờ', () => {
    expect(findConflicts([item({ date: '2026-12-09', startTime: '17:30' })], at('17:30'))).toHaveLength(0)
  })
})

describe('checkDates', () => {
  it('không lặp thì chỉ ngày đã chọn', () => {
    expect(checkDates('2026-12-07', [])).toEqual(['2026-12-07'])
  })

  it('lặp thì các ngày trong tuần đầu rơi vào thứ đã chọn', () => {
    expect(checkDates('2026-12-07', [3, 5])).toEqual(['2026-12-09', '2026-12-11'])
    expect(checkDates('2026-12-10', [1, 4])).toEqual(['2026-12-10', '2026-12-14'])
  })
})
