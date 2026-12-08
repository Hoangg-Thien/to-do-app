import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi, type MockInstance } from 'vitest'
import type { Label } from '../api/types'
import SettingsScreen from './SettingsScreen'
import { enablePush } from '../push/enablePush'

vi.mock('../push/enablePush', () => ({ enablePush: vi.fn() }))

const LABELS: Label[] = [
  { id: 1, name: 'Trường', color: '#2563EB' },
  { id: 2, name: 'Dạy thêm', color: '#16A34A' },
]

let fetchMock: MockInstance<typeof fetch>
beforeEach(() => {
  fetchMock = vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const url = String(input)
    if (url === '/api/settings' && !init?.method) return Response.json({ morningTime: '06:30' })
    if (url === '/api/settings') return Response.json(JSON.parse(init!.body as string))
    if (init?.method === 'DELETE' || url === '/api/auth/logout') return new Response(null, { status: 204 })
    return Response.json({ id: 9, name: 'x', color: '#2563EB' })
  })
})

const writes = () => fetchMock.mock.calls
  .filter(([, init]) => init?.method)
  .map(([u, init]) => ({ url: String(u), method: init!.method, body: init!.body ? JSON.parse(init!.body as string) : undefined }))

function setup() {
  const onLabelsChanged = vi.fn()
  const onLoggedOut = vi.fn()
  render(<SettingsScreen labels={LABELS} onLabelsChanged={onLabelsChanged} onLoggedOut={onLoggedOut} />)
  return { onLabelsChanged, onLoggedOut }
}

describe('SettingsScreen: nhãn', () => {
  it('liệt kê nhãn', () => {
    setup()
    const list = screen.getByRole('region', { name: 'Nhãn' })
    expect(within(list).getByText('Trường')).toBeInTheDocument()
    expect(within(list).getByText('Dạy thêm')).toBeInTheDocument()
  })

  it('thêm nhãn với tên và một màu trong bảng 8 màu', async () => {
    const { onLabelsChanged } = setup()
    await userEvent.click(screen.getByRole('button', { name: 'Thêm nhãn' }))
    await userEvent.type(screen.getByLabelText('Tên nhãn'), 'Gia đình')
    const palette = screen.getByRole('group', { name: 'Màu' })
    expect(within(palette).getAllByRole('button')).toHaveLength(8)
    await userEvent.click(within(palette).getByRole('button', { name: 'Hồng' }))
    await userEvent.click(screen.getByRole('button', { name: 'Lưu nhãn' }))
    await waitFor(() => expect(onLabelsChanged).toHaveBeenCalled())
    expect(writes()).toEqual([{ url: '/api/labels', method: 'POST', body: { name: 'Gia đình', color: '#DB2777' } }])
  })

  it('đổi tên và đổi màu', async () => {
    const { onLabelsChanged } = setup()
    await userEvent.click(screen.getByRole('button', { name: 'Sửa nhãn Trường' }))
    const name = screen.getByLabelText('Tên nhãn')
    expect(name).toHaveValue('Trường')
    await userEvent.clear(name)
    await userEvent.type(name, 'Trường TH')
    await userEvent.click(within(screen.getByRole('group', { name: 'Màu' })).getByRole('button', { name: 'Tím' }))
    await userEvent.click(screen.getByRole('button', { name: 'Lưu nhãn' }))
    await waitFor(() => expect(onLabelsChanged).toHaveBeenCalled())
    expect(writes()).toEqual([{ url: '/api/labels/1', method: 'PATCH', body: { name: 'Trường TH', color: '#7C3AED' } }])
  })

  it('xóa nhãn có hỏi xác nhận', async () => {
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(true)
    const { onLabelsChanged } = setup()
    await userEvent.click(screen.getByRole('button', { name: 'Sửa nhãn Trường' }))
    await userEvent.click(screen.getByRole('button', { name: 'Xóa nhãn' }))
    expect(confirm).toHaveBeenCalledWith('Xóa nhãn “Trường”? Các việc đang gắn nhãn này sẽ không còn nhãn.')
    await waitFor(() => expect(onLabelsChanged).toHaveBeenCalled())
    expect(writes()).toEqual([{ url: '/api/labels/1', method: 'DELETE', body: undefined }])
  })

  it('không xác nhận thì không xóa', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false)
    setup()
    await userEvent.click(screen.getByRole('button', { name: 'Sửa nhãn Trường' }))
    await userEvent.click(screen.getByRole('button', { name: 'Xóa nhãn' }))
    expect(writes()).toEqual([])
  })
})

