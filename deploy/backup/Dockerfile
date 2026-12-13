# Job sao lưu chạy mỗi đêm trên Northflank: pg_dump rồi đẩy lên một repo GitHub riêng tư.
# Northflank build: Dockerfile path /deploy/backup/Dockerfile, build context / (gốc repo).
# Dùng image postgres:16 để pg_dump đúng bản 16 như DB (pg_dump bản mới hơn sinh lệnh mà Postgres 16 không hiểu).
FROM postgres:16-alpine
RUN apk add --no-cache git
COPY deploy/backup/backup.sh /backup.sh
USER postgres
ENTRYPOINT ["sh", "/backup.sh"]
