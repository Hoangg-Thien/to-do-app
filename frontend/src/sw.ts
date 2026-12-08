/// <reference lib="webworker" />
import { clientsClaim } from 'workbox-core'
import { cleanupOutdatedCaches, precacheAndRoute } from 'workbox-precaching'

declare const self: ServiceWorkerGlobalScope

// Chỉ cache vỏ app (HTML/JS/CSS/icon) để mở nhanh; /api luôn lấy từ máy chủ.
self.skipWaiting()
clientsClaim()
cleanupOutdatedCaches()
precacheAndRoute(self.__WB_MANIFEST)

// Payload từ server: {title, body, url} (PushSender).
self.addEventListener('push', (event) => {
  const data = (event.data?.json() ?? {}) as { title?: string; body?: string; url?: string }
  event.waitUntil(self.registration.showNotification(data.title ?? 'Hôm nay', {
    body: data.body, data: { url: data.url ?? '/' }, lang: 'vi', icon: '/icons/icon-192.png',
  }))
})

// Bấm vào thông báo: đưa cửa sổ app đang mở lên trước (chuyển tới url), chưa mở thì mở mới.
self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = new URL((event.notification.data as { url?: string } | null)?.url ?? '/', self.location.origin).href
  event.waitUntil((async () => {
    const [client] = await self.clients.matchAll({ type: 'window', includeUncontrolled: true })
    if (!client) {
      await self.clients.openWindow(url)
      return
    }
    await client.focus()
    if (client.url !== url) await client.navigate(url).catch(() => {})
  })())
})
