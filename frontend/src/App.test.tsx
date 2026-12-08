import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import { todayVN } from './lib/dates'

function mockApi(meStatus: number) {
  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
    const url = String(input)
    if (url === '/api/auth/me') return new Response(null, { status: meStatus })
    if (url === '/api/labels') return Response.json([])
    if (url === '/api/today') return Response.json({ date: '2026-12-08', overdue: [], deadlines: [], items: [], note: '' })
    return new Response(null, { status: 404 })
  })
}

describe('App', () => {
  it('chưa đăng nhập thì hiện màn đăng nhập', async () => {
    mockApi(401)
    render(<App />)
    expect(await screen.findByRole('button', { name: 'Đăng nhập' })).toBeInTheDocument()
  })

  it('đã đăng nhập thì hiện thanh tab với Hôm nay đang chọn', async () => {
    mockApi(204)
    render(<App />)
    const tab = await screen.findByRole('button', { name: 'Hôm nay' })
    expect(tab).toHaveAttribute('aria-current', 'page')
    expect(screen.getByRole('button', { name: 'Tuần' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Cài đặt' })).toBeInTheDocument()
  })

  it('API trả 401 giữa chừng thì quay về màn đăng nhập', async () => {
    mockApi(204)
    render(<App />)
    await screen.findByRole('button', { name: 'Tuần' })
    act(() => { window.dispatchEvent(new Event('unauthorized')) })
    expect(await screen.findByRole('button', { name: 'Đăng nhập' })).toBeInTheDocument()
  })
})

describe('App: mở lại app sau khi chạy nền', () => {
  let visibility: DocumentVisibilityState = 'visible'
  Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => visibility })

  function comeBack(at: string) {
    vi.setSystemTime(new Date(at))
    visibility = 'visible'
    act(() => { document.dispatchEvent(new Event('visibilitychange')) })
  }

  function mockDays() {
    return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = String(input)
      if (url === '/api/auth/me') return new Response(null, { status: 204 })
      if (url === '/api/labels') return Response.json([])
      // Server tính "hôm nay" theo đồng hồ; giả lập bằng đồng hồ đang bị đặt giờ
      if (url === '/api/today') return Response.json({ date: todayVN(), overdue: [], deadlines: [], items: [], note: `ghi chú ${todayVN()}` })
      if (init?.method === 'PUT') return new Response(null, { status: 204 })
      if (init?.method === 'POST') return Response.json({})
      return new Response(null, { status: 404 })
    })
  }

  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2026-12-08T22:00:00+07:00'))
  })
  afterEach(() => vi.useRealTimers())

  const todayCalls = (f: ReturnType<typeof mockDays>) => f.mock.calls.filter(([u]) => String(u) === '/api/today').length

  it('sang ngày mới thì đổi tiêu đề và tải lại', async () => {
    const fetchMock = mockDays()
    render(<App />)
    expect(await screen.findByRole('heading', { name: 'Thứ Ba, 8/12' })).toBeInTheDocument()
    comeBack('2026-12-09T07:00:00+07:00')
    expect(await screen.findByRole('heading', { name: 'Thứ Tư, 9/12' })).toBeInTheDocument()
    expect(await screen.findByDisplayValue('ghi chú 2026-12-09')).toBeInTheDocument()
    expect(todayCalls(fetchMock)).toBe(2)
  })

  it('cùng ngày thì vẫn tải lại dữ liệu', async () => {
    const fetchMock = mockDays()
    render(<App />)
    await screen.findByRole('heading', { name: 'Thứ Ba, 8/12' })
    comeBack('2026-12-08T22:30:00+07:00')
    await waitFor(() => expect(todayCalls(fetchMock)).toBe(2))
  })

  it('không đóng form đang mở, không mất chữ đang gõ trong form và ghi chú', async () => {
    const fetchMock = mockDays()
    render(<App />)
    const note = await screen.findByLabelText('Ghi chú trong ngày')
    fireEvent.change(note, { target: { value: 'ghi chú đang gõ dở' } })
    fireEvent.click(screen.getByRole('button', { name: 'Thêm việc' }))
    fireEvent.change(screen.getByLabelText('Tên việc'), { target: { value: 'Soạn bài' } })

    comeBack('2026-12-08T22:30:00+07:00')
    await waitFor(() => expect(todayCalls(fetchMock)).toBe(2))
    expect(screen.getByRole('dialog', { name: 'Thêm việc' }).closest('.backdrop')).toHaveAttribute('data-open', 'true')
    expect(screen.getByLabelText('Tên việc')).toHaveValue('Soạn bài')
    expect(screen.getByLabelText('Ghi chú trong ngày')).toHaveValue('ghi chú đang gõ dở')

    comeBack('2026-12-09T07:00:00+07:00')
    await screen.findByRole('heading', { name: 'Thứ Tư, 9/12' })
    expect(screen.getByRole('dialog', { name: 'Thêm việc' }).closest('.backdrop')).toHaveAttribute('data-open', 'true')
    expect(screen.getByLabelText('Tên việc')).toHaveValue('Soạn bài')
    // Ghi chú đang gõ của ngày cũ được lưu vào đúng ngày cũ, không bị mất
    await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/days/2026-12-08/note',
      expect.objectContaining({ method: 'PUT', body: JSON.stringify({ content: 'ghi chú đang gõ dở' }) })))
    expect(await screen.findByDisplayValue('ghi chú 2026-12-09')).toBeInTheDocument()
    // Form thêm mới mở từ màn Hôm nay, chưa chọn ngày: lưu vào hôm nay mới
    fireEvent.click(screen.getByRole('button', { name: 'Lưu' }))
    await waitFor(() => expect(fetchMock).toHaveBeenCalledWith('/api/tasks',
      expect.objectContaining({ method: 'POST', body: JSON.stringify({ title: 'Soạn bài', date: '2026-12-09' }) })))
  })
})
