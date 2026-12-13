# App quản lý thời gian: kế hoạch triển khai

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Làm một PWA tiếng Việt cài được lên iPhone, gộp lịch, việc cần làm và ghi chú theo ngày, có nhắc việc bằng thông báo đẩy, chạy miễn phí trên một máy ảo Oracle.

**Architecture:** Một repo gồm `backend/` (Spring Boot cung cấp REST JSON dưới `/api`, PostgreSQL, một job chạy mỗi phút để gửi Web Push), `frontend/` (React + TS build ra file tĩnh, có service worker) và `deploy/` (Docker Compose với Caddy lo HTTPS và phục vụ frontend, script sao lưu). Việc lặp không sinh sẵn từng buổi: backend tính các buổi từ chuỗi lặp, chỉ lưu một dòng khi một buổi bị sửa riêng, đánh xong hoặc bị xóa.

**Tech Stack:** Java 21, Spring Boot 3.5, Spring Data JPA, Flyway, PostgreSQL 16, `nl.martijndwars:web-push` 5.1.1 + BouncyCastle, `spring-security-crypto` (chỉ BCrypt), JUnit 5 + Testcontainers. Vite, React 19, TypeScript, `vite-plugin-pwa` (chế độ `injectManifest`), Vitest + Testing Library. Docker Compose, Caddy 2, DuckDNS, OCI CLI.

**Spec:** [thiet-ke-app-quan-ly-thoi-gian.md](../../../thiet-ke-app-quan-ly-thoi-gian.md)

## Global Constraints

- Mọi chữ trên giao diện và trong thông báo đều bằng tiếng Việt.
- Giờ tính theo `Asia/Ho_Chi_Minh`. Backend lấy ngày/giờ hiện tại từ một bean `Clock` gắn múi giờ này, không gọi `LocalDate.now()` trần. Frontend định dạng ngày giờ với `timeZone: 'Asia/Ho_Chi_Minh'`.
- Thêm việc: chỉ bắt buộc tên; ngày mặc định là hôm nay.
- Nhắc việc có giờ: mặc định trước 30 phút. Các mức chọn: Không nhắc, 15 phút, 30 phút, 1 tiếng, 2 tiếng.
- Deadline: nhắc trước 3 ngày và 1 ngày. Việc không có giờ không có nhắc riêng.
- Tóm tắt sáng: mặc định 06:30, đổi được trong Cài đặt.
- Xét trùng lịch: thiếu giờ kết thúc thì coi như kéo dài 1 tiếng. Chỉ cảnh báo, vẫn cho lưu.
- Nhãn có sẵn: Trường, Dạy thêm, Tiệm sách.
- Một tài khoản duy nhất, đăng nhập một lần rồi vào thẳng.
- Ưu tiên màn hình iPhone: ô nhập cỡ chữ ≥ 16px (để iOS không tự phóng to), vùng bấm ≥ 44px, chừa `env(safe-area-inset-*)`.
- Không thêm hạ tầng (Redis, Kafka, hàng đợi...) và không thêm tính năng ngoài mục 3, 4, 5 của bản thiết kế.
- Code giữ đơn giản (nguyên tắc ponytail): không thư viện quản lý state, không router, không ORM mapping phức tạp; đủ tính năng theo thiết kế.
- Các task giao diện (6–10) gọi skill `ui-ux-pro-max` trước khi làm, nếu skill đã được cài.

## Các quyết định đã chốt

Người dùng đã chọn:
- **Sao lưu:** `pg_dump` mỗi đêm, đẩy lên Oracle Object Storage, giữ 30 ngày.
- **Lặp hằng tuần:** một chuỗi chọn được nhiều thứ trong tuần, không có ngày kết thúc.
- **Việc chưa xong:** mọi việc một lần chưa xong có ngày trước hôm nay đều bị gom, kể cả việc có giờ.

Người làm tự chọn (bản thiết kế để ngỏ, sửa được khi duyệt):
- **Nhắc deadline 3 ngày / 1 ngày** gửi chung trong thông báo tóm tắt sáng, theo đúng câu "tóm tắt hôm nay, kèm các nhắc deadline". Deadline có giờ thì có thêm nhắc theo giờ như việc thường.
- **Deadline sắp tới** trên màn Hôm nay: các deadline chưa xong trong 14 ngày tới, kể cả hôm nay.
- **Deadline không lặp được.** Trên form, bật "Đây là deadline" thì ẩn phần lặp lại.
- **Chỉ bật lặp lúc tạo.** Form sửa một buổi lặp hiện 7 nút T2…CN, chọn sẵn các thứ của chuỗi. Đổi thứ thì lưu với "Từ giờ về sau" mà không hỏi, vì "Chỉ lần này" không có nghĩa khi đổi thứ lặp. Không cho bỏ hết các thứ; muốn ngừng lặp thì xóa với "Từ giờ về sau". Không được vừa đổi ngày vừa đổi thứ trong cùng một lần lưu. Muốn biến một việc một lần thành lịch lặp thì tạo việc mới.
- **Xóa một buổi lặp** cũng hỏi "Chỉ lần này / Từ giờ về sau", giống lúc sửa.
- **Nhãn nào cũng đổi tên, đổi màu, xóa được**, kể cả 3 nhãn có sẵn. Xóa nhãn thì việc đang gắn nhãn đó trở thành không nhãn.
- **Xem tuần:** tuần bắt đầu từ thứ Hai, mỗi ngày một khối dọc kèm tổng số giờ đã có lịch. Bấm vào một ngày thì mở màn hình của ngày đó.
- **Xét trùng lịch** lúc nhập: lấy việc của đúng ngày đang chọn trong form. Với lịch lặp, xét tuần đầu của chuỗi, tức là các ngày trong 7 ngày kể từ ngày bắt đầu rơi vào thứ được chọn. Lịch lặp khác lặp theo tuần nên một tuần là đủ; việc một lần ở các tuần sau thì không xét.
- **Khóa chống gửi trùng của buổi lặp** gồm `seriesId + occurrenceDate`, giờ, mức nhắc, và thêm ngày thật `date`. Bạn yêu cầu ba thành phần đầu. Mình thêm `date` vì nếu một buổi đã được nhắc rồi bị dời sang ngày khác nhưng giữ nguyên giờ, khóa không có `date` sẽ chặn mất lời nhắc ở ngày mới.
- **Bật thông báo** bằng nút trong Cài đặt (iOS chỉ cho xin quyền khi người dùng bấm). Bật xong, server gửi một thông báo "Đã bật thông báo" để biết là chạy được.
- **Đăng nhập:** tên đăng nhập và mã băm BCrypt của mật khẩu lấy từ biến môi trường. Cookie `sid` HttpOnly, SameSite=Lax, sống 400 ngày. Sai 5 lần trong 15 phút thì khóa 15 phút (để server lộ ra Internet).

**Tên app** hiện dưới biểu tượng iPhone: tạm giữ **"Hôm nay"**.

**Cách thực hiện:** Native, tức người làm tự làm lần lượt từng task trong phiên. **Dừng sau Task 5 và sau Task 10** để người dùng kiểm tra rồi mới làm tiếp.

## Review Focus

