#!/usr/bin/env bash
# Sao lưu DB lên Object Storage. Cron trên máy ảo (giờ UTC): 0 19 * * *  = 02:00 giờ Việt Nam.
# Giữ 3 bản trên máy; bucket có lifecycle rule tự xóa bản cũ quá 30 ngày.
set -euo pipefail
cd "$(dirname "$0")"
OCI_BUCKET=$(grep -E '^OCI_BUCKET=' .env | cut -d= -f2-)
name="app-$(TZ=Asia/Ho_Chi_Minh date +%F).dump"
mkdir -p backups

docker compose exec -T db pg_dump -U app -d thoigian -Fc > "backups/$name.tmp"
mv "backups/$name.tmp" "backups/$name"
# Máy ảo tự xác thực (instance principal), không cần để khóa API của tài khoản trên máy
oci os object put --auth instance_principal --bucket-name "$OCI_BUCKET" --file "backups/$name" --name "$name" --force >/dev/null

ls -1t backups/app-*.dump | tail -n +4 | xargs -r rm --
echo "Đã sao lưu $name"
