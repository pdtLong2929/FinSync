# PA5 Frontend — Nguyễn Phú Đạt (24120038)

| Assignment | Deliverable | Reviewer in the assignment |
| --- | --- | --- |
| PA5-13 | Android uses the PA5 ledger for wallets, transactions, budgets, savings and PDF/XLSX export. It includes the AI Financial Advisor and confirmation before applying a budget suggestion. | Nguyễn Lê Đức Nhật |
| PA5-14 | React/TypeScript Admin Web covers admin sign-in, user lock/unlock, default categories, exchange rates and statistics. The production bundle uses a same-origin PA5 API. | Nguyễn Lê Đức Nhật |
| PA5-15 | Frontend regression checks, fresh QA demo seed and handoff findings below. Reconcile these findings with the official Bug Report when the QA reviewer shares it. | Vương Đắc Gia Khiêm |
| PA5-Demo-4 | Group expense, smart debt simplification and Admin Web, 04:30–08:00 in the team demo. See the script below. | — |
| Cross-review | Verify Android displays PA5 BASIC analysis and lets the user review a proposed budget before applying it. Gemini provider verification belongs to the AI workstream. | Ngô Thái Hòa (collaboration) |

Performed by: Nguyễn Phú Đạt. Reviewed by and edited by: pending team confirmation.

## Handoff status

- Fresh QA baseline generated from `seed-pa5-demo.ps1`. Credentials are kept in
  the ignored PA5 runtime directory.
- Latest focused rerun passed 4 Android cases on Pixel 7 and 2 Admin Web cases
  on Edge. Android covered Demo-4 groups, budgets, savings, exports and BASIC
  advisor. Admin Web ran from the production build against the QA backend.
- The frontend feature branch is on GitHub. A local merge simulation with
  `origin/main` found no conflicts. The team still needs to review and merge it.
- Android production release requires the team's HTTPS URL and signing key.
  The official QA Bug Report was not found in the available repository refs.

## Frontend evidence for QA

These rows can be mapped to official case IDs by the QA Lead. The local identifiers
below are references for this handoff.

| Reference | Finding | Verified result |
| --- | --- | --- |
| FE-01 | Quick entry and reports previously used separate data sources. | A single PA5 expense of 67,890 ₫ appears in Overview, wallet activity and report transactions on Pixel 7. See commit `6b156c8e`. |
| FE-02 | An interrupted Excel stream could fail before the file picker opened. | One temporary interruption recovered automatically. Two interruptions showed a connection message, retained the month and allowed a successful manual retry. See commit `a40e736b`. |
| FE-03 | Login and transaction forms exposed actions unavailable in the Android PA5 flow. | Forgot password and personal category creation/style controls are hidden. Server category selection and BASIC analysis passed. See commit `e994e6b0`. |
| FE-04 | The Admin rate form accepted zero and excess decimal precision. | Client-side validation blocks both inputs. The production bundle passed live browser tests for admin access, lock/unlock, categories, rates and statistics. See commit `c6e37840`. |
| FE-05 | Generic accessibility labels made debts and shares hard to distinguish. | The Pixel 7 accessibility-tree test verified contextual payer and payee labels, focus events, the updated balance live region and confirmation text. Fresh runs with TalkBack gestures reached all three stages at 100% and 200% font size. Some focus events lacked a readable label in the QA log, and the audio recordings have not been verified by listening. See commit `e8cada1d`. |

## Demo-4 — lời thoại và thao tác

Chuẩn bị theo [runbook demo](PA5-15-DEMO.md). Mở sẵn Pixel 7 và Admin Web,
đăng nhập bằng tài khoản QA. Dùng nhóm mới từ seed cho mỗi lần chạy có ghi dữ liệu.

