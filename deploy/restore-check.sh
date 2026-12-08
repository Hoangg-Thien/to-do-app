#!/usr/bin/env bash
# Thử khôi phục bản sao lưu mới nhất vào một Postgres tạm, so số dòng bảng task với DB đang chạy.
set -euo pipefail
cd "$(dirname "$0")"
OCI_BUCKET=$(grep -E '^OCI_BUCKET=' .env | cut -d= -f2-)
tmp=$(mktemp -d)
trap 'docker rm -f hom-nay-restore-check >/dev/null 2>&1 || true; rm -rf "$tmp"' EXIT

latest=$(oci os object list --auth instance_principal --bucket-name "$OCI_BUCKET" --prefix app- --all \
  --query 'sort_by(data, &name)[-1].name' --raw-output)
echo "Bản mới nhất: $latest"
oci os object get --auth instance_principal --bucket-name "$OCI_BUCKET" --name "$latest" --file "$tmp/latest.dump" >/dev/null

docker run -d --name hom-nay-restore-check -e POSTGRES_PASSWORD=check -e POSTGRES_DB=thoigian postgres:16 >/dev/null
until docker exec hom-nay-restore-check pg_isready -U postgres -d thoigian >/dev/null 2>&1; do sleep 1; done
sleep 2
docker exec -i hom-nay-restore-check pg_restore -U postgres -d thoigian --no-owner < "$tmp/latest.dump"

restored=$(docker exec hom-nay-restore-check psql -U postgres -d thoigian -tAc 'select count(*) from task')
live=$(docker compose exec -T db psql -U app -d thoigian -tAc 'select count(*) from task')
echo "Số dòng task: bản khôi phục = $restored, DB đang chạy = $live"
[ "$restored" = "$live" ] && echo "KHỚP" || echo "LỆCH (có thể do thêm/xóa việc sau lúc sao lưu)"
