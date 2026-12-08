# Triển khai

Phần đầy đủ (máy ảo Oracle, Caddy, sao lưu) viết ở Task 13. Mục này ghi các bước đã có.

## Khóa VAPID cho thông báo đẩy (Web Push)

Server ký mọi thông báo bằng một cặp khóa VAPID. Tạo **một lần** và giữ nguyên: đổi khóa thì mọi máy đã bật thông báo phải bật lại.

```bash
npx web-push generate-vapid-keys
```

Lệnh in ra `Public Key` và `Private Key`. Điền vào `.env` của server:

```
VAPID_PUBLIC_KEY=<Public Key>
VAPID_PRIVATE_KEY=<Private Key>
VAPID_SUBJECT=mailto:<email thật của bạn>
```

- `VAPID_SUBJECT` phải là `mailto:` với email thật. Apple từ chối `localhost` hay email giả.
- `VAPID_PRIVATE_KEY` là bí mật: không commit, không gửi qua chat.
- Thiếu khóa thì app vẫn chạy, nhưng nút "Bật thông báo" báo lỗi và không gửi được nhắc.

Trên máy dev, khóa nằm trong `backend/.env` (đã có trong `.gitignore`).
