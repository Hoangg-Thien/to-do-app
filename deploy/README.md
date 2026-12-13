# Triển khai "Hôm nay" lên Northflank (gói free Sandbox)

Gói free của Northflank chạy **liên tục, không ngủ**, nên job nhắc việc mỗi phút luôn chạy. Trên đó có ba thứ:

| Thành phần trên Northflank | Là gì | Build từ |
|---|---|---|
| Addon **PostgreSQL** `db` | Database | Northflank lo |
| Service `app` | Spring Boot trả cả API (`/api`) lẫn giao diện; Northflank lo HTTPS | [`/Dockerfile`](../Dockerfile) |
| Cron job `backup` | 02:00 mỗi đêm: `pg_dump` rồi đẩy lên một repo GitHub riêng tư | [`/deploy/backup/Dockerfile`](backup/Dockerfile) |

Northflank build thẳng từ repo GitHub: **push code là tự build và chạy bản mới**. Không cần máy ảo, không cần tên miền: Northflank cấp sẵn địa chỉ `https://...code.run`.

Gói free có 2 service, 2 job, 1 database. Ở đây dùng 1 service, 1 job, 1 database.

> Giao diện Northflank thỉnh thoảng đổi tên nút. Chỗ nào không khớp hướng dẫn thì chụp màn hình lại để hỏi.

---

## 1. Đăng ký

1. Vào <https://northflank.com> → **Sign up** → **Continue with GitHub** (dùng đúng tài khoản GitHub chứa repo `to-do-app`).
2. Chọn tài khoản cá nhân, gói **Sandbox / Free**. Nếu bị hỏi thẻ: dừng lại, hỏi trước khi nhập.
3. Cho Northflank đọc repo: **Account settings → Git → GitHub → Configure / Install**, chọn **Only select repositories**: `to-do-app` (và `hom-nay-backup` ở bước 6).

## 2. Chuẩn bị bí mật (làm ở máy cá nhân)

- **Mã băm mật khẩu đăng nhập app** (thư mục `backend`):
  `./mvnw -q spring-boot:run "-Dspring-boot.run.arguments=hash-password <mật khẩu>"` → ra chuỗi bắt đầu bằng `$2a$10$`.
- **Khóa VAPID** cho thông báo: `npx web-push generate-vapid-keys`.
  - Tạo một lần và giữ nguyên: đổi khóa thì mọi máy đã bật thông báo phải bật lại.
  - `VAPID_PRIVATE_KEY` là bí mật: không commit, không gửi qua chat.

## 3. Tạo project và database

1. **Create project**: tên `hom-nay`, region chọn cái gần Việt Nam nhất mà gói free cho chọn (Singapore nếu có; ở Mỹ/Âu cũng được, nhắc việc không bị ảnh hưởng).
2. Trong project → **Create new → Addon → PostgreSQL**:
   - Name: `db`, Version: **16**.
   - Tài nguyên và dung lượng: chọn **nhỏ nhất** (app chỉ dùng vài MB).
   - **Không** bật Public access (DB chỉ cho các thành phần trong project dùng).
   - Create, chờ trạng thái **Running**.

## 4. Secret group (biến môi trường cho app và job sao lưu)

Project → **Create new → Secret group**, tên `hom-nay-secrets`, áp dụng cho toàn project.

**Variables** (thêm từng dòng):

| Key | Value |
|---|---|
| `APP_USERNAME` | tên đăng nhập app, ví dụ `thien` |
| `APP_PASSWORD_HASH` | mã băm ở bước 2, dán nguyên chuỗi `$2a$10$...`, **không** thêm dấu nháy |
| `VAPID_PUBLIC_KEY` | khóa public ở bước 2 |
| `VAPID_PRIVATE_KEY` | khóa private ở bước 2 |
| `VAPID_SUBJECT` | `mailto:<email thật>` (Apple từ chối `localhost` hay email giả) |

**Linked addons** → chọn `db`, tick các khóa dưới đây và đặt **alias** đúng như bảng (app đọc các tên bên phải):

| Khóa của addon | Alias | Ai dùng |
|---|---|---|
| `JDBC_POSTGRES_URI` | `DB_URL` | app |
| `USERNAME` | `DB_USER` | app |
| `PASSWORD` | `DB_PASSWORD` | app |
| `POSTGRES_URI` | `DATABASE_URL` | job sao lưu |

Save.

## 5. Service `app`

Project → **Create new → Service → Combined service** (vừa build vừa chạy):

- **Name:** `app`
- **Repository:** `to-do-app`, **Branch:** nhánh bạn push code lên (hiện là `feat/app-v1`; sau khi gộp vào `main` thì đổi sang `main`).
- **Build type:** **Dockerfile**. Dockerfile location: `/Dockerfile`. Build context: `/`.
- **Networking → Ports:** port `8080`, protocol **HTTP**, bật **Publicly expose this port to the internet**.
- **Resources:** gói **512 MB RAM** (thường tên `nf-compute-20`), 1 instance. Nếu gói free không cho 512 MB thì dừng lại, hỏi trước.
- **Health checks** (nếu có mục này): thêm kiểu **HTTP**, path `/`, port `8080`, **initial delay 120 giây**. Backend khởi động mất khoảng 1 phút vì CPU của gói free yếu; delay ngắn quá Northflank sẽ tưởng app chết và khởi động lại liên tục.
- Biến môi trường: không cần thêm gì (đã có trong secret group). Giới hạn RAM của Java đã đặt sẵn trong Dockerfile.

Create. Lần build đầu mất khoảng 5–10 phút. Xem tiến độ ở tab **Builds**, log app ở tab **Logs**: thấy `Started ThoiGianApplication` là chạy.

Địa chỉ app nằm ở tab **Networking / Ports** (dạng `https://...code.run`).

