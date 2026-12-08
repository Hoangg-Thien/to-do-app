import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { Item, Label, Today } from '../api/types'
import DayScreen from './DayScreen'

const LABELS: Label[] = [{ id: 2, name: 'Dạy thêm', color: '#16A34A' }]

function item(p: Partial<Item>): Item {
  return {
    taskId: 1, seriesId: null, occurrenceDate: null, repeatWeekdays: null, date: '2026-12-08', title: 'Việc',
    startTime: null, endTime: null, labelId: null, isDeadline: false, remindMinutes: null, note: null, done: false, ...p,
  }
}

const TODAY: Today = {
  date: '2026-12-08',
  overdue: [],
  deadlines: [{ item: item({ taskId: 9, title: 'Bài hội khoa', date: '2026-12-11', isDeadline: true }), daysLeft: 3 }],
  items: [
    item({ taskId: 1, title: 'Dạy ở trường', startTime: '07:00' }),
    item({ taskId: null, seriesId: 5, occurrenceDate: '2026-12-08', repeatWeekdays: [2], title: 'Dạy thêm', startTime: '17:30', remindMinutes: 30, labelId: 2 }),
    item({ taskId: 3, title: 'Soạn giáo án' }),
  ],
  note: '',
}

function mockApi() {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const url = String(input)
    if (url === '/api/today') return Response.json(TODAY)
    if (url.startsWith('/api/days/')) return Response.json({ date: '2026-12-08', items: [], note: '' })
    if (init?.method === 'PATCH') return Response.json(item({}))
    return new Response(null, { status: 404 })
  })
}

describe('DayScreen', () => {
  it('hiện deadline, lịch theo giờ có chuông, việc cần làm', async () => {
    mockApi()
    render(<DayScreen date="2026-12-08" isToday labels={LABELS} />)
    expect(await screen.findByText('Bài hội khoa: còn 3 ngày')).toBeInTheDocument()
    const schedule = screen.getByRole('region', { name: 'Lịch' })
    expect(within(schedule).getByText('07:00')).toBeInTheDocument()
    expect(within(schedule).getByText('Dạy thêm', { selector: '.item-title' })).toBeInTheDocument()
    expect(within(schedule).getByLabelText('Có nhắc')).toBeInTheDocument()
    const todo = screen.getByRole('region', { name: 'Việc cần làm' })
    expect(within(todo).getByText('Soạn giáo án')).toBeInTheDocument()
  })

  it('focusHappensInTapHandler: bấm + thì ô tên được focus ngay trong lúc bấm', async () => {
    mockApi()
    render(<DayScreen date="2026-12-08" isToday labels={LABELS} />)
    await screen.findByText('Soạn giáo án')
    const input = screen.getByLabelText('Tên việc')
    expect(input).toBeInTheDocument() // có sẵn trong DOM khi sheet đóng
    fireEvent.click(screen.getByRole('button', { name: 'Thêm việc' }))
    expect(document.activeElement).toBe(input) // không chờ render
  })

  it('tick xong buổi lặp gọi API chuỗi với ngày gốc và scope THIS', async () => {
    const fetchMock = mockApi()
    render(<DayScreen date="2026-12-08" isToday labels={LABELS} />)
    await screen.findByText('Soạn giáo án')
    await userEvent.click(screen.getByRole('checkbox', { name: 'Xong: Dạy thêm' }))
    await waitFor(() => expect(fetchMock.mock.calls.map(([u]) => String(u)))
      .toContain('/api/series/5/occurrences/2026-12-08?scope=THIS'))
  })

  it('tick xong việc một lần gọi PATCH /tasks', async () => {
    const fetchMock = mockApi()
    render(<DayScreen date="2026-12-08" isToday labels={LABELS} />)
    await userEvent.click(await screen.findByRole('checkbox', { name: 'Xong: Soạn giáo án' }))
    await waitFor(() => {
      const call = fetchMock.mock.calls.find(([u]) => String(u) === '/api/tasks/3')
      expect(JSON.parse(call![1]!.body as string)).toEqual({ done: true })
    })
  })

  it('ngày khác hôm nay thì tải /days và có nút quay lại', async () => {
    const fetchMock = mockApi()
    const onBack = vi.fn()
    render(<DayScreen date="2026-12-10" isToday={false} labels={LABELS} onBack={onBack} />)
    await waitFor(() => expect(fetchMock.mock.calls.map(([u]) => String(u))).toContain('/api/days/2026-12-10'))
    expect(screen.getByRole('heading', { name: 'Thứ Năm, 10/12' })).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Quay lại' }))
    expect(onBack).toHaveBeenCalled()
  })

  it('tick xong bị lỗi (mất mạng) thì trả ô tick về và báo lỗi', async () => {
    const fetchMock = mockApi()
    render(<DayScreen date="2026-12-08" isToday labels={LABELS} />)
    const box = await screen.findByRole('checkbox', { name: 'Xong: Soạn giáo án' })
    fetchMock.mockRejectedValue(new TypeError('Failed to fetch'))
    await userEvent.click(box)
    expect(await screen.findByText('Chưa cập nhật được. Thử lại sau.')).toBeInTheDocument()
    expect(screen.getByRole('checkbox', { name: 'Xong: Soạn giáo án' })).toHaveAttribute('aria-checked', 'false')
  })
})
