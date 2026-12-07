import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { Item } from '../api/types'
import OverdueSection from './OverdueSection'

function item(p: Partial<Item>): Item {
  return {
    taskId: 3, seriesId: null, occurrenceDate: null, repeatWeekdays: null, date: '2026-12-05', title: 'Nộp sổ điểm',
    startTime: null, endTime: null, labelId: null, isDeadline: false, remindMinutes: null, note: null, done: false, ...p,
  }
}

function setup() {
  const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(Response.json(item({})))
  const onChanged = vi.fn()
  render(<OverdueSection items={[item({}), item({ taskId: 4, title: 'Bài hội khoa', isDeadline: true })]} today="2026-12-08"
    labels={[]} onChanged={onChanged} onOpen={vi.fn()} />)
  const patches = () => fetchMock.mock.calls.map(([u, init]) => ({ url: String(u), body: JSON.parse(init!.body as string) }))
  return { onChanged, patches }
}

const row = (title: string) => screen.getByText(title).closest('li')!

describe('OverdueSection', () => {
  it('mỗi dòng có Xong và Dời, kèm ngày cũ', () => {
    setup()
    expect(screen.getByRole('region', { name: 'Việc chưa xong' })).toBeInTheDocument()
    for (const t of ['Nộp sổ điểm', 'Bài hội khoa']) {
      expect(within(row(t)).getByRole('button', { name: 'Xong' })).toBeInTheDocument()
      expect(within(row(t)).getByRole('button', { name: 'Dời' })).toBeInTheDocument()
    }
    expect(within(row('Nộp sổ điểm')).getByText('Thứ Bảy, 5/12')).toBeInTheDocument()
  })

  it('Dời → Ngày mai', async () => {
    const { onChanged, patches } = setup()
    await userEvent.click(within(row('Nộp sổ điểm')).getByRole('button', { name: 'Dời' }))
    const menu = screen.getByRole('dialog', { name: 'Dời “Nộp sổ điểm” sang' })
    expect(within(menu).getByRole('button', { name: 'Hôm nay' })).toBeInTheDocument()
    expect(within(menu).getByRole('button', { name: 'Chọn ngày…' })).toBeInTheDocument()
    await userEvent.click(within(menu).getByRole('button', { name: 'Ngày mai' }))
    await waitFor(() => expect(onChanged).toHaveBeenCalled())
    expect(patches()).toEqual([{ url: '/api/tasks/3', body: { date: '2026-12-09' } }])
  })

  it('Dời → Hôm nay', async () => {
    const { patches } = setup()
    await userEvent.click(within(row('Bài hội khoa')).getByRole('button', { name: 'Dời' }))
    await userEvent.click(screen.getByRole('button', { name: 'Hôm nay' }))
    await waitFor(() => expect(patches()).toEqual([{ url: '/api/tasks/4', body: { date: '2026-12-08' } }]))
  })

  it('Dời → Chọn ngày…', async () => {
    const { patches } = setup()
    await userEvent.click(within(row('Nộp sổ điểm')).getByRole('button', { name: 'Dời' }))
    await userEvent.click(screen.getByRole('button', { name: 'Chọn ngày…' }))
    fireEvent.change(screen.getByLabelText('Ngày mới'), { target: { value: '2026-12-15' } })
    await userEvent.click(screen.getByRole('button', { name: 'Dời sang ngày này' }))
    await waitFor(() => expect(patches()).toEqual([{ url: '/api/tasks/3', body: { date: '2026-12-15' } }]))
  })

  it('Xong', async () => {
    const { onChanged, patches } = setup()
    await userEvent.click(within(row('Nộp sổ điểm')).getByRole('button', { name: 'Xong' }))
    await waitFor(() => expect(onChanged).toHaveBeenCalled())
    expect(patches()).toEqual([{ url: '/api/tasks/3', body: { done: true } }])
  })
})
