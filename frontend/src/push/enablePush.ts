import { api, json } from '../api/client'

export type PushResult = 'enabled' | 'need-install' | 'denied' | 'unsupported'

function isIOS(): boolean {
  const ua = navigator.userAgent
  // iPad đời mới báo là Macintosh nhưng có màn cảm ứng
  return /iPhone|iPad|iPod/.test(ua) || (/Macintosh/.test(ua) && navigator.maxTouchPoints > 1)
}

/** Khóa VAPID dạng base64url → byte (applicationServerKey). */
function base64UrlToBytes(s: string): Uint8Array<ArrayBuffer> {
  const b64 = (s + '='.repeat((4 - (s.length % 4)) % 4)).replace(/-/g, '+').replace(/_/g, '/')
  return Uint8Array.from(atob(b64), (c) => c.charCodeAt(0))
}

/**
 * Bật thông báo cho máy này. Phải gọi ngay trong lúc người dùng bấm nút:
 * iOS chỉ cho xin quyền khi requestPermission được gọi trong cú bấm, trước mọi lệnh await khác.
 * Lỗi mạng/máy chủ thì ném lỗi.
 */
export async function enablePush(): Promise<PushResult> {
  // iOS chỉ có Web Push khi app được mở từ biểu tượng trên màn hình chính
  if (isIOS() && (navigator as Navigator & { standalone?: boolean }).standalone !== true) return 'need-install'
  if (!('serviceWorker' in navigator) || typeof PushManager === 'undefined' || typeof Notification === 'undefined') return 'unsupported'
  const asked = Notification.requestPermission()
  if ((await asked) !== 'granted') return 'denied'
  const { publicKey } = await api<{ publicKey: string }>('/push/public-key')
  const registration = await navigator.serviceWorker.ready
  const subscription = await registration.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: base64UrlToBytes(publicKey) })
  await api('/push/subscribe', json('POST', subscription.toJSON()))
  return 'enabled'
}
