#!/usr/bin/env bash
# Chạy ở MÁY CÁ NHÂN: thử khôi phục một bản sao lưu vào Postgres tạm và in số dòng các bảng chính.
# Cách dùng: ./restore-check.sh <đường dẫn thoigian.sql>   (lấy từ repo sao lưu, git clone về)
set -euo pipefail
file=${1:?Cách dùng: ./restore-check.sh <đường dẫn thoigian.sql>}
trap 'docker rm -f hom-nay-restore-check >/dev/null 2>&1 || true' EXIT

docker run -d --name hom-nay-restore-check -e POSTGRES_PASSWORD=check -e POSTGRES_DB=thoigian postgres:16 >/dev/null
until docker exec hom-nay-restore-check pg_isready -U postgres -d thoigian >/dev/null 2>&1; do sleep 1; done
sleep 2
docker exec -i hom-nay-restore-check psql -q -v ON_ERROR_STOP=1 -U postgres -d thoigian >/dev/null < "$file"
docker exec hom-nay-restore-check psql -U postgres -d thoigian -c \
  "select (select count(*) from task) as task, (select count(*) from series) as series, (select count(*) from label) as label, (select count(*) from day_note) as day_note"
echo "Khôi phục được. So các con số với app đang chạy."
