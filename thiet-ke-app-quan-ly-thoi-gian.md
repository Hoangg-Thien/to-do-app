# App quản lý thời gian: bản mô tả để triển khai

Ngày: 08/12/2026. Trạng thái: **đã chốt các điểm triển khai**, còn vài câu chờ người dùng chính góp ý.

## 0. Dành cho AI nhận việc

- Trả lời bằng tiếng Việt.
- Người làm là sinh viên IT năm 3, định hướng Backend Java / Full-stack, dùng Linux.
- Chưa có dòng code nào. Hãy đọc hết file, hỏi những chỗ chưa rõ, rồi lập kế hoạch từng bước và chờ duyệt trước khi code.
- Không tự thêm tính năng ngoài mục 3, 4, 5.
- Máy của người dùng chính chạy iOS 17, đủ để nhận thông báo từ PWA.

## 1. Bối cảnh và mục đích

Người dùng chính là người yêu của người làm, một giáo viên tiểu học. Cô đang cùng lúc lo việc trường (có deadline hội khoa), dạy thêm và làm ở tiệm sách. Hiện ghi bằng Ghi chú trên iPhone, nhiều việc quá nên không nhớ hết.

App cần giúp: quản lý thời gian, không quên việc, và biết mỗi ngày làm gì.

**Cần đạt**
- App riêng, có biểu tượng trên màn hình iPhone.
- Gộp lịch, việc cần làm và ghi chú theo ngày.
- Không mất phí.

**Chưa làm ở bản đầu:** chia sẻ với người khác, đồng bộ Google Calendar, dùng khi mất mạng, AI.

**Coi là thất bại nếu:** thêm một việc còn lâu hơn gõ vào Ghi chú, hoặc nhắc trễ hay không nhắc.

## 2. Cách làm đã chọn

| Cách | Được | Mất | Kết quả |
|---|---|---|---|
| Lịch và Lời nhắc của iPhone | Có ngay, không cần code | Không phải app riêng | Không chọn |
| Web app cài ra màn hình chính (PWA) | App riêng, không cần Mac hay App Store | Tự lo server và thông báo đẩy | **Đã chọn** |
| App iOS thật | Mượt nhất | Thường cần Mac, cài lâu dài tốn phí | Không chọn |

## 3. Tính năng bản đầu

### 3.1 Màn hình Hôm nay
Gồm: việc chưa xong từ trước (ở đầu), deadline sắp tới, lịch theo giờ, việc cần làm, ghi chú trong ngày, nút thêm nhanh.

Phác thảo (dữ liệu ví dụ):

```
Thứ Ba, 8/12
⚠ Bài hội khoa: còn 3 ngày
──────────────
07:00  Dạy ở trường
17:30  Dạy thêm       🔔
19:30  Tiệm sách      🔔
──────────────
☐ Soạn giáo án
📝 Ghi chú hôm nay...
[ + Thêm nhanh ]
```

### 3.2 Thêm việc
- Bấm +, gõ tên, bấm lưu là xong.
- Chỉ bắt buộc tên. Ngày mặc định là hôm nay.
- Tùy chọn: giờ bắt đầu, giờ kết thúc, nhãn, lặp lại, mức nhắc, ghi chú, ô "Đây là deadline".
- Deadline không phải loại việc riêng, chỉ là việc thường được đánh dấu.

### 3.3 Nhãn màu
Có sẵn: Trường, Dạy thêm, Tiệm sách. Người dùng tự thêm, đổi tên, đổi màu nhãn khác được.

### 3.4 Lặp hằng tuần
- Dùng cho lịch cố định.
- Khi sửa, app hỏi: "Chỉ lần này" hay "Từ giờ về sau".

### 3.5 Việc chưa xong
Việc một lần và deadline chưa xong được gom ở đầu màn hình Hôm nay cho tới khi xong hoặc xóa. Việc lặp đã qua (buổi dạy, ca làm) không đưa vào đây. Có nút "Xong" và "Dời" (hôm nay, ngày mai hoặc ngày khác).

### 3.6 Cảnh báo trùng lịch
Báo ngay lúc nhập nếu hai việc đè giờ nhau. Giờ kết thúc không bắt buộc; nếu thiếu thì tạm coi việc kéo dài 1 tiếng, chỉ để xét trùng. Chỉ cảnh báo, vẫn cho lưu.

### 3.7 Xem tuần
Để biết ngày nào đã kín.

### 3.8 Ghi chú
Mỗi ngày có một ghi chú chung. Mỗi việc có thêm ô ghi chú tùy chọn.

### 3.9 Ngôn ngữ
Giao diện và thông báo toàn tiếng Việt.

## 4. Nhắc việc

- Việc có giờ: mặc định báo trước 30 phút, chọn được mức khác cho từng việc (15 phút, 1 tiếng...).
- Deadline: báo trước 3 ngày và 1 ngày.
- Việc không có giờ: không báo riêng, chỉ nằm trong tóm tắt sáng.
- Mỗi sáng: tóm tắt hôm nay, kèm các nhắc deadline. Mặc định 6:30, đổi được trong cài đặt.
- Giờ tính theo Việt Nam (`Asia/Ho_Chi_Minh`).
- iPhone cần iOS 16.4 trở lên (máy người dùng: iOS 17), thêm app ra màn hình chính và cho phép thông báo.

## 5. Đăng nhập và sao lưu

- Một tài khoản duy nhất. Đăng nhập một lần lúc cài, sau đó mở là vào thẳng.
- Database tự sao lưu mỗi đêm, chép một bản ra ngoài máy ảo.

## 6. Công nghệ và hosting

- Giao diện: React, TypeScript, PWA.
- Backend: Spring Boot, PostgreSQL.
- Chạy trên gói free Sandbox của Northflank (chạy liên tục, không ngủ): một service Spring Boot trả cả API lẫn giao diện, một PostgreSQL addon, một cron job sao lưu. Ban đầu chọn máy ảo Oracle Cloud Always Free; 13/12/2026 đổi sang Northflank vì Oracle không tạo được máy free (cả ARM lẫn AMD micro) và Google Cloud đòi trả trước 800.000đ.
- HTTPS bằng tên miền phụ miễn phí (ví dụ DuckDNS).
- Phát triển trên máy cá nhân trước. Cần đưa lên mạng khi thử thông báo trên iPhone.
- Không thêm hạ tầng (Redis, Kafka...) khi chưa có vấn đề cụ thể cần giải quyết.

Thư viện, cấu trúc code và giao diện chi tiết do người triển khai đề xuất.

## 7. Còn chờ người dùng chính

- Có thiếu việc gì hay phải nhớ không? (tạm thời: không thêm)
- Báo trước 30 phút và tóm tắt lúc 6:30 có hợp không? (tạm giữ, đều đổi được)
- Sau 1-2 tuần dùng thử: có nhập việc đều không, khúc nào thấy phiền?
