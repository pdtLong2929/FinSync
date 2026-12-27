# FinSync trên Render Free

Dùng cho thử nghiệm với dữ liệu giả. Một web service chạy Spring Boot, giao diện quản trị và FastAPI nội bộ. Redis dùng Render Key Value Free, có thể mất dữ liệu khi khởi động lại. PostgreSQL dùng Neon riêng. Không nhập thông tin ngân hàng thật.

1. Trên Neon tạo project Free ở Singapore, chọn Connect, tắt Pooling để Flyway dùng kết nối trực tiếp. Dùng database mới riêng cho FinSync.
2. Trên Render chọn New → Blueprint, kết nối GitHub và chọn nhánh final-production, tệp render.yaml. Kiểm tra cả hai dịch vụ đều Free trước khi xác nhận. Nếu workspace đã dùng Key Value Free, dừng để tái cấu hình, tránh tạo gói trả phí.
3. Nhập biến bí mật trong Render, không lưu vào Git hoặc gửi qua chat.

| Biến | Giá trị |
| --- | --- |
| DB_URL | jdbc:postgresql://HOST/neondb?sslmode=verify-full với HOST và tên database thật trên Neon |
| DB_USERNAME | Role trên Neon |
| DB_PASSWORD | Mật khẩu role Neon |
| GEMINI_API_KEY | Khóa Google AI Studio. Có thể đặt thêm GEMINI_MODEL nếu cần |

Để gửi mã khôi phục, vào Render → finsync-api → Environment, thêm đồng thời BREVO_API_KEY (khóa API trong Brevo → SMTP & API → API keys & MCP) và FINSYNC_MAIL_FROM (địa chỉ người gửi đã xác minh trong Brevo → Senders). Chọn lưu và triển khai lại. Không dùng SMTP key. Nếu bỏ qua bước này, hệ thống không gửi email.

Dùng tài khoản thử của bạn để kiểm tra Forgot password. Nhập mã mới nhất trong vòng 30 phút, đặt mật khẩu mới rồi đăng nhập lại. Nếu không nhận được thư, kiểm tra thư rác, nhật ký giao dịch Brevo và Render Logs với cụm Brevo password reset delivery failed.

Nếu cần tài khoản admin đầu tiên, đặt FINSYNC_BOOTSTRAP_ADMIN_EMAIL và FINSYNC_BOOTSTRAP_ADMIN_PASSWORD trong Environment của web service. Sau khi tạo thành công, gỡ hai biến rồi deploy lại.

4. Kiểm tra URL Render thật tại /actuator/health và trang quản trị tại /. Thử đăng ký, đăng nhập và AI với dữ liệu mẫu. Kiểm tra log và bộ nhớ khi có nhiều thiết bị. Không đưa khóa dịch vụ vào APK.
5. Đặt ANDROID_HOME trỏ tới SDK 37 (Build Tools 37.0.0), dùng JDK 25 và đặt FINSYNC_KEYSTORE trỏ tới đường dẫn tuyệt đối của khóa ký riêng ở ngoài Git. Truyền hostname thật cho scripts/build-online-apk.sh, không thêm /api/v1. Không cần chạy Docker Compose hoặc Caddy trên Render.