### Kiểm tra

```bash
curl -s -o /dev/null -w "%{http_code}\n" https://<địa chỉ app>/api/auth/me   # 401: đòi đăng nhập là đúng
```

Mở địa chỉ app trên trình duyệt máy tính → đăng nhập → thêm thử một việc.

## 6. Sao lưu mỗi đêm lên GitHub

1. Trên GitHub tạo repo **Private** tên `hom-nay-backup`, tick **Add a README file**.
2. Tạo token: GitHub → Settings → Developer settings → **Fine-grained tokens** → Generate new token:
   - Repository access: **Only select repositories** → `hom-nay-backup`.
   - Permissions → Repository → **Contents: Read and write** (chỉ quyền này).
   - Expiration: dài nhất có thể, **ghi lịch nhắc** gia hạn trước ngày hết hạn (hết hạn thì sao lưu ngừng, log job sẽ báo lỗi).
3. Northflank → **Create new → Job → Cron job**:
   - Name: `backup`. Repository `to-do-app`, cùng nhánh với service `app`.
   - Build type **Dockerfile**: Dockerfile location `/deploy/backup/Dockerfile`, build context `/`.
   - **Schedule:** `0 19 * * *`. Nếu Northflank tính giờ theo UTC thì 19:00 UTC = **02:00 giờ Việt Nam**. Commit trong repo sao lưu ghi giờ Việt Nam, xem đó để chắc là chạy đúng giờ.
   - Concurrency: **Forbid**. Resources: nhỏ nhất.
   - Environment variables (riêng cho job này, **không** để trong secret group):
     - `BACKUP_REPO` = `github.com/<tên GitHub>/hom-nay-backup`
     - `GITHUB_TOKEN` = token ở trên (đánh dấu là secret nếu có tuỳ chọn)
   - `DATABASE_URL` đã có từ secret group.
4. Bấm **Run now** một lần → log in ra `đã sao lưu ... byte` → repo `hom-nay-backup` có file `thoigian.sql`.

Mỗi đêm có một commit nếu dữ liệu đổi (không đổi thì bỏ qua). Muốn lấy bản của ngày nào thì xem lịch sử commit của `thoigian.sql`.

### Thử khôi phục (ở máy cá nhân)

```bash
git clone https://github.com/<tên GitHub>/hom-nay-backup.git
./deploy/backup/restore-check.sh hom-nay-backup/thoigian.sql   # in số dòng task, series, label, day_note
```

### Khôi phục thật (khi mất database)

1. Tạo lại addon `db` như bước 3 (DB mới, rỗng), link lại vào secret group như bước 4.
2. Trên Northflank, **tạm dừng** service `app` (Scale về 0 instance) để app không tự tạo bảng trước.
3. Cài [Northflank CLI](https://northflank.com/docs/v1/api/use-the-cli), rồi mở đường nối từ máy cá nhân tới DB:
   `northflank forward addon --projectId hom-nay --addonId db`
4. Ở cửa sổ khác: `psql "<POSTGRES_URI lấy ở trang Connection details của addon>" -v ON_ERROR_STOP=1 < hom-nay-backup/thoigian.sql`
5. Bật lại service `app` (1 instance).

## 7. Thử trên iPhone (iOS 16.4 trở lên)

1. Safari mở địa chỉ app → Chia sẻ → **Thêm vào MH chính** → biểu tượng hiện tên "Hôm nay".
2. Mở từ biểu tượng → đăng nhập → đóng hẳn app, mở lại thì vẫn vào thẳng.
3. Bấm + thì bàn phím hiện ngay; gõ tên, Enter, đã lưu.
4. Cài đặt → **Bật thông báo** → nhận được "Đã bật thông báo".
5. Tạo việc lúc giờ hiện tại + 32 phút → thông báo tới đúng phút, nội dung tiếng Việt; bấm vào thì mở app.
6. Tóm tắt sáng gửi một lần mỗi ngày. Muốn thử: Cài đặt → đổi giờ tóm tắt sang 2 phút sau (chỉ được nếu hôm nay chưa gửi), thử xong trả về 06:30.

## 8. Cập nhật app

Sửa code, chạy test, rồi `git push` lên nhánh đã chọn ở bước 5. Northflank tự build và thay bản mới.

## 9. Thử image production ở máy cá nhân (tùy chọn)

Giới hạn 512 MB RAM và 0.2 CPU giống gói free:

```bash
cp deploy/.env.example deploy/.env     # điền APP_USERNAME, APP_PASSWORD_HASH (giữ nháy đơn trong file này)
docker compose -f deploy/docker-compose.yml up --build
```

Mở <http://localhost:8080>. Xong thì `docker compose -f deploy/docker-compose.yml down -v`.

## Theo dõi và sự cố

- **Log:** service `app` → Logs. Lỗi DB ngay lúc khởi động thường do alias ở bước 4 gõ sai.
- **RAM:** service `app` → Metrics. Đo ở máy: khoảng 250 MB / 512 MB. Log có `OutOfMemoryError` thì app tự thoát và Northflank khởi động lại; nếu lặp lại nhiều lần thì cần chỉnh `JAVA_TOOL_OPTIONS`.
- **Đăng nhập sai mãi dù đúng mật khẩu:** kiểm tra `APP_PASSWORD_HASH` trong secret group không có dấu nháy hay khoảng trắng thừa.
- **Không nhận thông báo:** kiểm tra 3 biến `VAPID_*`, rồi tắt/bật lại thông báo trong Cài đặt.
- **Rủi ro:** Northflank có thể đổi điều kiện gói free. Dữ liệu đã có bản sao mỗi đêm trên GitHub, nên chuyển nơi khác thì khôi phục lại được.
