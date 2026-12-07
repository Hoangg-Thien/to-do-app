import { describe, expect, it } from 'vitest'
import type { Item } from '../api/types'
import { bookedMinutes, formatBooked } from './week'

const t = (startTime: string | null, endTime: string | null = null) => ({ startTime, endTime }) as Item

describe('bookedMinutes', () => {
  it('cộng các khoảng, thiếu giờ kết thúc tính 1 tiếng', () => {
    expect(bookedMinutes([t('07:00', '11:30'), t('17:30')])).toBe(330)
  })

  it('gộp các khoảng đè nhau, không đếm hai lần', () => {
    expect(bookedMinutes([t('17:00', '18:00'), t('17:30', '19:00'), t('18:30')])).toBe(150)
  })

  it('bỏ qua việc không giờ', () => {
    expect(bookedMinutes([t(null), t('08:00', '08:45')])).toBe(45)
  })

  it('không có gì là 0', () => {
    expect(bookedMinutes([])).toBe(0)
  })
})

describe('formatBooked', () => {
  it('viết giờ phút tiếng Việt', () => {
    expect(formatBooked(330)).toBe('5 giờ 30 phút có lịch')
    expect(formatBooked(120)).toBe('2 giờ có lịch')
    expect(formatBooked(45)).toBe('45 phút có lịch')
    expect(formatBooked(0)).toBe('Chưa có lịch')
  })
})
