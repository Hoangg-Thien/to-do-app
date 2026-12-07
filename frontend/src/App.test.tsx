import { act, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import App from './App'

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
