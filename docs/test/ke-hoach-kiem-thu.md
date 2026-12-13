# Kế hoạch kiểm thử dự án FinSync

**Dự án:** FinSync — Group 04, CS300 / CSC13002, Fall 2026  
**Ngày lập:** 13/11/2026  
**Phiên bản:** 1.0  
**Cơ sở:** README.md, `specs/002-client-finance/spec.md`, `plan.md`, `quickstart.md`, các API contract và thiết kế cơ sở dữ liệu v1.0.

## 1. Mục tiêu và phạm vi

Kế hoạch này xác định các giai đoạn, người chịu trách nhiệm, thời điểm và chiến lược kiểm thử cho FinSync. Mục tiêu là bảo đảm hệ thống quản lý tài chính cá nhân và chi tiêu nhóm hoạt động đúng, bảo vệ dữ liệu người dùng, không tạo sai lệch sổ cái và có thể triển khai/demo ổn định.

Phạm vi kiểm thử gồm:

- Ứng dụng Android: tổng quan, ví, giao dịch, chuyển tiền, ngân sách, báo cáo, nhóm, chia chi phí, quyết toán, mục tiêu tiết kiệm và tư vấn AI.
- Backend Spring Boot và PostgreSQL: API, xác thực/phân quyền, quy tắc tài chính, giao dịch nguyên tử, lưu trữ và phục hồi dữ liệu.
- AI service FastAPI: xác thực nội bộ, kiểm tra đầu vào/đầu ra, bảo vệ dữ liệu và xử lý khi nhà cung cấp AI lỗi.
- Tích hợp liên dịch vụ, kiểm thử end-to-end, khả năng truy cập, hiệu năng và hồi quy.
- Các luồng tài khoản và quản trị hiện có được kiểm tra hồi quy khi thay đổi ảnh hưởng đến chúng; không thay thế phạm vi kiểm thử riêng của các phân hệ đó.

FinSync chỉ ghi nhận giao dịch và khoản thanh toán do người dùng thực hiện bên ngoài; hệ thống không giữ tiền hoặc tự chuyển tiền.

## 2. Trách nhiệm

| Thành viên | Vai trò trong dự án | Trách nhiệm kiểm thử |
|---|---|---|
| **Vương Đắc Gia Khiêm (QA Lead & DevOps Engineer)** | Điều phối QA/DevOps | Sở hữu kế hoạch và ma trận kiểm thử; chuẩn bị môi trường, dữ liệu và CI; viết/chạy kiểm thử API, tích hợp, E2E và hồi quy; quản lý lỗi, bằng chứng và báo cáo kết quả; xác nhận điều kiện phát hành/demo. |
| **Nguyễn Lê Đức Nhật (Backend Lead & Architecture)** | Backend và kiến trúc | Viết/chạy unit test cho service/domain; kiểm thử API, PostgreSQL, migration, phân quyền, đồng thời, tính nguyên tử và idempotency; sửa lỗi backend và hỗ trợ QA phân tích lỗi. |
| **Nguyễn Phú Đạt (UI/UX Designer & Frontend Lead)** | Android và tích hợp giao diện | Viết/chạy unit test, Compose UI test và kiểm thử thiết bị; xác nhận trạng thái loading/empty/error, biểu mẫu, khả năng truy cập và kết quả API được hiển thị chính xác. |
| **Ngô Thái Hòa (AI Feature Lead & Technical Documentation Lead)** | AI và tài liệu kỹ thuật | Viết/chạy test FastAPI, kiểm tra dữ liệu AI được tối thiểu hóa, kiểm thử phản hồi sai/lỗi/timeout và fallback; cập nhật hướng dẫn, test evidence và tài liệu kiểm thử AI. |
| **Phạm Định Tiểu Long (Group Leader / Project Manager / Scrum Master)** | Điều phối và nghiệm thu | Xác nhận yêu cầu và tiêu chí chấp nhận; sắp xếp thời gian kiểm thử trong sprint; tham gia UAT, đánh giá lỗi ảnh hưởng tiến độ và phê duyệt kết quả nghiệm thu/demo cùng nhóm. |

