# Gửi mã khôi phục FinSync qua Gmail API

Chỉ chủ tài khoản Gmail gửi thư cần cấp quyền. Người dùng Android nhập email đã đăng ký và dán mã nhận được vào ô Reset token. Ưu tiên dùng một Gmail riêng cho FinSync.

1. Trong [Google Cloud](https://console.cloud.google.com/apis/library/gmail.googleapis.com), chọn hoặc tạo dự án FinSync rồi bật Gmail API.
2. Mở [Google Auth Platform](https://console.cloud.google.com/auth/overview). Điền tên ứng dụng và email hỗ trợ. Với Gmail cá nhân chọn External. Nếu đang Testing, thêm địa chỉ Gmail gửi thư vào Audience → Test users. Trong Data Access thêm đúng phạm vi `https://www.googleapis.com/auth/gmail.send`.
3. Trong Clients, tạo OAuth client loại Web application. Thêm chính xác `https://developers.google.com/oauthplayground` vào Authorized redirect URIs. Lưu Client ID và Client secret ở nơi riêng tư.
4. Mở [OAuth Playground của Google](https://developers.google.com/oauthplayground/). Trong biểu tượng bánh răng chọn Use your own OAuth credentials, điền Client ID và Client secret. Chọn Offline và yêu cầu Consent. Ở Step 1 nhập phạm vi gmail.send đầy đủ như bước 2, chọn Authorize APIs, đăng nhập Gmail gửi thư và đồng ý cấp quyền. Ở Step 2 chọn Exchange authorization code for tokens. Dùng Refresh token. Không dùng Access token ngắn hạn.
5. Trong Render → finsync-api → Environment, thêm bốn biến cùng lúc và lưu để triển khai lại.

| Biến | Giá trị |
| --- | --- |
| GMAIL_CLIENT_ID | Client ID ở bước 3 |
| GMAIL_CLIENT_SECRET | Client secret ở bước 3 |
| GMAIL_REFRESH_TOKEN | Refresh token ở bước 4 |
| GMAIL_SENDER | Địa chỉ Gmail đã cấp quyền ở bước 4 |

Không đưa thông tin bí mật vào Git, APK, ảnh chụp hay chat. Không cần mật khẩu Gmail. Nếu thiếu biến GMAIL_REFRESH_TOKEN, backend dùng cơ chế SMTP cũ, mặc định không gửi thư trên Render.

6. Dùng tài khoản thử nghiệm của bạn trên FinSync và chọn Forgot password. Kiểm tra cả thư rác. Dùng mã mới nhất trong 30 phút để đặt mật khẩu mới, đăng nhập lại và kiểm tra mã cũ không còn dùng được. Thông báo trên ứng dụng không xác nhận Gmail đã gửi thành công. Nếu không nhận thư, kiểm tra Render Logs tìm dòng Gmail password reset delivery failed.

Với OAuth External ở trạng thái Testing, [Google giới hạn refresh token còn 7 ngày](https://developers.google.com/identity/protocols/oauth2#expiration). Trước khi sử dụng lâu dài, xem xét điều kiện xuất bản và xác minh của Google, chuyển sang In production khi đủ điều kiện rồi cấp quyền lại và thay refresh token trên Render. Khi thu hồi quyền hoặc thay đổi mật khẩu Gmail, có thể cần cấp lại token.