describe('SettingsScreen: tóm tắt sáng và đăng xuất', () => {
  it('hiện giờ đã lưu, đổi giờ thì PUT', async () => {
    setup()
    const input = screen.getByLabelText('Giờ gửi tóm tắt buổi sáng')
    await waitFor(() => expect(input).toHaveValue('06:30'))
    fireEvent.change(input, { target: { value: '07:15' } })
    await waitFor(() => expect(writes()).toEqual([{ url: '/api/settings', method: 'PUT', body: { morningTime: '07:15' } }]))
    expect(await screen.findByText('Đã lưu')).toBeInTheDocument()
  })

  it('đăng xuất', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    const { onLoggedOut } = setup()
    await userEvent.click(screen.getByRole('button', { name: 'Đăng xuất' }))
    await waitFor(() => expect(onLoggedOut).toHaveBeenCalled())
    expect(writes()).toEqual([{ url: '/api/auth/logout', method: 'POST', body: undefined }])
  })

  it('tải giờ lỗi thì báo lỗi tải, không báo lỗi lưu', async () => {
    fetchMock.mockImplementation(async () => new Response(null, { status: 500 }))
    setup()
    expect(await screen.findByText('Không tải được giờ đã lưu.')).toBeInTheDocument()
    expect(screen.queryByText(/Không lưu được/)).not.toBeInTheDocument()
  })

  it('lưu giờ lỗi thì báo lỗi lưu', async () => {
    fetchMock.mockImplementation(async (_u, init) =>
      init?.method === 'PUT' ? new Response(null, { status: 500 }) : Response.json({ morningTime: '06:30' }))
    setup()
    const input = screen.getByLabelText('Giờ gửi tóm tắt buổi sáng')
    await waitFor(() => expect(input).toHaveValue('06:30'))
    fireEvent.change(input, { target: { value: '07:15' } })
    expect(await screen.findByText('Không lưu được, thử lại sau.')).toBeInTheDocument()
  })

  it('phản hồi tải đến muộn không ghi đè giờ vừa chọn', async () => {
    let answerGet: (r: Response) => void = () => {}
    fetchMock.mockImplementation((_u, init) => init?.method === 'PUT'
      ? Promise.resolve(Response.json({ morningTime: '07:15' }))
      : new Promise<Response>((resolve) => { answerGet = resolve }))
    setup()
    const input = screen.getByLabelText('Giờ gửi tóm tắt buổi sáng')
    fireEvent.change(input, { target: { value: '07:15' } })
    expect(await screen.findByText('Đã lưu')).toBeInTheDocument()
    answerGet(Response.json({ morningTime: '06:30' }))
    await new Promise((r) => setTimeout(r, 20))
    expect(input).toHaveValue('07:15')
  })

  it('đăng xuất lỗi thì không coi là đã đăng xuất', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    fetchMock.mockImplementation(async (u) =>
      String(u) === '/api/auth/logout' ? Promise.reject(new TypeError('Failed to fetch')) : Response.json({ morningTime: '06:30' }))
    const { onLoggedOut } = setup()
    await userEvent.click(screen.getByRole('button', { name: 'Đăng xuất' }))
    expect(await screen.findByText('Chưa đăng xuất được. Thử lại sau.')).toBeInTheDocument()
    expect(onLoggedOut).not.toHaveBeenCalled()
  })

  it('bật thông báo trên iPhone chưa cài app thì hướng dẫn thêm vào màn hình chính', async () => {
    vi.mocked(enablePush).mockResolvedValue('need-install')
    setup()
    await userEvent.click(screen.getByRole('button', { name: 'Bật thông báo' }))
    expect(await screen.findByText(/Chia sẻ → Thêm vào MH chính/)).toBeInTheDocument()
  })

  it('bật thông báo thành công thì báo đã bật', async () => {
    vi.mocked(enablePush).mockResolvedValue('enabled')
    setup()
    await userEvent.click(screen.getByRole('button', { name: 'Bật thông báo' }))
    expect(await screen.findByText(/Đã bật thông báo trên máy này/)).toBeInTheDocument()
  })

  it('từ chối quyền thì chỉ cách mở lại trong Cài đặt iPhone', async () => {
    vi.mocked(enablePush).mockResolvedValue('denied')
    setup()
    await userEvent.click(screen.getByRole('button', { name: 'Bật thông báo' }))
    expect(await screen.findByText(/Cài đặt iPhone → Thông báo → Hôm nay/)).toBeInTheDocument()
  })
})
