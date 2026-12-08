import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createRef } from 'react'
import { describe, expect, it, vi } from 'vitest'
import type { Day, Item, Label } from '../api/types'
import TaskSheet from './TaskSheet'

const LABELS: Label[] = [{ id: 1, name: 'Trường', color: '#2563EB' }]

function item(p: Partial<Item>): Item {
  return {
    taskId: 1, seriesId: null, occurrenceDate: null, repeatWeekdays: null, date: '2026-12-08', title: 'Việc',
    startTime: null, endTime: null, labelId: null, isDeadline: false, remindMinutes: null, note: null, done: false, ...p,
  }
}

/** fetch giả: /api/days/{d} trả các việc trong `days`, POST/PATCH trả lại item. */
function mockApi(days: Record<string, Item[]> = {}) {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const url = String(input)
    const m = url.match(/^\/api\/days\/(\d{4}-\d{2}-\d{2})$/)
    if (m) return Response.json({ date: m[1], items: days[m[1]] ?? [], note: '' } satisfies Day)
    if (init?.method === 'POST' || init?.method === 'PATCH') return Response.json(item({}))
    return new Response(null, { status: 404 })
  })
}

function calls(fetchMock: ReturnType<typeof mockApi>) {
  return fetchMock.mock.calls.map(([u, init]) => ({ url: String(u), method: init?.method ?? 'GET', body: init?.body ? JSON.parse(init.body as string) : undefined }))
}

function renderSheet(props: Partial<Parameters<typeof TaskSheet>[0]> = {}) {
  const onSaved = vi.fn()
  render(<TaskSheet open date="2026-12-08" labels={LABELS} onSaved={onSaved} onClose={vi.fn()} inputRef={createRef()} {...props} />)
  return { onSaved }
}

const setField = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } })

describe('TaskSheet', () => {
  it('quickAddTitleOnly: gõ tên rồi Enter là lưu', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet()
    await userEvent.type(screen.getByLabelText('Tên việc'), 'Soạn giáo án{Enter}')
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(calls(fetchMock)).toContainEqual({ url: '/api/tasks', method: 'POST', body: { title: 'Soạn giáo án', date: '2026-12-08' } })
  })

  it('chỉ có ô tên và nút Lưu cho tới khi bấm Thêm chi tiết', async () => {
    mockApi()
    renderSheet()
    expect(screen.queryByLabelText('Bắt đầu')).not.toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
    expect(screen.getByLabelText('Bắt đầu')).toBeInTheDocument()
  })

  it('remindDefaultsTo30WhenTimeSet', async () => {
    const fetchMock = mockApi()
    renderSheet()
    await userEvent.type(screen.getByLabelText('Tên việc'), 'Dạy thêm')
    await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
    setField('Bắt đầu', '17:30')
    expect(screen.getByLabelText('Nhắc trước')).toHaveValue('30')
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await waitFor(() => expect(calls(fetchMock).find((c) => c.method === 'POST')?.body)
      .toEqual({ title: 'Dạy thêm', date: '2026-12-08', startTime: '17:30', remindMinutes: 30 }))
  })

  it('showsConflictWarningButAllowsSave', async () => {
    mockApi({ '2026-12-08': [item({ taskId: 7, title: 'Dạy thêm', startTime: '17:30' })] })
    renderSheet()
    await userEvent.type(screen.getByLabelText('Tên việc'), 'Họp phụ huynh')
    await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
    setField('Bắt đầu', '18:00')
    expect(await screen.findByText('Trùng giờ với: Dạy thêm (17:30)')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Lưu' })).toBeEnabled()
  })

  it('conflictUsesDateChosenInForm', async () => {
    const fetchMock = mockApi({
      '2026-12-08': [item({ taskId: 7, title: 'Dạy thêm', startTime: '17:30' })],
      '2026-12-10': [item({ taskId: 8, date: '2026-12-10', title: 'Tiệm sách', startTime: '19:30' })],
    })
    renderSheet()
    await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
    setField('Ngày', '2026-12-10')
    setField('Bắt đầu', '19:00')
    expect(await screen.findByText('Trùng giờ với: Tiệm sách (19:30)')).toBeInTheDocument()
    expect(calls(fetchMock).map((c) => c.url)).toContain('/api/days/2026-12-10')
    setField('Bắt đầu', '17:45')
    await waitFor(() => expect(screen.queryByText(/Trùng giờ/)).not.toBeInTheDocument())
    await new Promise((r) => setTimeout(r, 400))
    expect(screen.queryByText(/Trùng giờ/)).not.toBeInTheDocument()
  })

  it('conflictChecksSelectedWeekdays', async () => {
    const fetchMock = mockApi({
      '2026-12-11': [item({ taskId: 9, date: '2026-12-11', title: 'Họp tổ', startTime: '17:00', endTime: '18:00' })],
    })
    renderSheet({ date: '2026-12-07' })
    await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
    const repeat = screen.getByRole('group', { name: 'Lặp lại hằng tuần' })
    await userEvent.click(within(repeat).getByRole('button', { name: 'T4' }))
    await userEvent.click(within(repeat).getByRole('button', { name: 'T6' }))
    setField('Bắt đầu', '17:30')
    const warnings = await screen.findAllByText(/trùng giờ với/)
    expect(warnings.map((w) => w.textContent)).toEqual(['Thứ Sáu, 11/12: trùng giờ với Họp tổ (17:00)'])
    const urls = calls(fetchMock).map((c) => c.url)
    expect(urls).toContain('/api/days/2026-12-09')
    expect(urls).toContain('/api/days/2026-12-11')
    expect(urls).not.toContain('/api/days/2026-12-07')
  })

  it('editingSeriesIgnoresItsOwnOccurrences', async () => {
    const own = item({ taskId: null, seriesId: 5, occurrenceDate: '2026-12-08', repeatWeekdays: [2], title: 'Dạy thêm', startTime: '17:30' })
    const fetchMock = mockApi({ '2026-12-08': [own, { ...own, taskId: 44, occurrenceDate: '2026-12-01' }] })
    renderSheet({ item: own })
    setField('Bắt đầu', '17:45')
    await waitFor(() => expect(calls(fetchMock).map((c) => c.url)).toContain('/api/days/2026-12-08'))
    await new Promise((r) => setTimeout(r, 50))
    expect(screen.queryByText(/Trùng giờ/)).not.toBeInTheDocument()
  })

  it('deadlineHidesRepeat', async () => {
    mockApi()
    renderSheet()
    await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
    expect(screen.getByRole('group', { name: 'Lặp lại hằng tuần' })).toBeInTheDocument()
    await userEvent.click(screen.getByLabelText('Đây là deadline'))
    expect(screen.queryByRole('group', { name: 'Lặp lại hằng tuần' })).not.toBeInTheDocument()
  })

  it('editSeriesShowsWeekdaysPrefilled', () => {
    mockApi()
    renderSheet({ item: item({ taskId: null, seriesId: 5, occurrenceDate: '2026-12-07', date: '2026-12-07', repeatWeekdays: [1, 3, 5] }) })
    const repeat = screen.getByRole('group', { name: 'Lặp lại hằng tuần' })
    const pressed = within(repeat).getAllByRole('button').filter((b) => b.getAttribute('aria-pressed') === 'true')
    expect(pressed.map((b) => b.textContent)).toEqual(['T2', 'T4', 'T6'])
  })

  it('sửa việc một lần thì không có hàng chọn thứ', () => {
    mockApi()
    renderSheet({ item: item({ taskId: 3 }) })
    expect(screen.queryByRole('group', { name: 'Lặp lại hằng tuần' })).not.toBeInTheDocument()
  })

  it('sửa việc một lần chỉ gửi trường đã đổi', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet({ item: item({ taskId: 3, title: 'Soạn giáo án', note: 'cũ' }) })
    setField('Ghi chú', 'mới')
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(calls(fetchMock)).toContainEqual({ url: '/api/tasks/3', method: 'PATCH', body: { note: 'mới' } })
  })

  it('xóa giờ bắt đầu thì xóa luôn giờ kết thúc', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet({ item: item({ taskId: 5, startTime: '14:00', endTime: '15:00', remindMinutes: 30 }) })
    setField('Bắt đầu', '')
    expect(screen.getByLabelText('Kết thúc')).toHaveValue('')
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(calls(fetchMock)).toContainEqual({ url: '/api/tasks/5', method: 'PATCH', body: { startTime: null, endTime: null } })
  })

  describe('ngày của màn đổi khi form đang mở (app hiện lại hôm sau)', () => {
    function renderWithDate(date: string, extra: Partial<Parameters<typeof TaskSheet>[0]> = {}) {
      const onSaved = vi.fn()
      const props = { open: true, labels: LABELS, onSaved, onClose: vi.fn(), inputRef: createRef<HTMLInputElement>(), ...extra }
      const view = render(<TaskSheet {...props} date={date} />)
      return { onSaved, moveTo: (d: string) => view.rerender(<TaskSheet {...props} date={d} />) }
    }

    it('việc mới, chưa tự chọn ngày: ngày theo hôm nay mới, giữ chữ đang gõ', async () => {
      const fetchMock = mockApi()
      const { onSaved, moveTo } = renderWithDate('2026-12-08')
      setField('Tên việc', 'Soạn bài')
      moveTo('2026-12-09')
      expect(screen.getByLabelText('Tên việc')).toHaveValue('Soạn bài')
      await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
      expect(screen.getByLabelText('Ngày')).toHaveValue('2026-12-09')
      await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
      await waitFor(() => expect(onSaved).toHaveBeenCalled())
      expect(calls(fetchMock)).toContainEqual({ url: '/api/tasks', method: 'POST', body: { title: 'Soạn bài', date: '2026-12-09' } })
    })

    it('việc mới, đã tự chọn ngày: giữ ngày đã chọn', async () => {
      const fetchMock = mockApi()
      const { onSaved, moveTo } = renderWithDate('2026-12-08')
      setField('Tên việc', 'Họp phụ huynh')
      await userEvent.click(screen.getByRole('button', { name: 'Thêm chi tiết' }))
      setField('Ngày', '2026-12-20')
      moveTo('2026-12-09')
      expect(screen.getByLabelText('Ngày')).toHaveValue('2026-12-20')
      await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
      await waitFor(() => expect(onSaved).toHaveBeenCalled())
      expect(calls(fetchMock)).toContainEqual({ url: '/api/tasks', method: 'POST', body: { title: 'Họp phụ huynh', date: '2026-12-20' } })
    })

    it('đang sửa việc cũ: giữ nguyên ngày của việc', async () => {
      const fetchMock = mockApi()
      const { onSaved, moveTo } = renderWithDate('2026-12-08', { item: item({ taskId: 7, title: 'Cũ', date: '2026-12-08' }) })
      setField('Tên việc', 'Cũ đã sửa')
      moveTo('2026-12-09')
      expect(screen.getByLabelText('Ngày')).toHaveValue('2026-12-08')
      await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
      await waitFor(() => expect(onSaved).toHaveBeenCalled())
      expect(calls(fetchMock)).toContainEqual({ url: '/api/tasks/7', method: 'PATCH', body: { title: 'Cũ đã sửa' } })
    })
  })
})
