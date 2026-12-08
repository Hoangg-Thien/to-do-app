import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { enablePush } from './enablePush'

const IPHONE_UA = 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1'
const KEY = 'BEl62iUYgUivxIkv69yViEuiBIa-Ib9-SkvMeAtA3LFgDzkrxZJjSgSnfckjBJuBkr3qBUYIHBQFLXYp5Nksh8U'

function setup({ ua = IPHONE_UA, standalone = true as boolean | undefined, permission = 'granted' as NotificationPermission, supported = true } = {}) {
  vi.stubGlobal('navigator', { userAgent: ua, standalone, maxTouchPoints: 5, ...(supported ? { serviceWorker: { ready: Promise.resolve(registration) } } : {}) })
  const requestPermission = vi.fn(async () => permission)
  if (supported) {
    vi.stubGlobal('Notification', { requestPermission })
    vi.stubGlobal('PushManager', function PushManager() {})
  }
  return { requestPermission }
}

const subscription = { toJSON: () => ({ endpoint: 'https://web.push.apple.com/abc', keys: { p256dh: 'p', auth: 'a' } }) }
const subscribe = vi.fn(async (_opts: PushSubscriptionOptionsInit) => subscription)
const registration = { pushManager: { subscribe } }

let fetchMock: ReturnType<typeof vi.fn>
beforeEach(() => {
  subscribe.mockClear()
  fetchMock = vi.fn(async (input: RequestInfo | URL) =>
    String(input) === '/api/push/public-key' ? Response.json({ publicKey: KEY }) : new Response(null, { status: 204 }))
  vi.stubGlobal('fetch', fetchMock)
})
afterEach(() => vi.unstubAllGlobals())

describe('enablePush', () => {
  it('iPhone chưa thêm vào màn hình chính thì cần cài, không xin quyền', async () => {
    const { requestPermission } = setup({ standalone: false })
    expect(await enablePush()).toBe('need-install')
    expect(requestPermission).not.toHaveBeenCalled()
  })

  it('người dùng từ chối quyền thì trả denied, không đăng ký', async () => {
    setup({ permission: 'denied' })
    expect(await enablePush()).toBe('denied')
    expect(subscribe).not.toHaveBeenCalled()
    expect(fetchMock).not.toHaveBeenCalledWith('/api/push/subscribe', expect.anything())
  })

  it('được phép thì subscribe với khóa công khai rồi POST lên server', async () => {
    setup()
    expect(await enablePush()).toBe('enabled')
    const opts = subscribe.mock.calls[0][0]
    expect(opts.userVisibleOnly).toBe(true)
    const key = opts.applicationServerKey as Uint8Array
    expect(key).toBeInstanceOf(Uint8Array)
    expect(key.length).toBe(65) // khóa P-256 dạng chưa nén
    expect(key[0]).toBe(4)
    expect(fetchMock).toHaveBeenCalledWith('/api/push/subscribe', expect.objectContaining({
      method: 'POST', body: JSON.stringify(subscription.toJSON()),
    }))
  })

  it('xin quyền trước mọi lệnh chờ khác (iOS chỉ cho xin quyền ngay trong lúc bấm)', async () => {
    const { requestPermission } = setup()
    const p = enablePush()
    expect(requestPermission).toHaveBeenCalled() // gọi đồng bộ, trước khi tải khóa công khai
    await p
  })

  it('máy tính (không phải iOS) không cần cài ra màn hình chính', async () => {
    setup({ ua: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/130', standalone: undefined })
    expect(await enablePush()).toBe('enabled')
  })

  it('trình duyệt không hỗ trợ push thì trả unsupported', async () => {
    setup({ ua: 'Mozilla/5.0 (Windows NT 10.0) Firefox/1', standalone: undefined, supported: false })
    expect(await enablePush()).toBe('unsupported')
  })
})