Người phát triển chịu trách nhiệm kiểm thử đơn vị cho phần mình viết. QA Lead điều phối kiểm thử độc lập, kiểm tra chéo các luồng tích hợp và không tự đánh dấu đạt chỉ dựa trên việc mã nguồn biên dịch thành công.

## 3. Các giai đoạn kiểm thử

Thời điểm dưới đây được xác định theo mốc dự án/sprint, không gắn với ngày lịch chưa được thống nhất. Các kiểm thử tự động chạy liên tục khi có pull request; kiểm thử thủ công tập trung ở cuối từng increment và trước demo/phát hành.

| Giai đoạn | Thời điểm thực hiện | Chịu trách nhiệm | Chiến lược kiểm thử và đầu ra |
|---|---|---|---|
| **1. Rà soát yêu cầu và thiết kế kiểm thử** | Trước khi bắt đầu mỗi user story/sprint; cập nhật khi spec, OpenAPI hoặc schema đổi | QA Lead chủ trì; PM xác nhận tiêu chí; Backend, Frontend và AI Lead rà soát phần liên quan | Chuyển yêu cầu và acceptance scenario thành ma trận truy vết yêu cầu–test; rà soát quy tắc tiền tệ, múi giờ, quyền truy cập, luồng lỗi và dữ liệu AI. Phân loại test theo rủi ro; chuẩn bị dữ liệu hợp lệ, không hợp lệ và biên. Đầu ra: test cases, tiêu chí vào/ra và rủi ro còn mở. |
| **2. Kiểm thử đơn vị và component** | Trong quá trình phát triển; chạy trước mỗi pull request và sau khi sửa lỗi | Backend Lead cho Java; Frontend Lead cho Kotlin/Compose; AI Lead cho Python; QA Lead thiết lập ngưỡng và theo dõi CI | Kiểm tra hàm/domain độc lập: độ chính xác tiền (VND không có phần lẻ, USD tối đa 2 chữ số), phép chia nhóm và phần dư, giới hạn ngân sách, phân bổ mục tiêu, tính ngày theo múi giờ, kiểm tra request/hash, xác thực schema AI, ánh xạ trạng thái giao diện. Dùng dữ liệu biên, lỗi và trường hợp hợp lệ; test không phụ thuộc dịch vụ bên ngoài. Đầu ra: unit/component tests chạy tự động và kết quả CI. |
| **3. Kiểm thử API và tích hợp** | Khi một endpoint/feature hoàn thành trên nhánh tích hợp; chạy lại sau thay đổi hợp đồng, migration hoặc luồng xác thực | QA Lead điều phối; Backend Lead thực thi API/DB; Frontend Lead kiểm tra tích hợp Android–API; AI Lead kiểm tra backend–AI service | Kiểm thử REST theo OpenAPI: mã HTTP, cấu trúc dữ liệu, validation, xác thực/phân quyền, lỗi và xung đột phiên bản. Tích hợp với PostgreSQL 16 qua migration thật; kiểm tra ràng buộc, rollback, thứ tự phân trang và quyền sở hữu. Kiểm tra retry cùng request ID chỉ tạo một hiệu ứng; reuse ID với payload khác phải conflict. Kiểm tra client gọi backend, không truy cập DB hoặc AI provider trực tiếp. |
| **4. Kiểm thử hệ thống và end-to-end** | Cuối mỗi increment có thể demo; chạy toàn bộ luồng trước nghiệm thu cuối | QA Lead chủ trì; Frontend/Backend/AI Lead hỗ trợ theo phân hệ; PM làm người dùng nghiệm thu | Chạy các hành trình đầu-cuối trên môi trường tích hợp: tạo ví → thu/chi → đối chiếu số dư; chuyển ví; ngân sách/báo cáo; tạo nhóm → chia khoản chi → tính nợ → ghi nhận quyết toán bên ngoài; mục tiêu tiết kiệm; tạo và xem phân tích AI. Bao gồm trường hợp hủy, mất mạng, timeout/retry, dữ liệu rỗng, dữ liệu không hợp lệ và truy cập trái quyền. Đối chiếu kết quả UI, API và ledger trong DB. |
| **5. Kiểm thử phi chức năng và rủi ro** | Liên tục theo từng increment có rủi ro; hoàn tất trước nghiệm thu/phát hành | QA Lead điều phối; Backend Lead phụ trách hiệu năng, bảo mật dữ liệu và khôi phục; Frontend Lead phụ trách accessibility; AI Lead phụ trách riêng tư AI | **Bảo mật/quyền riêng tư:** thử truy cập chéo người dùng/nhóm, tài nguyên đã archive, token/service key thiếu hoặc sai; xác nhận không ghi secret, raw invitation token, ghi chú hay ảnh biên nhận vào log/payload AI. **Hiệu năng:** đo end-to-end p95, mục tiêu đọc ≤2 giây và lưu tài chính đã xác nhận ≤3 giây. **Accessibility:** kiểm thử Compose semantics, TalkBack, Switch Access, phóng to chữ, độ tương phản theo WCAG 2.2 AA cho luồng chính. **Độ bền dữ liệu:** thử lỗi dịch vụ/DB và quy trình backup/restore; không chấp nhận mất giao dịch đã xác nhận. **AI:** thử timeout, output sai schema, không đủ dữ liệu và fallback có nhãn rõ ràng. |
| **6. UAT, hồi quy và kiểm tra phát hành/demo** | Sau khi các luồng chính đạt kiểm thử hệ thống; trước mỗi buổi demo hoặc đóng gói nộp bài | PM phê duyệt nghiệm thu; QA Lead phát hành báo cáo; toàn bộ lead sửa lỗi thuộc phần mình | PM và đại diện nhóm chạy checklist theo acceptance scenarios, dùng tài khoản/dữ liệu thử nghiệm. Chạy regression suite tập trung vào giao dịch tài chính, phân quyền, nhóm, retry, AI và các lỗi đã sửa. Kiểm tra build sạch, migration, cấu hình môi trường, CI và các bước quickstart. Đầu ra: danh sách pass/fail, lỗi còn mở, bằng chứng test và quyết định go/no-go. |