1. **Server chạy giờ UTC.** Máy ảo Oracle để UTC, nên 06:30 ở Việt Nam là 23:30 UTC của ngày hôm trước. "Hôm nay" và giờ tóm tắt sáng phải theo giờ Việt Nam. Test ở Task 5 và Task 12.
2. **Nhắc việc vắt qua nửa đêm.** Việc lúc 00:15 nhắc trước 30 phút phải báo lúc 23:45 ngày hôm trước. Test ở Task 12.
3. **"Từ giờ về sau" ở giữa chuỗi.** Các buổi trước ngày sửa giữ nguyên, kể cả trạng thái đã xong. Các buổi được sửa riêng từ ngày đó trở đi bị bỏ. Sửa ngay buổi đầu tiên thì không để lại chuỗi rỗng. Test ở Task 4.
4. **Server khởi động lại hoặc tắt một lúc.** Không gửi lặp thông báo. Thông báo trễ dưới 15 phút vẫn gửi. Đăng ký nào bị Apple trả 404/410 thì xóa, các đăng ký khác vẫn nhận. Test ở Task 11 và Task 12.
5. **Thêm nhanh trên iPhone phải hiện bàn phím ngay.** iOS chỉ bật bàn phím khi `focus()` được gọi ngay trong lúc xử lý cú bấm. Test ở Task 7, và thử tay trên iPhone ở Task 13.

---

## Cấu trúc file

```
backend/
  pom.xml, mvnw, mvnw.cmd
  src/main/resources/application.yml
  src/main/resources/db/migration/V1__init.sql
  src/main/java/app/thoigian/
    ThoiGianApplication.java      # main, Clock bean (Asia/Ho_Chi_Minh), @EnableScheduling, lệnh hash-password
    # Chia theo module, trong mỗi module chia theo tầng: controller/ service/ repository/ entity/ dto/ (+ filter/, job/ khi cần)
    auth/       controller/AuthController, filter/AuthFilter, service/{LoginTokens, LoginThrottle}
    label/      controller/LabelController, entity/Label, repository/LabelRepository
    task/       controller/{TaskController, SeriesController}, service/{TaskService, OccurrenceExpander},
                repository/{TaskRepository, SeriesRepository}, entity/{Task, Series}, dto/{ItemDto, TaskInput}
    day/        controller/DayController, service/DayService, entity/DayNote, repository/DayNoteRepository
    settings/   controller/SettingsController, entity/AppSettings, repository/AppSettingsRepository
    push/       controller/PushController, service/PushSender, entity/PushSubscription, repository/PushSubscriptionRepository
    reminder/   dto/Notice, service/ReminderPlanner (thuần), job/ReminderJob, entity/SentNotification, repository/SentNotificationRepository
  src/test/java/app/thoigian/...  # test nằm cùng package với lớp được test; IntegrationTest base dùng Testcontainers
frontend/
  package.json, vite.config.ts, index.html, public/icons/*
  src/main.tsx, App.tsx (tab Hôm nay / Tuần / Cài đặt + màn ngày), styles.css
  src/api/types.ts, src/api/client.ts
  src/lib/dates.ts, src/lib/conflicts.ts
  src/screens/LoginScreen.tsx, DayScreen.tsx, WeekScreen.tsx, SettingsScreen.tsx
  src/components/TaskSheet.tsx, TaskRow.tsx, OverdueSection.tsx, PostponeMenu.tsx,
                 ScopeDialog.tsx, DayNote.tsx, LabelEditor.tsx
  src/push/enablePush.ts
  src/sw.ts
deploy/
  Dockerfile.backend, Dockerfile.frontend, docker-compose.yml, Caddyfile, .env.example,
  backup.sh, restore-check.sh, README.md (các bước cài máy ảo + iPhone)
```

## Hợp đồng API dùng chung

Mọi endpoint nằm dưới `/api`. Trừ `/api/auth/login` và `/api/push/public-key`, endpoint nào thiếu cookie hợp lệ cũng trả 401. Ngày viết dạng `YYYY-MM-DD`, giờ dạng `HH:mm`. Thứ trong tuần: 1 là thứ Hai, 7 là Chủ nhật (giống `java.time.DayOfWeek`).

```ts
// frontend/src/api/types.ts — backend ItemDto/TaskInput khớp đúng tên trường này
type Item = {
  taskId: number | null;      // null = buổi lặp ảo, chưa có dòng trong DB
  seriesId: number | null;    // khác null = thuộc chuỗi lặp
  occurrenceDate: string | null; // ngày gốc của buổi lặp theo lịch chuỗi; null với việc một lần
  repeatWeekdays: number[] | null; // các thứ lặp của chuỗi (đã xếp tăng dần); null với việc một lần
  date: string;               // ngày hiển thị thật; khác occurrenceDate nếu buổi đã bị dời
  title: string;
  startTime: string | null; endTime: string | null;
  labelId: number | null; isDeadline: boolean;
  remindMinutes: number | null; note: string | null; done: boolean;
};
type TaskInput = {            // POST /tasks; PATCH chỉ gửi các trường cần đổi
  title: string; date?: string; startTime?: string | null; endTime?: string | null;
  labelId?: number | null; isDeadline?: boolean; remindMinutes?: number | null;
  note?: string | null; repeatWeekdays?: number[]; done?: boolean;
};
type Label = { id: number; name: string; color: string };   // color dạng "#RRGGBB"
type Today = { date: string; overdue: Item[]; deadlines: { item: Item; daysLeft: number }[];
               items: Item[]; note: string };
type Day = { date: string; items: Item[]; note: string };
type Week = { days: Day[] };   // ở /week thì note của mỗi ngày là ""
```

| Method & path | Ý nghĩa |
|---|---|
| `POST /auth/login` `{username,password}` | 204 + đặt cookie `sid`; 401 nếu sai; 429 nếu đang bị khóa |
| `POST /auth/logout`, `GET /auth/me` | 204 / 204 hoặc 401 |
| `GET /labels`, `POST /labels`, `PATCH /labels/{id}`, `DELETE /labels/{id}` | CRUD nhãn |
| `POST /tasks` | Tạo việc. Có `repeatWeekdays` khác rỗng thì tạo chuỗi lặp. Trả về `Item` đầu tiên |
| `PATCH /tasks/{id}`, `DELETE /tasks/{id}` | Sửa việc một lần (dời = đổi `date`, xong = `done:true`) |
| `PATCH /series/{id}/occurrences/{occurrenceDate}?scope=THIS\|FOLLOWING` | Sửa một buổi lặp. Đường dẫn luôn dùng `occurrenceDate` (ngày gốc), không dùng `date`. `done` và `date` (dời buổi) chỉ hợp lệ khi scope là THIS. `repeatWeekdays` (đổi thứ lặp) chỉ hợp lệ khi scope là FOLLOWING và phải khác rỗng. Sai thì trả 400 |
| `DELETE /series/{id}/occurrences/{occurrenceDate}?scope=THIS\|FOLLOWING` | Xóa một buổi lặp hoặc từ buổi đó về sau |
| `GET /today`, `GET /days/{date}`, `PUT /days/{date}/note` `{content}` | Màn ngày |
| `GET /week?start={thứ Hai}` | 7 ngày |
| `GET /settings`, `PUT /settings` `{morningTime}` | Cài đặt |
| `GET /push/public-key`, `POST /push/subscriptions` `{endpoint, keys:{p256dh,auth}}` | Web Push |

Danh sách việc trong ngày xếp như sau: việc có giờ theo `startTime`, rồi tới việc không giờ theo thứ tự tạo.