| Giờ toàn nhóm | Thao tác | Lời thoại |
| --- | --- | --- |
| 04:30–04:50 | Pixel 7 → Groups → Da Nang Weekend | “Em là Đạt, phụ trách frontend. Đây là nhóm đi Đà Nẵng gồm An, Linh và Minh. Hai khoản mở đầu đã nằm trên server, nên nhóm có thể tiếp tục nhập chi và đối chiếu số dư.” |
| 04:50–05:40 | Add group expense → Taxi to the hotel → 60.001 ₫ → Review split → Save | “Em thêm tiền taxi sáu mươi nghìn lẻ một đồng, An trả trước và cả ba chia đều. Bản xem trước cho thấy hai phần hai mươi nghìn và một phần hai mươi nghìn lẻ một. Tổng vẫn đúng sáu mươi nghìn lẻ một đồng. Em kiểm tra xong rồi lưu.” |
| 05:40–06:25 | Balances → Record payment → Partial payment → 10.000 ₫ → Confirm | “Ở Balances, các khoản chi được tổng hợp thành hai khoản cần trả, sáu mươi nghìn và một trăm năm mươi nghìn. Em ghi nhận mười nghìn đồng đã trả bên ngoài ứng dụng. Sau xác nhận, tổng nợ còn lại là hai trăm nghìn đồng và khoản vừa ghi xuất hiện trong lịch sử.” |
| 06:25–07:10 | Admin Web → Users → tìm tài khoản QA → Lock → Unlock | “Đây là cổng quản trị. Em tìm đúng tài khoản kiểm thử và xác nhận khóa. Trạng thái chuyển sang Locked. PA5 thu hồi phiên của tài khoản đó. Khi em mở khóa, trạng thái trở lại Active và tài khoản có thể đăng nhập lại.” |
| 07:10–07:50 | Exchange rates → USD → VND → 24.700 → Save → History | “Em cập nhật tỷ giá tham chiếu đô la Mỹ sang đồng Việt Nam thành hai mươi bốn nghìn bảy trăm. Bảng hiện hành hiển thị giá trị mới và lịch sử lưu lần cập nhật để đối chiếu.” |
| 07:50–08:00 | Chuyển cho Hòa | “Phần của em đã đi qua luồng chi nhóm đến quản trị hệ thống. Tiếp theo, em mời Hòa trình bày phân tích tài chính.” |

The windows budget 3:30 including input and transitions. The team still needs
to rehearse the full 15-minute presentation with each member speaking live.

## Reflective Report — individual contribution draft

Tôi phụ trách tích hợp giao diện Android với các API PA5 cho Ví, Giao dịch,
Ngân sách, Tiết kiệm và xuất báo cáo PDF/Excel. Tôi cũng tích hợp màn hình tư
vấn tài chính, kiểm tra kết quả BASIC và luồng xác nhận áp dụng ngân sách.
Tôi xây dựng Admin Web bằng React và TypeScript, rồi kiểm thử phân quyền,
khóa/mở khóa người dùng, danh mục và tỷ giá với backend PA5. Tôi chuẩn bị dữ
liệu QA và tổng duyệt phần chia chi tiêu nhóm, rút gọn nợ và quản trị để bàn
giao cho buổi demo.

## AI Usage Notes — individual handoff

| Work | AI-assisted tasks | Verification |
| --- | --- | --- |
| PA5-13 | Reviewed Android Retrofit integration and handled interrupted report downloads. | Live PA5 smoke tests, Pixel 7 file picker, and controlled one- and two-interruption Excel tests. |
| PA5-14 | Reviewed Admin Web release configuration and refined the Playwright rehearsal. | Production bundle audit and two browser cases against the isolated PA5 backend. |
| PA5-15 / Demo-4 | Reviewed UI gaps, improved Android accessibility labels, and drafted demo cues and this handoff. | Reran the focused PA5 suite on Pixel 7, checked Admin Web with Edge, and regenerated a private QA seed. |

Keep the full team AI Usage Notes and official QA case IDs with the group's
submission. The table above records only the frontend work verified here.