## 4. Ưu tiên kiểm thử theo rủi ro

1. **Rất cao — tính đúng đắn tài chính:** số dư chỉ lấy từ ledger; không trộn VND/USD; khoản chi nhóm và các phần chia phải cân bằng chính xác; chuyển tiền và ghi nợ quỹ nguyên tử; retry không nhân đôi; giao dịch đã xác nhận không bị mất.
2. **Rất cao — quyền riêng tư và phân quyền:** người dùng chỉ đọc/sửa dữ liệu của mình; thành viên chỉ truy cập nhóm hợp lệ; chỉ Owner được thao tác được giới hạn; biên nhận riêng tư; AI chỉ nhận dữ liệu tổng hợp cần thiết.
3. **Cao — tính đúng của quy trình:** undo giao dịch trong 7 giây; lọc/phân trang ổn định; ngân sách theo múi giờ tài khoản; quyết toán chỉ ghi sau khi thanh toán bên ngoài; lưu ý kiến AI cần xác nhận rõ ràng.
4. **Cao — độ tin cậy và trải nghiệm:** lỗi mạng không báo lưu thành công giả; draft được giữ khi validation lỗi; trạng thái empty/error rõ ràng; UI hỗ trợ công nghệ trợ năng.
5. **Trung bình — hiệu năng và vận hành:** đạt mục tiêu p95 đã nêu; migration và khôi phục được kiểm chứng; quy trình build/demo lặp lại được.

## 5. Môi trường và dữ liệu kiểm thử