**Buổi lặp bị dời.** Một buổi lặp được xác định bằng cặp `(seriesId, occurrenceDate)` và cặp này không đổi khi dời. Dời buổi thì dòng override trong bảng `task` giữ `occurrence_date` là ngày gốc, còn `date` là ngày mới. Mọi API đọc dữ liệu đặt buổi đó theo `date`: nó hiện ở ngày mới và biến mất khỏi ngày gốc, kể cả khi hai ngày nằm ở hai tuần khác nhau.

---

### Task 1: Khung backend, database và đăng nhập

**Files:**
- Create: `backend/pom.xml`, `backend/mvnw*`, `application.yml`, `db/migration/V1__init.sql`, `ThoiGianApplication.java`, `auth/*`
- Test: `backend/src/test/java/app/thoigian/IntegrationTest.java`, `auth/AuthControllerTest.java`, `auth/LoginThrottleTest.java`

**Interfaces:**
- Produces: `abstract class IntegrationTest` (`@SpringBootTest(webEnvironment=RANDOM_PORT)`, Postgres 16 qua Testcontainers, `@ServiceConnection`, có bean `MutableClock` thay cho `Clock` và hàm `String loginCookie()`). Mọi test tích hợp sau này kế thừa lớp này.
- Produces: toàn bộ schema trong `V1__init.sql`, các task sau không thêm migration nếu không cần:
  - `label(id bigserial pk, name text not null, color text not null, sort_order int not null)`, seed: Trường `#2563EB`, Dạy thêm `#16A34A`, Tiệm sách `#D97706`
  - `series(id, title, weekdays int[] not null, start_date date not null, end_date date null, start_time time null, end_time time null, label_id fk on delete set null, remind_minutes int null, note text null)`
  - `task(id, title, date date not null, start_time, end_time, label_id fk on delete set null, is_deadline bool not null default false, remind_minutes int null, note text null, done_at timestamptz null, series_id fk on delete cascade null, occurrence_date date null, cancelled bool not null default false, created_at timestamptz not null default now(), unique(series_id, occurrence_date))`
  - `day_note(date date pk, content text not null)`
  - `app_settings(id int pk check(id=1), morning_time time not null default '06:30')`, seed 1 dòng
  - `push_subscription(endpoint text pk, p256dh text not null, auth text not null)`
  - `sent_notification(key text pk, sent_at timestamptz not null)`
  - `login_token(token_hash text pk, created_at timestamptz not null)`
- Produces: cấu hình `app.username`, `app.password-hash`, `app.cookie-secure` (mặc định `true`; profile `dev` đặt `false`), `app.vapid.public-key|private-key|subject`.

- [ ] **Step 1:** Tạo dự án bằng Spring Initializr (web, data-jpa, flyway, postgresql, testcontainers), thêm `spring-security-crypto`. Thêm `compose.yaml` ở gốc repo chạy Postgres 16 để phát triển trên máy. Chạy `./mvnw -q test`, kỳ vọng: build OK.
- [ ] **Step 2: Viết test lỗi** trong `AuthControllerTest`:
  - `meWithoutCookieIs401`: `GET /api/auth/me` → 401
  - `wrongPasswordIs401`
  - `loginSetsLongLivedHttpOnlyCookie`: 204; `Set-Cookie` có `sid=`, `HttpOnly`, `SameSite=Lax`, `Max-Age=34560000`
  - `cookieGrantsAccess`: dùng cookie đó, `GET /api/auth/me` → 204
  - `logoutRevokesToken`: sau logout, cookie cũ → 401

  Trong `LoginThrottleTest` (thuần, đồng hồ giả): 5 lần sai thì lần thứ 6 bị chặn; sau 15 phút thì được thử lại; đăng nhập đúng thì xóa bộ đếm.
- [ ] **Step 3:** Chạy `./mvnw test -Dtest='Auth*,LoginThrottle*'`, kỳ vọng: FAIL.
- [ ] **Step 4: Viết code.** `AuthFilter extends OncePerRequestFilter` áp cho `/api/**`, bỏ qua login và public-key. Token là 32 byte ngẫu nhiên, mã hóa base64url; DB chỉ lưu SHA-256 của token. `LoginThrottle` giữ bộ đếm trong bộ nhớ. Chạy `java -jar app.jar hash-password <mk>` thì in ra mã băm BCrypt rồi thoát, để điền vào `.env`.
- [ ] **Step 5:** Chạy lại test, kỳ vọng: PASS.
- [ ] **Step 6: Commit** `feat(backend): khung Spring Boot, schema, đăng nhập một tài khoản`

### Task 2: Nhãn

**Files:** Create `label/Label.java`, `LabelRepository.java`, `LabelController.java`. Test `label/LabelControllerTest.java`

**Interfaces:**
- Consumes: `IntegrationTest`.
- Produces: `GET/POST/PATCH/DELETE /api/labels` trả `Label`. Thứ tự theo `sort_order` rồi `id`.

- [ ] **Step 1: Viết test lỗi:**
  - `seededLabels`: GET trả đúng `["Trường","Dạy thêm","Tiệm sách"]` theo thứ tự đó
  - `createRenameRecolorDelete`
  - `rejectsBadColor`: `"đỏ"` → 400
  - `deleteLabelClearsTasks`: xóa nhãn, việc đang gắn nhãn đó còn nguyên nhưng `labelId` thành null. Phần chèn việc dùng SQL trực tiếp trong test.
- [ ] **Step 2:** Chạy test, kỳ vọng: FAIL. **Step 3:** Viết code (record cho input, validate `^#[0-9A-Fa-f]{6}$`, tên không rỗng). **Step 4:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 5: Commit** `feat(backend): quản lý nhãn màu`

### Task 3: Việc một lần, đánh xong, dời ngày, ghi chú ngày

**Files:** Create `task/Task.java`, `TaskRepository.java`, `ItemDto.java`, `TaskInput.java`, `TaskService.java`, `TaskController.java`, `day/DayNote.java`, `DayNoteRepository.java`. Test `task/TaskControllerTest.java`

**Interfaces:**
- Consumes: `IntegrationTest`, `Clock`.
- Produces: `TaskService.create(TaskInput): ItemDto` (Task 4 mở rộng thêm phần lặp), `ItemDto ItemDto.of(Task)`, `DayNoteRepository`, `PUT /api/days/{date}/note`.

- [ ] **Step 1: Viết test lỗi:**
  - `titleOnlyDefaultsToToday`: đồng hồ đặt ở 2026-12-08T10:00 giờ VN; POST `{title:"Soạn giáo án"}` → `date=="2026-12-08"`, `startTime==null`, `remindMinutes==null`, `done==false`
  - `timedTaskDefaultsTo30MinReminder`: có `startTime` mà không gửi `remindMinutes` → 30. Gửi `remindMinutes:null` rõ ràng → null ("Không nhắc")
  - `blankTitleIs400`, `endBeforeStartIs400`, `remindMinutesNotInAllowedSetIs400` (các giá trị hợp lệ: 15, 30, 60, 120)
  - `markDoneAndUndo`: PATCH `{done:true}` → `done==true`; PATCH `{done:false}` → false
  - `postponeChangesDate`: PATCH `{date:"2026-12-09"}`
  - `deleteTask` → 204, sau đó PATCH trả 404
  - `putDayNoteUpserts`: PUT hai lần, giữ nội dung lần sau
