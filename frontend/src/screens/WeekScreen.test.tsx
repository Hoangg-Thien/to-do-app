import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi, type MockInstance } from 'vitest'
import type { Item, Week } from '../api/types'
import { addDays } from '../lib/dates'
import WeekScreen from './WeekScreen'

function item(p: Partial<Item>): Item {
  return {
    taskId: 1, seriesId: null, occurrenceDate: null, repeatWeekdays: null, date: '2026-12-07', title: 'Việc',
    startTime: null, endTime: null, labelId: null, isDeadline: false, remindMinutes: null, note: null, done: false, ...p,
  }
}

function week(start: string): Week {
  return {
    days: Array.from({ length: 7 }, (_, i) => {
      const date = addDays(start, i)
      const items = date === '2026-12-07'
        ? [item({ title: 'Dạy ở trường', startTime: '07:00', endTime: '11:30' }), item({ title: 'Dạy thêm', startTime: '17:30' }),
            item({ title: 'Soạn giáo án' }), item({ title: 'Chấm bài' })]
        : []
      return { date, items, note: '' }
    }),
  }
}

let fetchMock: MockInstance<typeof fetch>
beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2026-12-08T03:00:00Z')) // 10:00 thứ Ba 8/12 giờ VN
  fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
    const start = String(input).match(/start=(\d{4}-\d{2}-\d{2})/)![1]
    return Response.json(week(start))
  })
})

const urls = () => fetchMock.mock.calls.map(([u]) => String(u))

describe('WeekScreen', () => {
  it('7 khối từ thứ Hai tới Chủ nhật của tuần này', async () => {
    render(<WeekScreen today="2026-12-08" onOpenDay={vi.fn()} />)
    const days = await screen.findAllByRole('button', { name: /^(Thứ|Chủ nhật)/ })
    expect(days.map((d) => d.querySelector('strong')!.textContent)).toEqual([
      'Thứ Hai, 7/12', 'Thứ Ba, 8/12', 'Thứ Tư, 9/12', 'Thứ Năm, 10/12', 'Thứ Sáu, 11/12', 'Thứ Bảy, 12/12', 'Chủ nhật, 13/12',
    ])
    expect(urls()).toContain('/api/week?start=2026-12-07')
  })

  it('ghi tổng giờ có lịch và số việc không giờ', async () => {
    render(<WeekScreen today="2026-12-08" onOpenDay={vi.fn()} />)
    const monday = await screen.findByRole('button', { name: /^Thứ Hai, 7\/12/ })
    expect(within(monday).getByText('5 giờ 30 phút có lịch')).toBeInTheDocument()
    expect(within(monday).getByText('2 việc không giờ')).toBeInTheDocument()
    expect(within(monday).getByText('Dạy thêm')).toBeInTheDocument()
    const tuesday = screen.getByRole('button', { name: /^Thứ Ba, 8\/12/ })
    expect(within(tuesday).getByText('Chưa có lịch')).toBeInTheDocument()
  })

  it('hôm nay được làm nổi', async () => {
    render(<WeekScreen today="2026-12-08" onOpenDay={vi.fn()} />)
    const tuesday = await screen.findByRole('button', { name: /^Thứ Ba, 8\/12/ })
    expect(tuesday).toHaveAttribute('aria-current', 'date')
    expect(screen.getByRole('button', { name: /^Thứ Hai, 7\/12/ })).not.toHaveAttribute('aria-current')
  })

  it('nút ‹ và › chuyển tuần', async () => {
    render(<WeekScreen today="2026-12-08" onOpenDay={vi.fn()} />)
    await screen.findByRole('button', { name: /^Thứ Hai, 7\/12/ })
    await userEvent.click(screen.getByRole('button', { name: 'Tuần sau' }))
    expect(await screen.findByRole('button', { name: /^Thứ Hai, 14\/12/ })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Tuần trước' }))
    await userEvent.click(screen.getByRole('button', { name: 'Tuần trước' }))
    expect(await screen.findByRole('button', { name: /^Thứ Hai, 30\/11/ })).toBeInTheDocument()
    await waitFor(() => expect(urls()).toEqual(expect.arrayContaining(['/api/week?start=2026-12-14', '/api/week?start=2026-11-30'])))
  })

  it('bấm vào một ngày thì mở ngày đó', async () => {
    const onOpenDay = vi.fn()
    render(<WeekScreen today="2026-12-08" onOpenDay={onOpenDay} />)
    await userEvent.click(await screen.findByRole('button', { name: /^Thứ Năm, 10\/12/ }))
    expect(onOpenDay).toHaveBeenCalledWith('2026-12-10')
  })
})
