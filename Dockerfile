# Một image duy nhất cho Northflank: Spring Boot trả cả API (/api) lẫn giao diện (bản build của frontend).
# Northflank build file này thẳng từ GitHub: Dockerfile path /Dockerfile, build context / (gốc repo).

FROM node:22 AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ .
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS app
WORKDIR /src
COPY backend/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY backend/src src
# Giao diện vào classpath:/static, Spring Boot tự trả ở "/"
COPY --from=web /web/dist src/main/resources/static
# Test cần Docker (Testcontainers) nên chạy trên máy dev, không chạy trong lúc build image
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 app
COPY --from=app /src/target/thoigian-*.jar /app/app.jar
USER app
EXPOSE 8080
# Vừa gói 512 MB RAM của Northflank (đo thực tế khoảng 250-300 MB). Hết bộ nhớ thì thoát để Northflank khởi động lại,
# không treo nửa sống nửa chết. Đổi được bằng biến môi trường JAVA_TOOL_OPTIONS trên Northflank.
ENV JAVA_TOOL_OPTIONS="-Xmx192m -Xss512k -XX:MaxMetaspaceSize=128m -XX:ReservedCodeCacheSize=32m -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