- [ ] **Step 2:** Chạy test, kỳ vọng: FAIL. **Step 3:** Viết code. PATCH phân biệt "không gửi trường" với "gửi null" bằng cách đọc `JsonNode`, hoặc dùng `Optional` qua Jackson `JsonNullable`; chọn cách nào gọn hơn. **Step 4:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 5: Commit** `feat(backend): thêm, sửa, xong, dời việc và ghi chú ngày`

### Task 4: Lặp hằng tuần và sửa "Chỉ lần này / Từ giờ về sau"

**Files:** Create `task/Series.java`, `SeriesRepository.java`, `OccurrenceExpander.java`, `SeriesController.java`; Modify `TaskService.java`. Test `task/OccurrenceExpanderTest.java` (thuần), `task/SeriesControllerTest.java`

**Interfaces:**
- Consumes: `Task`, `ItemDto`, `TaskService.create`.
- Produces: `List<ItemDto> OccurrenceExpander.expand(Series s, List<Task> overrides, LocalDate from, LocalDate to)`. Khoảng `[from, to]` tính cả hai đầu và xét theo ngày thật `date`. `overrides` là mọi override của chuỗi có `occurrence_date` hoặc `date` rơi vào khoảng; repository lấy bằng một query `occurrence_date between :from and :to or date between :from and :to`. Thuật toán: sinh các ngày gốc thuộc khoảng. Ngày gốc nào có override thì dùng override đó (bỏ qua nếu `cancelled`) và chỉ đưa vào kết quả khi `date` của override nằm trong khoảng. Thêm các override còn lại có `date` trong khoảng mà ngày gốc nằm ngoài khoảng (buổi được dời từ tuần khác sang). Mọi `ItemDto` của chuỗi đều có `occurrenceDate` là ngày gốc.
- Produces: `List<ItemDto> TaskService.itemsBetween(LocalDate from, LocalDate to)` trả cả việc một lần lẫn buổi lặp, đã xếp theo thứ tự đã nêu. Task 5 và Task 12 dùng hàm này.

- [ ] **Step 1: Viết test lỗi cho expander:**
  - `expandsSelectedWeekdays`: weekdays `[1,3,5]`, start 2026-12-07 (thứ Hai), khoảng 07–13/12 → các ngày 07, 09, 11
  - `respectsStartAndEndDate`
  - `overrideReplacesFields`, `cancelledOverrideHidden`, `doneOverrideMarksDone`
  - `occurrenceDateIsOriginalDate`: mọi item sinh ra có `occurrenceDate == date` khi chưa dời
  - `movedOutOfRangeHidden`: override có ngày gốc 09/12, `date` 16/12; khoảng 07–13/12 → không có buổi 09
  - `movedIntoRangeShown`: cùng override đó; khoảng 14–20/12 → có buổi ở ngày 16 với `occurrenceDate=="2026-12-09"`, cạnh buổi 14 và 18 bình thường
- [ ] **Step 2: Viết test lỗi cho controller:**
  - `createWithRepeatWeekdays`: POST `{title:"Dạy thêm", startTime:"17:30", repeatWeekdays:[1,3,5]}` → trả `seriesId != null`
  - `deadlineCannotRepeat` → 400
  - `editThisOnly`: PATCH buổi 09/12 với scope=THIS, `{startTime:"18:00"}` → buổi 09 thành 18:00, buổi 11 vẫn 17:30
  - `doneThisOnly`, `doneWithFollowingIs400`, `moveWithFollowingIs400`
  - `moveOccurrenceSameWeek`: PATCH `/series/{id}/occurrences/2026-12-09?scope=THIS` `{date:"2026-12-10"}` → `/days/2026-12-09` không còn "Dạy thêm"; `/days/2026-12-10` có, kèm `occurrenceDate=="2026-12-09"`
  - `moveOccurrenceToNextWeek`: dời buổi 09/12 sang 16/12 → `/week?start=2026-12-07` không có buổi nào ở ngày 09; `/week?start=2026-12-14` có ở ngày 16. Ghi chú: test này cần endpoint `/week` của Task 5. Viết test ngay bây giờ nhưng chỉ kiểm qua `TaskService.itemsBetween`; Task 5 thêm phần kiểm qua HTTP
  - `editMovedOccurrenceUsesOriginalDate`: sau khi dời 09→16, PATCH tới `/occurrences/2026-12-09?scope=THIS` `{startTime:"18:00"}` → buổi ở ngày 16 thành 18:00. PATCH tới `/occurrences/2026-12-16` thì không tạo override mới; ngày 16 không phải thứ lặp nên trả 404
  - `moveBackToOriginalDate`: dời 09→16 rồi dời lại về 09 → buổi hiện ở ngày 09, bảng `task` chỉ có 1 override cho cặp `(seriesId, 2026-12-09)`
  - `editFollowingDropsMovedOverrides`: dời 11→12 rồi sửa FOLLOWING từ 09 → override của ngày gốc 11 bị xóa; ngày 11 hiện theo chuỗi mới, ngày 12 không còn buổi nào
  - `editFollowingSplitsSeries`: đánh xong buổi 07, sửa buổi 09 với FOLLOWING `{startTime:"18:00"}` → buổi 07 vẫn 17:30 và đã xong; buổi 09, 11, 14 là 18:00 và thuộc `seriesId` mới; override cũ từ ngày 09 trở đi bị xóa
  - `editFollowingOnFirstOccurrenceLeavesNoEmptySeries`: số dòng trong bảng `series` vẫn là 1
  - `editFollowingCanChangeWeekdays`: chuỗi `[1,3,5]` bắt đầu 07/12; PATCH `/occurrences/2026-12-09?scope=FOLLOWING` `{repeatWeekdays:[2,4]}` → tuần 07–13/12 có các buổi 07 (chuỗi cũ), 08 và 10 (chuỗi mới); ngày 09 và 11 không còn buổi nào. Item của chuỗi mới có `repeatWeekdays==[2,4]`
  - `itemCarriesSeriesWeekdays`: item của chuỗi `[5,1,3]` trả `repeatWeekdays==[1,3,5]`; việc một lần trả null
  - `weekdaysWithThisIs400`, `emptyWeekdaysIs400`
  - `deleteThisOnly`, `deleteFollowing`
- [ ] **Step 3:** Chạy test, kỳ vọng: FAIL. **Step 4:** Viết code. Sửa với FOLLOWING tại ngày D: đặt `end_date = D-1` cho chuỗi cũ; xóa override của chuỗi cũ có `occurrence_date >= D`; tạo chuỗi mới bắt đầu từ D với các giá trị đã gộp; nếu chuỗi cũ thành rỗng (`end_date < start_date`) thì xóa luôn. Tất cả chạy trong một `@Transactional`. **Step 5:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 6: Commit** `feat(backend): lịch lặp hằng tuần và hai kiểu sửa`

### Task 5: API màn ngày: Hôm nay, ngày bất kỳ, tuần

**Files:** Create `day/DayService.java`, `day/DayController.java`. Test `day/DayControllerTest.java`

**Interfaces:**
- Consumes: `TaskService.itemsBetween`, `DayNoteRepository`, `Clock`.
- Produces: `GET /api/today` → `Today`, `GET /api/days/{date}` → `Day`, `GET /api/week?start=` → `Week`. `start` không phải thứ Hai thì trả 400.

