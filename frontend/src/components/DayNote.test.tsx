import { act, fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import DayNote from './DayNote'

function setup() {
  vi.useFakeTimers()
  const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(null, { status: 204 }))
  const view = render(<DayNote date="2026-12-08" initial="Mang sổ điểm" />)
  const puts = () => fetchMock.mock.calls.map(([u, init]) => ({ url: String(u), method: init?.method, body: JSON.parse(init!.body as string) }))
  const type = (v: string) => fireEvent.change(screen.getByLabelText('Ghi chú trong ngày'), { target: { value: v } })
  return { view, puts, type }
}

describe('DayNote', () => {
  it('hiện nội dung đã lưu', () => {
    setup()
    expect(screen.getByLabelText('Ghi chú trong ngày')).toHaveValue('Mang sổ điểm')
  })

  it('ngừng gõ 800ms thì PUT đúng một lần', async () => {
    const { puts, type } = setup()
    type('Mang sổ')
    await act(async () => { vi.advanceTimersByTime(500) })
    type('Mang sổ điểm và bút đỏ')
    await act(async () => { vi.advanceTimersByTime(799) })
    expect(puts()).toEqual([])
    await act(async () => { vi.advanceTimersByTime(1) })
    expect(puts()).toEqual([{ url: '/api/days/2026-12-08/note', method: 'PUT', body: { content: 'Mang sổ điểm và bút đỏ' } }])
  })

  it('rời màn hình khi còn thay đổi chưa lưu thì lưu ngay', () => {
    const { view, puts, type } = setup()
    type('Gọi phụ huynh bé An')
    view.unmount()
    expect(puts()).toEqual([{ url: '/api/days/2026-12-08/note', method: 'PUT', body: { content: 'Gọi phụ huynh bé An' } }])
  })

  it('app chuyển xuống nền (iOS) thì lưu ngay', () => {
    const { puts, type } = setup()
    type('Mua phấn')
    Object.defineProperty(document, 'visibilityState', { value: 'hidden', configurable: true })
    document.dispatchEvent(new Event('visibilitychange'))
    Object.defineProperty(document, 'visibilityState', { value: 'visible', configurable: true })
    expect(puts()).toHaveLength(1)
  })

  it('không đổi gì thì không lưu khi rời màn hình', () => {
    const { view, puts } = setup()
    view.unmount()
    expect(puts()).toEqual([])
  })
})
