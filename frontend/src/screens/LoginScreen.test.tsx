import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import LoginScreen from './LoginScreen'

function mockFetch(status: number) {
  return vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(null, { status }))
}

async function submit(user = userEvent.setup()) {
  await user.type(screen.getByLabelText('Tên đăng nhập'), 'co')
  await user.type(screen.getByLabelText('Mật khẩu'), 'matkhau')
  await user.click(screen.getByRole('button', { name: 'Đăng nhập' }))
}

describe('LoginScreen', () => {
  it('đăng nhập đúng thì gọi onLoggedIn', async () => {
    const fetchMock = mockFetch(204)
    const onLoggedIn = vi.fn()
    render(<LoginScreen onLoggedIn={onLoggedIn} />)
    await submit()
    expect(fetchMock).toHaveBeenCalledWith('/api/auth/login', expect.objectContaining({ method: 'POST' }))
    expect(JSON.parse(fetchMock.mock.calls[0][1]!.body as string)).toEqual({ username: 'co', password: 'matkhau' })
    expect(onLoggedIn).toHaveBeenCalled()
  })

  it('sai mật khẩu thì báo lỗi', async () => {
    mockFetch(401)
    const onLoggedIn = vi.fn()
    render(<LoginScreen onLoggedIn={onLoggedIn} />)
    await submit()
    expect(await screen.findByRole('alert')).toHaveTextContent('Sai tên đăng nhập hoặc mật khẩu')
    expect(onLoggedIn).not.toHaveBeenCalled()
  })

  it('bị khóa thì báo thử lại sau 15 phút', async () => {
    mockFetch(429)
    render(<LoginScreen onLoggedIn={vi.fn()} />)
    await submit()
    expect(await screen.findByRole('alert')).toHaveTextContent('Thử lại sau 15 phút')
  })

  it('ô nhập đúng kiểu để iPhone tự điền mật khẩu', () => {
    render(<LoginScreen onLoggedIn={vi.fn()} />)
    expect(screen.getByLabelText('Mật khẩu')).toHaveAttribute('type', 'password')
    expect(screen.getByLabelText('Tên đăng nhập')).toHaveAttribute('autocomplete', 'username')
  })
})