- [ ] **Step 1: Viết test lỗi:**
  - `todayUsesVietnamDateOnUtcServer`: đồng hồ ở `2026-12-07T23:30:00Z` → `date=="2026-12-08"`
  - `overdueHasPastUndoneOneOffsAndDeadlinesOnly`: một việc một lần không giờ của ngày 05 chưa xong, một việc có giờ của ngày 06 chưa xong, một deadline ngày 07 chưa xong, một việc ngày 06 đã xong, một buổi lặp ngày 07 chưa xong → `overdue` có đúng 3 việc đầu, xếp theo ngày tăng dần
  - `overdueNotRepeatedInItems`: việc trong `overdue` không xuất hiện lại trong `items`
  - `upcomingDeadlinesWithin14Days`: deadline ngày 11 → `daysLeft==3`; deadline ngày 08 → `daysLeft==0`; deadline ngày 23 (15 ngày) thì không có
  - `itemsSortedTimedThenUntimed`
  - `weekReturnsSevenDaysMondayFirst`, `weekRejectsNonMonday`
  - `movedOccurrenceAcrossWeeksViaHttp`: dời buổi lặp 09/12 sang 16/12 → `GET /api/week?start=2026-12-07` không có buổi đó; `GET /api/week?start=2026-12-14` có ở ngày 16; `GET /api/today` khi đồng hồ là 09/12 cũng không có
  - `movedPastOccurrenceNotOverdue`: buổi lặp đã dời sang 07/12 mà chưa xong, hôm nay là 08/12 → không nằm trong `overdue`
- [ ] **Step 2:** Chạy test, kỳ vọng: FAIL. **Step 3:** Viết code. **Step 4:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 5: Commit** `feat(backend): API Hôm nay, ngày và tuần`

### Task 6: Khung frontend, PWA, đăng nhập và các tab

Gọi skill `ui-ux-pro-max` trước để chọn bảng màu, font chữ, khoảng cách. Font phải đủ dấu tiếng Việt; dùng font hệ thống `-apple-system` là ổn.

**Files:** Create các file gốc của `frontend/` (Vite React TS), `vite.config.ts` (proxy `/api` tới `http://localhost:8080`; `VitePWA({strategies:'injectManifest', srcDir:'src', filename:'sw.ts'})`), `src/api/*`, `src/lib/dates.ts`, `src/screens/LoginScreen.tsx`, `src/App.tsx`, `src/styles.css`, `public/icons/` (180, 192, 512 px). Test `src/lib/dates.test.ts`, `src/screens/LoginScreen.test.tsx`

**Interfaces:**
- Produces: `api<T>(path: string, init?: RequestInit): Promise<T>`. Nếu bị 401 thì phát sự kiện `window` tên `"unauthorized"`, `App` nghe sự kiện này để hiện màn đăng nhập.
- Produces trong `dates.ts`: `todayVN(): string`, `formatDayTitle(date: string): string` (ví dụ `"Thứ Ba, 8/12"`), `addDays(date: string, n: number): string`, `mondayOf(date: string): string`, `daysBetween(a: string, b: string): number`.
- Produces: `App` giữ state `{tab: 'today'|'week'|'settings', dayDate?: string}`; khi có `dayDate` thì hiện `DayScreen` của ngày đó và nút quay lại.
- Manifest: `name`/`short_name` "Hôm nay", `lang:"vi"`, `display:"standalone"`, `start_url:"/"`. `index.html` có `apple-touch-icon` và `viewport-fit=cover`.

- [ ] **Step 1: Viết test lỗi:** `formatDayTitle("2026-12-08") === "Thứ Ba, 8/12"`, `formatDayTitle("2026-12-13") === "Chủ nhật, 13/12"`; `todayVN()` khi đồng hồ giả ở `2026-12-07T23:30Z` trả `"2026-12-08"`; `mondayOf("2026-12-13") === "2026-12-07"`. Login: nhập sai thì hiện "Sai tên đăng nhập hoặc mật khẩu"; bị 429 thì hiện "Thử lại sau 15 phút".
- [ ] **Step 2:** Chạy `npm test`, kỳ vọng: FAIL. **Step 3:** Viết code. **Step 4:** Chạy `npm test`, kỳ vọng: PASS; `npm run build` ra được `dist/manifest.webmanifest` và `dist/sw.js`.
- [ ] **Step 5: Commit** `feat(frontend): khung PWA, đăng nhập, tab`

### Task 7: Màn ngày và thêm việc (nhanh + đủ trường) có cảnh báo trùng

Gọi skill `ui-ux-pro-max`. Phải bám bản phác thảo ở mục 3.1 của thiết kế: deadline sắp tới, lịch theo giờ có chuông 🔔 khi có nhắc, việc cần làm có ô tick, ghi chú, nút thêm nhanh. Nút + nổi ở góc dưới, nằm trong vùng ngón cái dễ bấm.

**Files:** Create `src/screens/DayScreen.tsx`, `src/components/TaskRow.tsx`, `TaskSheet.tsx`, `src/lib/conflicts.ts`. Test `src/lib/conflicts.test.ts`, `src/components/TaskSheet.test.tsx`

**Interfaces:**
- Consumes: `api`, các kiểu dữ liệu, `dates.ts`.
- Produces: `checkDates(date: string, repeatWeekdays: number[]): string[]`. Danh sách rỗng thì trả `[date]`; có thứ lặp thì trả các ngày trong `[date, date+6]` rơi vào thứ được chọn, xếp tăng dần.
- Produces: `findConflicts(items: Item[], c: {date: string; startTime: string|null; endTime: string|null; taskId?: number|null; seriesId?: number|null}): Item[]`. Chỉ xét item có `date === c.date`. Không tính chính nó: cùng `taskId`, hoặc cùng `seriesId` (đang sửa một chuỗi thì các buổi khác của chuỗi đó không tính là trùng).
- Produces: `<TaskSheet date={string} item?={Item} labels={Label[]} onSaved={() => void} onClose={() => void} />`. Có `item` là sửa, không có là thêm. Sheet **không** nhận danh sách việc từ màn hình đang mở. Mỗi khi ngày, giờ hoặc thứ lặp trong form đổi (đợi 300ms sau lần đổi cuối), sheet gọi `GET /api/days/{d}` cho từng ngày của `checkDates(...)`, rồi gọi `findConflicts` cho từng ngày. Kết quả đã tải được cache theo ngày trong lúc sheet mở.
- Produces: `<DayScreen date={string} isToday={boolean} />`.

