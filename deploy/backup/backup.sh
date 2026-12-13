#!/bin/sh
# Sao lưu DB vào file thoigian.sql trong một repo GitHub riêng tư; mỗi đêm một commit nếu dữ liệu có đổi.
# Dạng SQL thuần nên git chỉ lưu phần khác nhau: lịch sử commit giữ được mọi bản cũ mà repo vẫn nhỏ.
# Biến môi trường (đặt trên Northflank):
#   DATABASE_URL   chuỗi kết nối postgresql://... (alias của POSTGRES_URI từ addon)
#   BACKUP_REPO    ví dụ github.com/<tên>/hom-nay-backup
#   GITHUB_TOKEN   fine-grained token, chỉ quyền Contents: Read and write trên đúng repo đó
set -eu
: "${DATABASE_URL:?thiếu DATABASE_URL}" "${BACKUP_REPO:?thiếu BACKUP_REPO}" "${GITHUB_TOKEN:?thiếu GITHUB_TOKEN}"

# Token đi trong header, không nằm trong URL, để không lộ ra log khi git báo lỗi
auth=$(printf 'x-access-token:%s' "$GITHUB_TOKEN" | base64 | tr -d '\n')
git_() { git -c http.extraHeader="Authorization: Basic $auth" -c user.name=hom-nay-backup -c user.email=backup@hom-nay.invalid "$@"; }

dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT
git_ clone --quiet --depth 1 "https://$BACKUP_REPO.git" "$dir"

# Khóa \restrict cố định: mặc định mỗi lần một khóa ngẫu nhiên, file luôn khác nên đêm nào cũng phải commit
pg_dump --no-owner --no-privileges --restrict-key=homnaybackup "$DATABASE_URL" > "$dir/thoigian.sql"

# Ngày giờ Việt Nam (UTC+7, không có giờ mùa hè); image không có dữ liệu múi giờ
vn=$(date -u -d "@$(( $(date +%s) + 7 * 3600 ))" '+%Y-%m-%d %H:%M')
cd "$dir"
git_ add thoigian.sql
if git_ diff --cached --quiet; then
  echo "$vn: dữ liệu không đổi, không cần commit"
  exit 0
fi
git_ commit --quiet -m "Sao lưu $vn"
git_ push --quiet origin HEAD:main
echo "$vn: đã sao lưu $(wc -c < thoigian.sql) byte"