- **Môi trường tích hợp:** Docker Compose với PostgreSQL 16; backend Spring Boot; AI service FastAPI; Android emulator và ít nhất một thiết bị Android thật trước demo. Dùng cấu hình riêng cho test, không sao chép secret production.
- **Dữ liệu:** tài khoản A/B để kiểm tra phân quyền; nhóm có Owner, thành viên có tài khoản và guest; ví VND/USD, ví lưu trữ giao dịch và ví đã archive; giao dịch biên về số tiền/ngày; khoản chi nhóm có số dư chia không đều; ngân sách qua ngưỡng; dữ liệu AI có đủ/thiếu lịch sử.
- **An toàn dữ liệu:** chỉ dùng dữ liệu tổng hợp/giả lập; không đưa thông tin cá nhân thật, token, mật khẩu, ảnh biên nhận thật hoặc API key vào test fixture, log hay báo cáo.
- **Duy trì dữ liệu lặp lại:** mỗi lượt test cần có bước seed/reset rõ ràng; test về thời gian phải cố định clock hoặc khai báo múi giờ; test đồng thời phải có thể chạy lặp lại và lưu log kết quả.

## 6. Điều kiện bắt đầu và hoàn tất

**Điều kiện bắt đầu:** yêu cầu/contract của feature được duyệt; build và môi trường tương ứng chạy được; dữ liệu test và tài khoản/role đã chuẩn bị; lỗi blocker của môi trường được ghi nhận.

**Điều kiện hoàn tất một increment:**

- Tất cả test case mức nghiêm trọng/cao trong increment có kết quả; các kiểm thử tự động liên quan chạy đạt.
- Không còn lỗi Critical/Blocker; lỗi Major còn lại phải có người phụ trách, mức ảnh hưởng và quyết định chấp nhận bằng văn bản của PM/nhóm.
- Các phép đối chiếu tài chính không sai lệch; không có lỗi phân quyền nghiêm trọng hoặc lộ dữ liệu nhạy cảm.
- Báo cáo kiểm thử ghi rõ phiên bản/commit, môi trường, kết quả, lỗi còn mở và bằng chứng cần thiết.

**Điều kiện go/no-go cho demo/phát hành:** các luồng P1 đã được kiểm thử end-to-end; không có giao dịch tài chính mất/nhân đôi; CI/build và smoke test đạt; các giới hạn hiệu năng, accessibility, backup/restore được đánh giá hoặc ghi rõ phần chưa kiểm chứng; PM và QA Lead đồng ý với danh sách rủi ro còn lại.

## 7. Quy trình quản lý lỗi và báo cáo

Mỗi lỗi cần có mã/tên ngắn, bước tái hiện, kết quả mong đợi/thực tế, mức độ nghiêm trọng, môi trường/commit, ảnh hoặc log đã loại bỏ dữ liệu nhạy cảm, người xử lý và trạng thái retest. QA Lead phân loại và theo dõi; người phụ trách phân hệ sửa lỗi; người phát hiện hoặc QA Lead retest và chạy regression liên quan. Lỗi ảnh hưởng số dư, quyền truy cập hoặc tính riêng tư được ưu tiên chặn demo/phát hành cho tới khi xử lý hoặc có quyết định ngoại lệ được ghi nhận.

## 8. Tài liệu tham chiếu

- `README.md` — tổng quan hệ thống, kiến trúc và phân công thành viên.
- `specs/002-client-finance/spec.md` — user stories, acceptance scenarios và tiêu chí thành công.
- `specs/002-client-finance/plan.md` và `research.md` — công nghệ, kiến trúc và chiến lược kiểm thử.
- `specs/002-client-finance/quickstart.md` — build, test tự động và hành trình end-to-end.
- `specs/002-client-finance/contracts/` — hợp đồng API client và AI service.
- `specs/002-client-finance/data-model.md` và `database_design.md` — quy tắc ledger, quyền sở hữu và ràng buộc dữ liệu.