- [ ] **Step 1: Viết test lỗi cho `conflicts.ts`:** 17:30–18:30 trùng 18:00–19:00; 17:30–18:30 không trùng 18:30–19:00 (chạm đầu mút không tính); không có giờ kết thúc thì coi là 1 tiếng (17:30 trùng 18:15, không trùng 18:30); việc không giờ không bao giờ trùng; không tự trùng với chính mình (cùng `taskId`, hoặc cùng `seriesId`); việc đã xong vẫn tính; item ở ngày khác không bao giờ trùng dù cùng giờ. `checkDates("2026-12-07", [])` → `["2026-12-07"]`; `checkDates("2026-12-07", [3,5])` → `["2026-12-09","2026-12-11"]`; `checkDates("2026-12-10", [1,4])` → `["2026-12-10","2026-12-14"]`.
- [ ] **Step 2: Viết test lỗi cho `TaskSheet`:**
  - `quickAddTitleOnly`: gõ "Soạn giáo án", bấm Enter → POST đúng `{title:"Soạn giáo án", date}`, gọi `onSaved`
  - `focusHappensInTapHandler`: hàm mở sheet gọi `input.focus()` ngay trong handler (input luôn có sẵn trong DOM, chỉ ẩn đi)
  - `showsConflictWarningButAllowsSave`: API giả trả ngày 08/12 có "Dạy thêm" 17:30; chọn 18:00 → hiện "Trùng giờ với: Dạy thêm (17:30)", nút Lưu vẫn bấm được
  - `conflictUsesDateChosenInForm`: mở sheet từ màn ngày 08/12 (ngày 08 có "Dạy thêm" 17:30, ngày 10 có "Tiệm sách" 19:30), đổi ngày trong form sang 10/12, chọn 19:00 → gọi `GET /api/days/2026-12-10` và hiện cảnh báo trùng "Tiệm sách"; chọn 17:45 → không cảnh báo, dù ngày 08 có việc ở giờ đó
  - `conflictChecksSelectedWeekdays`: ngày 07/12, giờ 17:30, chọn lặp T4 và T6; API giả trả ngày 09 trống và ngày 11 có "Họp tổ" 17:00–18:00 → tải ngày 09 và 11 (không tải ngày 07), cảnh báo đúng một dòng "Thứ Sáu, 11/12: trùng giờ với Họp tổ (17:00)"
  - `editingSeriesIgnoresItsOwnOccurrences`: sửa một buổi của chuỗi `seriesId=5`, các buổi khác của chuỗi 5 không bị tính là trùng
  - `deadlineHidesRepeat`
  - `editSeriesShowsWeekdaysPrefilled`: mở sửa một item có `repeatWeekdays [1,3,5]` → các nút T2, T4, T6 đang được chọn; mở sửa một việc một lần thì không có hàng nút chọn thứ
  - `remindDefaultsTo30WhenTimeSet`
- [ ] **Step 3:** Chạy test, kỳ vọng: FAIL. **Step 4:** Viết code. Sheet mặc định chỉ có ô tên và nút Lưu; bấm "Thêm chi tiết" thì mở ra: ngày, giờ bắt đầu, giờ kết thúc, nhãn, lặp (7 nút T2…CN), mức nhắc, ghi chú, ô "Đây là deadline". Dùng `<input type="date|time">` gốc của iOS. **Step 5:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 6: Commit** `feat(frontend): màn ngày, thêm việc, cảnh báo trùng`

### Task 8: Việc chưa xong, sửa việc lặp, ghi chú ngày

**Files:** Create `src/components/OverdueSection.tsx`, `PostponeMenu.tsx`, `ScopeDialog.tsx`, `DayNote.tsx`; Modify `DayScreen.tsx`, `TaskSheet.tsx`. Test `OverdueSection.test.tsx`, `ScopeDialog.test.tsx`, `DayNote.test.tsx`

**Interfaces:**
- Consumes: `TaskSheet`, các endpoint `/tasks` và `/series/.../occurrences`.
- Produces: `askScope(): Promise<'THIS'|'FOLLOWING'|null>` (hiện `ScopeDialog` với các nút "Chỉ lần này", "Từ giờ về sau", "Hủy").

- [ ] **Step 1: Viết test lỗi:**
  - Overdue: mỗi dòng có nút "Xong" và "Dời". Bấm "Dời" mở menu "Hôm nay", "Ngày mai", "Chọn ngày…"; bấm "Ngày mai" → PATCH `{date: addDays(today,1)}`
  - Scope: sửa một item có `seriesId` thì hỏi scope rồi gọi PATCH `/series/{seriesId}/occurrences/{occurrenceDate}?scope=…`. Đường dẫn dùng `item.occurrenceDate`, không dùng `item.date`; test với một buổi đã dời (`date` 10/12, `occurrenceDate` 09/12) và kiểm URL kết thúc bằng `/occurrences/2026-12-09?scope=THIS`. Bấm Hủy thì không gọi gì. Tick xong một buổi lặp thì luôn dùng THIS, không hỏi. Lần sửa nào có đổi ngày cũng dùng THIS mà không hỏi, và mọi thay đổi khác trong lần sửa đó chỉ áp cho buổi này. Màn hình ghi chú nhỏ "Đổi ngày chỉ áp dụng cho buổi này". Lần sửa nào có đổi thứ lặp thì dùng FOLLOWING mà không hỏi, và hiện ghi chú "Đổi thứ lặp áp dụng từ buổi này về sau". Test `changeWeekdaysUsesFollowing`: đổi T2/T4/T6 thành T3/T5 → PATCH `…/occurrences/2026-12-09?scope=FOLLOWING` với body có `repeatWeekdays:[2,4]`. Test `dateAndWeekdaysTogetherBlocked`: đổi cả ngày lẫn thứ → hiện "Đổi ngày và đổi thứ lặp cần lưu riêng từng lần", không gọi API. Xóa buổi lặp cũng hỏi scope
  - DayNote: ngừng gõ 800ms thì PUT một lần; khi rời màn hình thì lưu ngay nếu còn thay đổi chưa lưu
- [ ] **Step 2:** Chạy test, kỳ vọng: FAIL. **Step 3:** Viết code. **Step 4:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 5: Commit** `feat(frontend): việc chưa xong, sửa lặp, ghi chú ngày`

### Task 9: Xem tuần

Gọi skill `ui-ux-pro-max`.

**Files:** Create `src/screens/WeekScreen.tsx`. Test `WeekScreen.test.tsx`

**Interfaces:** Consumes `GET /api/week`, `mondayOf`, `addDays`, hàm mở ngày của `App`.

- [ ] **Step 1: Viết test lỗi:** hiện 7 khối từ thứ Hai tới Chủ nhật, mỗi khối có tiêu đề kiểu `"Thứ Hai, 7/12"`. Mỗi khối ghi tổng giờ đã có lịch (việc thiếu giờ kết thúc tính 1 tiếng), ví dụ "5 giờ 30 phút có lịch", và số việc không giờ. Nút ‹ và › chuyển tuần. Bấm vào một ngày thì mở màn ngày đó. Hôm nay được làm nổi.
- [ ] **Step 2:** Chạy test, kỳ vọng: FAIL. **Step 3:** Viết code (một hàm `bookedMinutes(items)`, bỏ trùng giờ bằng cách gộp các khoảng). **Step 4:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 5: Commit** `feat(frontend): xem tuần`

### Task 10: Cài đặt: nhãn, giờ tóm tắt sáng, backend settings

**Files:** Create `backend/.../settings/AppSettings.java`, `AppSettingsRepository.java`, `SettingsController.java`; `frontend/src/screens/SettingsScreen.tsx`, `src/components/LabelEditor.tsx`. Test `SettingsControllerTest.java`, `SettingsScreen.test.tsx`

**Interfaces:**
- Produces: `GET/PUT /api/settings` `{morningTime:"06:30"}`; `AppSettingsRepository.get(): AppSettings`, Task 12 dùng hàm này.
- Produces: `SettingsScreen` chừa sẵn chỗ cho `<PushToggle/>` (Task 11 thêm vào) và nút "Đăng xuất".

