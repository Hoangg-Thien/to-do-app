import { describe, expect, it, vi } from 'vitest'
import { addDays, daysBetween, formatDayTitle, mondayOf, todayVN, weekdayOf } from './dates'

describe('dates', () => {
  it('formatDayTitle viết thứ tiếng Việt', () => {
    expect(formatDayTitle('2026-12-08')).toBe('Thứ Ba, 8/12')
    expect(formatDayTitle('2026-12-13')).toBe('Chủ nhật, 13/12')
    expect(formatDayTitle('2026-12-07')).toBe('Thứ Hai, 7/12')
  })

  it('todayVN theo giờ Việt Nam khi UTC còn là hôm qua', () => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-12-07T23:30:00Z'))
    expect(todayVN()).toBe('2026-12-08')
  })

  it('addDays qua tháng và năm', () => {
    expect(addDays('2026-12-30', 3)).toBe('2027-01-02')
    expect(addDays('2026-12-08', -8)).toBe('2026-11-30')
  })

  it('mondayOf', () => {
    expect(mondayOf('2026-12-13')).toBe('2026-12-07')
    expect(mondayOf('2026-12-07')).toBe('2026-12-07')
    expect(mondayOf('2026-12-08')).toBe('2026-12-07')
  })

  it('weekdayOf: 1 = thứ Hai … 7 = Chủ nhật', () => {
    expect(weekdayOf('2026-12-07')).toBe(1)
    expect(weekdayOf('2026-12-13')).toBe(7)
  })

  it('daysBetween', () => {
    expect(daysBetween('2026-12-08', '2026-12-11')).toBe(3)
    expect(daysBetween('2026-12-08', '2026-12-08')).toBe(0)
  })
})
