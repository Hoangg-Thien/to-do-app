import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createRef } from 'react'
import { describe, expect, it, vi } from 'vitest'
import type { Item } from '../api/types'
import { useAskScope } from '../lib/useAskScope'
import TaskSheet from './TaskSheet'

function item(p: Partial<Item>): Item {
  return {
    taskId: null, seriesId: 5, occurrenceDate: '2026-12-09', repeatWeekdays: [1, 3, 5], date: '2026-12-09', title: 'Dạy thêm',
    startTime: '17:30', endTime: null, labelId: null, isDeadline: false, remindMinutes: 30, note: null, done: false, ...p,
  }
}

function mockApi() {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    if (String(input).startsWith('/api/days/')) return Response.json({ date: '2026-12-09', items: [], note: '' })
    if (init?.method === 'DELETE') return new Response(null, { status: 204 })
    return Response.json(item({}))
  })
}

const writes = (f: ReturnType<typeof mockApi>) => f.mock.calls
  .filter(([, init]) => init?.method && init.method !== 'GET')
  .map(([u, init]) => ({ url: String(u), method: init!.method, body: init!.body ? JSON.parse(init!.body as string) : undefined }))

function Harness({ it, onSaved }: { it: Item; onSaved: () => void }) {
  const [askScope, dialog] = useAskScope()
  return (
    <>
      <TaskSheet open date={it.date} item={it} labels={[]} inputRef={createRef()} onSaved={onSaved} onClose={vi.fn()} askScope={askScope} />
      {dialog}
    </>
  )
}

function renderSheet(it: Item) {
  const onSaved = vi.fn()
  render(<Harness it={it} onSaved={onSaved} />)
  return { onSaved }
}

const setField = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } })
const repeatChip = (name: string) => within(screen.getByRole('group', { name: 'Lặp lại hằng tuần' })).getByRole('button', { name })

describe('Sửa buổi lặp: hỏi phạm vi', () => {
  it('hỏi phạm vi, gọi theo ngày gốc kể cả khi buổi đã dời', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet(item({ date: '2026-12-10', occurrenceDate: '2026-12-09' }))
    setField('Ghi chú', 'phòng 2')
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    const dialog = await screen.findByRole('dialog', { name: 'Áp dụng thay đổi cho' })
    await userEvent.click(within(dialog).getByRole('button', { name: 'Chỉ lần này' }))
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(writes(fetchMock)).toEqual([{ url: '/api/series/5/occurrences/2026-12-09?scope=THIS', method: 'PATCH', body: { note: 'phòng 2' } }])
  })

  it('chọn Từ giờ về sau', async () => {
    const fetchMock = mockApi()
    renderSheet(item({}))
    setField('Bắt đầu', '18:00')
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Từ giờ về sau' }))
    await waitFor(() => expect(writes(fetchMock)[0]?.url).toBe('/api/series/5/occurrences/2026-12-09?scope=FOLLOWING'))
  })

  it('bấm Hủy thì không gọi gì và sheet vẫn mở', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet(item({}))
    setField('Ghi chú', 'x')
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await userEvent.click(await screen.findByRole('button', { name: 'Hủy' }))
    expect(screen.queryByRole('dialog', { name: 'Áp dụng thay đổi cho' })).not.toBeInTheDocument()
    expect(writes(fetchMock)).toEqual([])
    expect(onSaved).not.toHaveBeenCalled()
  })

  it('đổi ngày thì dùng THIS mà không hỏi, có ghi chú nhỏ', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet(item({}))
    setField('Ngày', '2026-12-10')
    setField('Ghi chú', 'dời vì họp')
    expect(screen.getByText('Đổi ngày chỉ áp dụng cho buổi này')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(screen.queryByRole('dialog', { name: 'Áp dụng thay đổi cho' })).not.toBeInTheDocument()
    expect(writes(fetchMock)).toEqual([{
      url: '/api/series/5/occurrences/2026-12-09?scope=THIS', method: 'PATCH', body: { date: '2026-12-10', note: 'dời vì họp' },
    }])
  })

  it('changeWeekdaysUsesFollowing', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet(item({}))
    for (const d of ['T2', 'T4', 'T6', 'T3', 'T5']) await userEvent.click(repeatChip(d))
    expect(screen.getByText('Đổi thứ lặp áp dụng từ buổi này về sau')).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(writes(fetchMock)).toEqual([{
      url: '/api/series/5/occurrences/2026-12-09?scope=FOLLOWING', method: 'PATCH', body: { repeatWeekdays: [2, 4] },
    }])
  })

  it('dateAndWeekdaysTogetherBlocked', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet(item({}))
    setField('Ngày', '2026-12-10')
    await userEvent.click(repeatChip('T3'))
    await userEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Đổi ngày và đổi thứ lặp cần lưu riêng từng lần')
    expect(writes(fetchMock)).toEqual([])
    expect(onSaved).not.toHaveBeenCalled()
  })

  it('xóa buổi lặp cũng hỏi phạm vi', async () => {
    const fetchMock = mockApi()
    const { onSaved } = renderSheet(item({ date: '2026-12-10' }))
    await userEvent.click(screen.getByRole('button', { name: 'Xóa' }))
    const dialog = await screen.findByRole('dialog', { name: 'Xóa buổi này hay cả chuỗi?' })
    await userEvent.click(within(dialog).getByRole('button', { name: 'Từ giờ về sau' }))
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(writes(fetchMock)).toEqual([{ url: '/api/series/5/occurrences/2026-12-09?scope=FOLLOWING', method: 'DELETE', body: undefined }])
  })

  it('xóa việc một lần thì hỏi xác nhận rồi DELETE /tasks', async () => {
    const fetchMock = mockApi()
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    const { onSaved } = renderSheet(item({ taskId: 3, seriesId: null, occurrenceDate: null, repeatWeekdays: null }))
    await userEvent.click(screen.getByRole('button', { name: 'Xóa' }))
    await waitFor(() => expect(onSaved).toHaveBeenCalled())
    expect(writes(fetchMock)).toEqual([{ url: '/api/tasks/3', method: 'DELETE', body: undefined }])
  })
})