- [ ] **Step 1: Viết test lỗi:** backend: mặc định là `"06:30"`, PUT `"07:15"` rồi GET lại được đúng giá trị, giờ sai định dạng → 400. Frontend: thêm nhãn có tên và một màu trong bảng 8 màu cố định; đổi tên, đổi màu, xóa (có hỏi xác nhận "Xóa nhãn … ? Các việc đang gắn nhãn này sẽ không còn nhãn."); đổi giờ tóm tắt thì PUT.
- [ ] **Step 2:** Chạy test, kỳ vọng: FAIL. **Step 3:** Viết code. **Step 4:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 5: Commit** `feat: cài đặt nhãn và giờ tóm tắt sáng`

### Task 11: Web Push: đăng ký, gửi, service worker

**Files:** Create `backend/.../push/PushSubscription.java`, `PushSubscriptionRepository.java`, `PushSender.java`, `PushController.java`; `frontend/src/sw.ts`, `src/push/enablePush.ts`, `PushToggle` đặt trong `SettingsScreen`. Test `push/PushSenderTest.java`, `push/PushControllerTest.java`, `src/push/enablePush.test.ts`

**Interfaces:**
- Produces: `record Notice(String key, String title, String body, String url)`. Đặt trong `reminder/`, nhưng tạo ở task này.
- Produces: `PushSender.sendToAll(Notice n): int` trả số đăng ký gửi thành công; đăng ký nào bị trả 404/410 thì xóa. Bên trong gọi qua interface `PushGateway { int send(PushSubscription s, byte[] payload) }`; bản thật dùng `nl.martijndwars.webpush.PushService`, test dùng bản giả.
- Payload là JSON `{title, body, url}`. Service worker gọi `showNotification(title, {body, data:{url}, lang:'vi'})`; khi bấm vào thông báo thì mở hoặc đưa lên trước cửa sổ app ở `url`.

- [ ] **Step 1: Viết test lỗi:**
  - `gone410RemovesSubscriptionOthersStillSent`: hai đăng ký, cái đầu bị 410 → trả 1, bảng còn 1 dòng
  - `otherErrorKeepsSubscription`: lỗi 500 → giữ lại đăng ký
  - `subscribeUpsertsAndSendsConfirmation`: POST cùng `endpoint` hai lần → bảng có 1 dòng; gateway nhận thông báo "Đã bật thông báo"
  - `publicKeyWithoutLogin` → 200
  - Frontend `enablePush`: chưa cài app ra màn hình chính (`navigator.standalone !== true` trên iOS) thì trả `'need-install'` và hiện hướng dẫn "Chia sẻ → Thêm vào MH chính"; người dùng từ chối quyền thì trả `'denied'`; được cho phép thì gọi `pushManager.subscribe({userVisibleOnly:true, applicationServerKey})` rồi POST
- [ ] **Step 2:** Chạy test, kỳ vọng: FAIL. **Step 3:** Viết code. Đăng ký BouncyCastle provider lúc khởi động; tạo VAPID key bằng lệnh `npx web-push generate-vapid-keys` và ghi cách làm vào `deploy/README.md`. **Step 4:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 5: Commit** `feat: thông báo đẩy Web Push`

### Task 12: Lập lịch nhắc và job mỗi phút

**Files:** Create `reminder/ReminderPlanner.java`, `SentNotification.java`, `SentNotificationRepository.java`, `ReminderJob.java`. Test `reminder/ReminderPlannerTest.java` (thuần), `reminder/ReminderJobTest.java`

**Interfaces:**
- Consumes: `TaskService.itemsBetween`, `AppSettingsRepository.get`, `PushSender.sendToAll`, `Clock`.
- Produces: `List<Notice> ReminderPlanner.due(LocalDateTime from, LocalDateTime to, List<ItemDto> itemsTodayAndTomorrow, List<ItemDto> undoneDeadlines, LocalDate today, LocalTime morningTime)`. Tham số `from` không tính, `to` có tính. Mọi giờ là giờ Việt Nam.
- Key của mỗi thông báo:
  - việc một lần: `task:{taskId}:{date}:{startTime}:{remindMinutes}`
  - buổi lặp: `series:{seriesId}:{occurrenceDate}:{date}:{startTime}:{remindMinutes}`. **Không bao giờ dùng `taskId`**: buổi lặp ảo chưa có `taskId`, và có thêm một khi có override (ví dụ khi sửa ghi chú). Nếu khóa chứa `taskId` thì lúc đó khóa đổi và nhắc bị gửi lặp.
  - Sửa giờ, sửa mức nhắc hoặc dời ngày thì sinh khóa mới, nên có nhắc mới. Sửa tên, nhãn hay ghi chú thì khóa giữ nguyên.
  - tóm tắt sáng: `morning:{date}`

- [ ] **Step 1: Viết test lỗi cho planner** (giá trị cố định):
  - `timedReminderAt30MinBefore`: "Dạy thêm" 17:30, nhắc 30 phút, khoảng (16:59, 17:00] → 1 notice, title `"17:30 Dạy thêm"`, body `"Còn 30 phút nữa"`; với 1 tiếng thì body là `"Còn 1 tiếng nữa"`
  - `crossesMidnight`: việc ngày 09 lúc 00:15, nhắc 30 phút, khoảng (08/12 23:44, 23:45] → có
  - `doneOrNoRemindOrUntimedSkipped`
  - `morningSummary`: khoảng chứa 06:30 ngày 08/12, có 2 việc có giờ, 1 việc không giờ, deadline "Bài hội khoa" ngày 11/12 → title `"Hôm nay, Thứ Ba 8/12"`, body có `"2 lịch, 1 việc"`, `"07:00 Dạy ở trường"` và `"Bài hội khoa: còn 3 ngày"`; url `/`
  - `deadlineNagsOnlyAt3And1Days`: deadline còn 2 ngày thì không có trong body; còn 1 ngày thì có `"còn 1 ngày"`
  - `emptyDayStillSendsSummary`: body `"Hôm nay chưa có lịch nào."`
  - `morningTimeChange`: `morningTime` 07:15 thì 06:30 không gửi, 07:15 gửi
  - `seriesKeyUsesOccurrenceDate`: buổi lặp ảo (`taskId` null) và cùng buổi đó khi đã có override (`taskId` 42, chỉ khác `note`) sinh **cùng** khóa `series:5:2026-12-09:2026-12-09:17:30:30`
  - `movedOccurrenceGetsNewKey`: buổi gốc 09/12 dời sang 10/12, giữ 17:30 → khóa là `series:5:2026-12-09:2026-12-10:17:30:30`, khác khóa cũ
- [ ] **Step 2: Viết test lỗi cho job:**
  - `runsWithVietnamTimeOnUtcClock`: đồng hồ ở `2026-12-07T23:30:30Z` → gửi tóm tắt của ngày 08/12
  - `noDuplicateAfterRestart`: chạy hai lần liên tiếp → gateway chỉ nhận 1 lần
  - `overrideCreatedAfterReminderSentNoResend`: nhắc buổi lặp đã gửi lúc 17:00; 17:05 sửa ghi chú của buổi đó (tạo override); chạy job lúc 17:06 → gateway không nhận thêm
  - `morningOncePerDayEvenIfTimeChanged`: đã gửi tóm tắt lúc 06:30; đổi `morningTime` thành 06:40 rồi chạy job lúc 06:40 → không gửi lại. Ngày hôm sau gửi lúc 06:40
  - `lateUpTo15MinStillSent`: đồng hồ nhảy tới 06:44 (server vừa tắt một lúc) → vẫn gửi tóm tắt; nhảy tới 06:46 → không gửi
  - `sendFailureDoesNotMarkSent`: `sendToAll` trả 0 hoặc ném lỗi → chưa ghi vào `sent_notification`, phút sau thử lại
