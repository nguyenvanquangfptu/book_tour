# Booking Tour

Ứng dụng đặt tour du lịch trực tuyến: backend Spring Boot, frontend React, database PostgreSQL.

## Cần cài sẵn

* Java 21
* Node.js 22 trở lên (kèm npm)
* Maven 3.9 (hoặc dùng `mvnw` có sẵn trong `backend/`)
* Docker Desktop, để chạy PostgreSQL

## Chạy trên máy

### 1. Database

Ở thư mục gốc:

```bash
docker compose up -d
```

PostgreSQL chạy ở cổng `5435`, database `booktour_db`. Tài khoản và mật khẩu nằm trong `docker-compose.yml`.

Không cần import SQL: Flyway tự tạo bảng khi backend khởi động lần đầu (`backend/src/main/resources/db/migration/`). Thay đổi schema thì thêm file migration mới, không sửa file đã chạy.

### 2. Backend (cổng 8082)

Tạo file cấu hình `backend/.env` từ file mẫu (bỏ qua nếu đã có):

```bash
cp backend/.env.example backend/.env
```

Sửa `DB_PASSWORD` cho khớp `docker-compose.yml`, đặt `ADMIN_PASSWORD` cho tài khoản quản trị (được tạo ở lần chạy đầu), rồi chạy:

```bash
mvn -f backend/pom.xml spring-boot:run
```

Các khóa dưới đây có thể để nguyên giá trị mẫu, ứng dụng vẫn chạy nhưng tính năng tương ứng sẽ không hoạt động:

| Biến | Tính năng |
|---|---|
| `GOOGLE_CLIENT_ID` | Đăng nhập Google |
| `CLOUDINARY_*` | Upload ảnh |
| `PAYOS_*` | Thanh toán |
| `BREVO_*` | Gửi email |

Nếu dùng đăng nhập Google, thêm `http://localhost:5173` vào *Authorized JavaScript origins* của Client ID.

PayOS không gọi webhook được tới `localhost`. Trạng thái thanh toán được cập nhật khi trình duyệt quay về trang kết quả, hoặc bởi lượt đối soát chạy 30 phút một lần.

#### Dữ liệu mẫu (tùy chọn)

Database mới chưa có tour nào. Sau khi backend đã chạy lần đầu, nạp 12 tour kèm lịch khởi hành 90 ngày tới và 2 mã giảm giá:

```bash
docker cp scripts/sample-data.sql booktour-db:/tmp/sample-data.sql
docker exec booktour-db psql -v ON_ERROR_STOP=1 -U postgres -d booktour_db -f /tmp/sample-data.sql
```

Khởi động lại backend sau khi nạp, vì danh sách bộ lọc được nhớ tạm tối đa 1 giờ. Chạy lại file không tạo trùng, chỉ thêm những ngày khởi hành còn thiếu.

### 3. Frontend (cổng 5173)

```bash
cp frontend/.env.example frontend/.env
```

```bash
npm --prefix frontend install
```

```bash
npm --prefix frontend run dev
```

Mở http://localhost:5173.

## Kiểm tra

Test backend (dùng H2 trong bộ nhớ, không cần database):

```bash
mvn -f backend/pom.xml test
```

Kiểm tra kiểu và build frontend:

```bash
npm --prefix frontend run build
```

## Công nghệ

* **Backend:** Java 21, Spring Boot 3.3 (Web, Data JPA, Security, Validation), JWT, Flyway, PostgreSQL 16, Bucket4j, Thymeleaf
* **Frontend:** React 19, TypeScript, Vite, React Router, TanStack Query, Zustand, Axios, i18next, Recharts, SweetAlert2, jsPDF
* **Dịch vụ ngoài:** Google OAuth, Cloudinary, PayOS, Brevo

## Lưu ý khi sửa code

Không xóa dòng `TimeZone.setDefault(UTC)` trong `BookingTourApplication`: các cột thời gian là `TIMESTAMPTZ` và được ánh xạ sang `LocalDateTime`, chỉ đúng khi JVM chạy ở UTC.
