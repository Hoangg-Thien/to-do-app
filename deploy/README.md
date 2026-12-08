# Triển khai "Hôm nay" lên Oracle Cloud (Always Free)

Máy ảo Ampere A1 chạy Docker Compose gồm ba dịch vụ: `db` (Postgres 16), `backend` (Spring Boot), `web` (Caddy: HTTPS + file tĩnh). Tên miền: `xoaitodo.duckdns.org`.

> **Không bấm "Upgrade to Pay As You Go"** nếu chưa muốn trả tiền. Hết 30 ngày Free Trial, tài nguyên Always Free vẫn chạy; tài nguyên trả phí bị tắt.

## Giới hạn Always Free cần giữ

| Tài nguyên | Giới hạn miễn phí | App dùng |
|---|---|---|
| Ampere A1 (`VM.Standard.A1.Flex`) | tổng 4 OCPU, 24 GB RAM | 1–2 OCPU, 6–12 GB |
| Boot/Block volume | tổng 200 GB | 1 boot volume mặc định (~47 GB) |
| Object Storage | 20 GB, ở home region | vài MB mỗi bản sao lưu, giữ 30 ngày |
| Băng thông ra | 10 TB/tháng | rất ít |
| Public IPv4 tạm (ephemeral) | miễn phí | 1 |

Chỉ tạo tài nguyên ở **home region** và luôn kiểm tra nhãn **"Always Free-eligible"** trên màn tạo.

**Rủi ro:** Oracle có thể thu hồi máy Always Free bị coi là "nhàn rỗi" (CPU, mạng và RAM đều dưới 20% trong 7 ngày). App này dùng rất ít tài nguyên, nên bản sao lưu được đẩy lên Object Storage, không chỉ để trên máy ảo. Chọn máy nhỏ (1 OCPU, 6 GB) thì tỉ lệ sử dụng cao hơn, ít bị coi là nhàn rỗi hơn.

## 1. Tạo máy ảo

Compute → Instances → **Create instance**:
- **Image:** Canonical Ubuntu 24.04 (bản aarch64 tự chọn khi chọn shape Ampere).
- **Shape:** Ampere → `VM.Standard.A1.Flex`, 1–2 OCPU, 6–12 GB.
- **Networking:** tạo VCN mới + public subnet, bật **Assign a public IPv4 address**.
- **SSH keys:** "Generate a key pair for me" và tải **private key** về (hoặc dán public key có sẵn).
- **Boot volume:** để mặc định.

Báo "Out of capacity" thì thử Availability Domain khác hoặc thử lại sau.

## 2. Mở cổng 80/443 (chỉ 80/443, không mở 8080 hay 5432)

1. Networking → VCN → Security Lists → Default Security List → **Add Ingress Rules**: Source `0.0.0.0/0`, TCP, Destination port `80`; thêm một dòng nữa cho `443`.
2. Trên máy ảo (Ubuntu của Oracle chặn mọi cổng trừ 22 bằng iptables):
   ```bash
   sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 80 -j ACCEPT
   sudo iptables -I INPUT 6 -m state --state NEW -p tcp --dport 443 -j ACCEPT
   sudo netfilter-persistent save
   ```

## 3. Cài Docker

```bash
ssh -i <private-key> ubuntu@<IP công khai>
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker ubuntu   # đăng xuất rồi SSH lại để có quyền
docker compose version
```

## 4. DuckDNS

Trên duckdns.org, sửa `xoaitodo` trỏ về IP công khai của máy ảo. Kiểm tra: `nslookup xoaitodo.duckdns.org` ra đúng IP.

## 5. Đưa code lên và điền `.env`

```bash
git clone <repo> hom-nay && cd hom-nay/deploy
cp .env.example .env && nano .env
```

- **Mật khẩu:** tạo mã băm BCrypt trên máy dev (thư mục `backend`):
  `./mvnw -q spring-boot:run "-Dspring-boot.run.arguments=hash-password <mật khẩu>"`.
  Dán vào `APP_PASSWORD_HASH='...'`, **giữ nháy đơn** vì mã băm có dấu `$`.
- **Khóa VAPID:** `npx web-push generate-vapid-keys`, điền `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`.
  - Tạo một lần và giữ nguyên: đổi khóa thì mọi máy đã bật thông báo phải bật lại.
  - `VAPID_SUBJECT=mailto:<email thật>`. Apple từ chối `localhost` hay email giả.
  - `VAPID_PRIVATE_KEY` là bí mật: không commit, không gửi qua chat.
- `POSTGRES_PASSWORD`: chuỗi ngẫu nhiên dài, ví dụ `openssl rand -base64 24`.

## 6. Chạy

```bash
docker compose up -d --build
docker compose ps        # chỉ "web" có cổng 0.0.0.0:80 và 0.0.0.0:443
docker compose logs -f web   # thấy "certificate obtained successfully" là có HTTPS
```

## 7. Kiểm tra từ ngoài: chỉ vào được qua Caddy

Chạy từ một máy khác, không phải máy ảo (ví dụ máy tính dùng 4G điện thoại):

```bash
curl -m 5 -sS http://<IP>:8080/api/auth/me      # phải lỗi timeout / refused, không có mã HTTP
nc -zv -w 5 <IP> 8080                           # phải thất bại
nc -zv -w 5 <IP> 5432                           # phải thất bại
curl -sS -o /dev/null -w "%{http_code}\n" https://xoaitodo.duckdns.org/api/auth/me   # 401
```

## 8. Sao lưu lên Object Storage

1. Storage → Buckets → **Create bucket** `hom-nay-backup`: Standard tier, không bật versioning, giữ Private.
   Vào bucket → Lifecycle Policy Rules → thêm rule **Delete**, objects cũ hơn **30 ngày**.
2. Cho máy ảo tự xác thực (không để khóa API của tài khoản trên máy):
   - Identity & Security → Domains → Default → **Dynamic groups** → tạo `hom-nay-vm`, rule:
     `instance.id = '<OCID của máy ảo>'`.
   - Identity & Security → **Policies** (ở root compartment) → tạo policy:
     `Allow dynamic-group hom-nay-vm to manage objects in tenancy where target.bucket.name = 'hom-nay-backup'`.
3. Cài OCI CLI trên máy ảo rồi chạy thử:
   ```bash
   sudo apt-get install -y pipx && pipx install oci-cli && pipx ensurepath   # SSH lại
   oci os ns get --auth instance_principal
   chmod +x backup.sh restore-check.sh && ./backup.sh && ./restore-check.sh   # phải in "KHỚP"
   ```
4. Cron (máy ảo chạy giờ UTC; 19:00 UTC = 02:00 giờ Việt Nam): `crontab -e`, thêm:
   ```
   0 19 * * * /home/ubuntu/hom-nay/deploy/backup.sh >> /home/ubuntu/backup.log 2>&1
   ```

### Khôi phục khi mất máy ảo

Tạo máy mới, làm lại các bước 1–6. Sau đó tải bản mới nhất từ bucket rồi khôi phục:

```bash
oci os object get --auth instance_principal --bucket-name hom-nay-backup --name app-YYYY-MM-DD.dump --file latest.dump
docker compose exec -T db pg_restore -U app -d thoigian --clean --if-exists --no-owner < latest.dump
docker compose restart backend
```

## 9. Cập nhật app

```bash
cd ~/hom-nay && git pull && cd deploy && docker compose up -d --build
```