- [ ] **Step 3:** Chạy test, kỳ vọng: FAIL. **Step 4:** Viết code. `@Scheduled(cron = "0 * * * * *", zone = "Asia/Ho_Chi_Minh")`; khoảng xét là `(now-15 phút, now]`, bỏ các key đã có trong `sent_notification`. **Step 5:** Chạy test, kỳ vọng: PASS.
- [ ] **Step 6: Commit** `feat(backend): nhắc việc, nhắc deadline và tóm tắt sáng`

### Task 13: Đưa lên Oracle, HTTPS, sao lưu, thử trên iPhone

> **Cập nhật 13/12/2026:** Oracle không tạo được máy free, Google Cloud đòi trả trước, nên đổi sang gói free Sandbox của Northflank. Một image duy nhất ([Dockerfile](../../../Dockerfile) ở gốc repo): Spring Boot trả cả API lẫn giao diện, Northflank lo HTTPS nên bỏ Caddy và DuckDNS. PostgreSQL là addon của Northflank. Sao lưu bằng cron job `pg_dump` đẩy lên repo GitHub riêng tư thay cho Object Storage. Manifest đổi tên thành `manifest.json`. Các bước làm theo [deploy/README.md](../../../deploy/README.md); phần dưới đây là bản gốc cho Oracle.

**Files:** Create `deploy/Dockerfile.backend` (multi-stage `maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre`), `deploy/Dockerfile.frontend` (`node:22` build → `caddy:2`), `docker-compose.yml` (db, backend, web), `Caddyfile`, `.env.example`, `backup.sh`, `restore-check.sh`, `README.md`

Mọi image đều có bản arm64, vì máy Ampere Always Free chạy ARM.

**Interfaces:**
- `.env.example` gồm: `DOMAIN`, `POSTGRES_PASSWORD`, `APP_USERNAME`, `APP_PASSWORD_HASH`, `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT` (dạng `mailto:` với email thật; Apple từ chối `localhost`), `OCI_BUCKET`.
- `Caddyfile`: `{$DOMAIN}` gửi `/api/*` sang `backend:8080`, phần còn lại phục vụ file tĩnh và trả `index.html` cho đường dẫn không có file. Riêng `sw.js` đặt `Cache-Control: no-cache`.
- **Chỉ Caddy mở cổng ra ngoài (80/443).** Trong `docker-compose.yml`, `backend` và `db` không có `ports:`; chúng chỉ nói chuyện với nhau và với Caddy trong mạng nội bộ của Docker. Lý do: backend tin `X-Forwarded-For` từ IP nội bộ (`server.forward-headers-strategy=native`) để khóa đăng nhập theo IP thật. Nếu cổng 8080 lộ ra Internet thì người ngoài vào thẳng được, bỏ qua Caddy và HTTPS. Security List và iptables cũng chỉ mở 80/443 (và 22 cho SSH).

- [ ] **Step 1:** Trên máy cá nhân chạy `docker compose -f deploy/docker-compose.yml up --build` với `DOMAIN=localhost`. Kỳ vọng: mở được `https://localhost`, đăng nhập được, thêm việc được.
- [ ] **Step 2:** Viết `backup.sh`: `pg_dump -Fc` → `oci os object put` lên bucket, tên `app-YYYY-MM-DD.dump`; chỉ giữ 3 bản trên máy ảo. Bucket đặt lifecycle rule xóa bản cũ quá 30 ngày. Cron chạy lúc 02:00 giờ VN. Viết `restore-check.sh`: tải bản mới nhất, khôi phục vào một container Postgres tạm, in số dòng của bảng `task`. Kỳ vọng: số dòng khớp với DB đang chạy.
- [ ] **Step 2b: Kiểm tra từ ngoài là cổng 8080 và 5432 không vào được.** Chạy từ một máy khác, không phải máy ảo (ví dụ máy cá nhân dùng 4G):
  - `curl -m 5 -sS http://<IP công khai>:8080/api/auth/me` → kỳ vọng: lỗi timeout hoặc `Connection refused`, **không** có mã HTTP nào.
  - `nc -zv -w 5 <IP công khai> 8080` và `nc -zv -w 5 <IP công khai> 5432` → kỳ vọng: thất bại.
  - `curl -sS -o /dev/null -w "%{http_code}" https://<DOMAIN>/api/auth/me` → kỳ vọng: `401` (đi qua Caddy thì vào được và vẫn đòi đăng nhập).
  - Trên máy ảo, `docker compose ps` → cột PORTS chỉ có dịch vụ `web` (Caddy) gắn `0.0.0.0:80` và `0.0.0.0:443`.
- [ ] **Step 3:** `README.md` hướng dẫn từng bước: tạo máy ảo Ampere, mở cổng 80/443 ở cả Security List lẫn iptables (không mở 8080, 5432), cài Docker, đặt bản ghi DuckDNS trỏ về IP công khai, điền `.env`, tạo mã băm mật khẩu và VAPID key, cài OCI CLI, cấu hình cron sao lưu, cách khôi phục. Ghi rõ rủi ro: máy ít dùng có thể bị Oracle thu hồi, nên bản sao lưu nằm trên Object Storage.
- [ ] **Step 4: Kiểm tra trên iPhone (iOS 17), làm tay theo danh sách:**
  1. Safari mở tên miền → Chia sẻ → Thêm vào MH chính → biểu tượng hiện tên "Hôm nay"
  2. Mở từ biểu tượng → đăng nhập → đóng hẳn app, mở lại thì vẫn vào thẳng
  3. Bấm + thì bàn phím hiện ngay; gõ tên, Enter, đã lưu. Bấm giờ thử: nhanh hơn ghi vào Ghi chú
  4. Cài đặt → Bật thông báo → nhận được "Đã bật thông báo"
  5. Tạo việc lúc giờ hiện tại + 32 phút → thông báo tới đúng phút, nội dung tiếng Việt; bấm vào thì mở app
  6. Tóm tắt sáng chỉ gửi một lần mỗi ngày (khóa `morning:{ngày}`), và hành vi này giữ nguyên. Cách thử:
     - **Nếu hôm nay chưa gửi** (ví dụ thử trước 06:30): Cài đặt → đổi giờ tóm tắt sang 2 phút sau → nhận được bản tóm tắt.
     - **Nếu hôm nay đã gửi rồi**: đổi giờ thì sẽ **không** nhận được gì nữa, đó là đúng thiết kế. Để thử lại, xóa khóa của hôm nay trên máy ảo:
       `docker compose exec db psql -U app -c "delete from sent_notification where key = 'morning:$(TZ=Asia/Ho_Chi_Minh date +%F)'"`,
       rồi đổi giờ tóm tắt sang 2 phút sau → nhận được bản tóm tắt. Lệnh này chỉ dùng để thử; app không có nút nào làm việc đó.
     - Thử xong, trả giờ tóm tắt về 06:30.
  7. Xoay màn hình, chỗ tai thỏ và thanh home không che nội dung
- [ ] **Step 5: Commit** `chore(deploy): Docker Compose, Caddy HTTPS, sao lưu Object Storage`
