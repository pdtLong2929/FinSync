# FinSync — BẢNG CHIA TASK LÀM PA5 (SPRINT 5) — GROUP 04

> **Nguyên tắc chia việc:** Toàn bộ phần đã hoàn thành ở **PA1 → PA4** *(tài liệu PA1–PA4, Use Cases, C4 diagrams, Auth/Profile, Personal UI, Group Expense Management & Smart Debt Simplification)* **giữ nguyên, không làm lại**. Bảng dưới đây **chỉ chia đúng các công việc mới cần làm cho PA5-2026**.

---

## 1. TỔNG HỢP 4 NHÓM VIỆC PHẢI LÀM TRONG PA5

1. **Mục A — Testing (25đ | Rubric 30đ):**
   * **Test Plan** theo cấu trúc `rup_tstpln.dot` (5 phần bắt buộc).
   * **Test Cases** theo mẫu `test-cases template-v1.1.xlsx` (+ `.md/.pdf`): chọn **tối thiểu 5 Use Cases** (bắt buộc có tính năng **AI**), mỗi UC **tối thiểu 10 test cases → ≥ 50 test cases**; **review & sửa lại** test cases do Spec Kit từng sinh ở PA3/PA4.
   * **Test Execution & Bug Report** theo mẫu `test-report template-v1.1.xlsx` (+ `.md/.pdf`): chạy test thật, ghi `Case ID / Date / Pass-Fail / Actual Result`, bắt buộc có **Bug Report** (log lỗi đã tìm & sửa) và **Test Summary**.
2. **Mục B — Hoàn thiện app & Live Demo 15 phút (100đ | Rubric 110đ):**
   * Hoàn thiện nốt phần còn thiếu trên `src/` so với thiết kế để chạy đủ tính năng khi demo: nối **Personal/Budget/Savings/Report Backend** (hiện Mobile mới chạy local fixture cho phần này), code **AI Advisor** (`src/ai-service` + nối Mobile), code **Admin Web** (`src/admin-web` + `AdminController`).
   * **Live Demo 15 phút** (không cần slide): **cả 5 thành viên đều phải thuyết trình/demo**.
3. **Mục C — Reflective Report (5đ | Rubric 20đ):**
   * Viết 5 mục: *Team experience*, *Spec Kit experience*, *AI tools usage*, *SDLC feedback*, và *Individual contributions* (mỗi người viết **3–5 câu**).
4. **Mục D — Đóng gói nộp bài (`PA5-Group04.zip` < 20MB):**
   * Lấy các bản PA1–PA4 đã làm sẵn (chỉ cập nhật nhẹ phần nào thay đổi sau khi code xong PA5), gộp chung với tài liệu PA5 (`.md` + `.pdf`), dòng 3 vai trò (`Performed by | Reviewed by | Edited by`), AI log của PA5, Git log, Spec Kit, và full `src/` (bỏ `node_modules`, `venv`, `build`, `target`).

---

## 2. CHIA TASK CHI TIẾT CHO 5 THÀNH VIÊN

### 👤 1. PHẠM ĐÌNH TIỂU LONG (Leader / PM — 24120087)
* **Vai trò PA5:** Quản lý Jira/Scrum PA5, chủ trì **Reflective Report**, tổng hợp AI log PA5, kiểm tra đồng bộ & đóng gói `PA5-Group04.zip`, demo mở đầu.

| Mã Task | Việc cần làm cho PA5 | Reviewer |
| :---: | :--- | :---: |
| **PA5-01** | **Quản lý Sprint 5 & Jira:** Lên board Jira PA5, chia mốc deadline, nhắc tiến độ và họp review trước ngày demo. | Ngô Thái Hòa |
| **PA5-02** | **Viết Reflective Report (Mục C):** Viết phần *Team experience*, *AI tools usage*, ghép bài *Spec Kit & SDLC feedback* của Hòa, và gom đủ 5 đoạn *Individual contributions* (3–5 câu/người). | Vương Đắc Gia Khiêm |
| **PA5-03** | **Cập nhật AI Usage PA5:** Gom prompt log phát sinh trong giai đoạn làm PA5 của 5 bạn để nối tiếp vào `AI-Usage-Notes`. | Vương Đắc Gia Khiêm |
| **PA5-04** | **Kiểm tra & Đóng gói `PA5-Group04.zip`:** Kiểm tra dòng 3 vai trò cho các file PA5, xuất `.md` → `.pdf`, gom PA1–PA4 (đã có) + PA5 + `src/` (lọc bỏ file build rác) thành `PA5-Group04.zip` `< 20MB`. | Toàn đội |
| **PA5-Demo-1** | **Demo Live (1–2 phút đầu):** Trình bày *Brief Introduction* (Problem statement, Product position, Target users) + mở màn luồng Auth/Profile. | — |
| *Review chéo* | Review Test Plan (của Hòa) và Bug Report (của Khiêm). | — |

---

### 👤 2. NGÔ THÁI HÒA (AI Feature Lead & Tech Writer — 24120051)
* **Vai trò PA5:** Làm tính năng **AI Financial Advisor**, viết **Test Plan**, viết phần phân tích **Spec Kit & SDLC feedback** cho Reflective Report, cập nhật nhẹ mô tả/sơ đồ cho khớp code mới.

| Mã Task | Việc cần làm cho PA5 | Reviewer |
| :---: | :--- | :---: |
| **PA5-05** | **Code AI Financial Advisor (`src/ai-service/`):** Hoàn thiện FastAPI (`port 8001`) + gọi Gemini API cho chức năng phân tích chi tiêu tháng, phát hiện bất thường và gợi ý ngân sách (ẩn danh dữ liệu theo `BR-AI-01`). | Nguyễn Lê Đức Nhật |
| **PA5-06** | **Viết Test Plan (Mục A):** Soạn `test-plan.md` & `.pdf` theo mẫu `rup_tstpln.dot` đủ 5 mục bắt buộc *(Objectives & Scope, Features to be tested, Environment & Tools, Schedule & Responsibilities, Entry & Exit criteria)*. | Phạm Đình Tiểu Long |
| **PA5-07** | **Viết Reflective Report (phần C.2 & C.4):** Viết phần đánh giá *Spec Kit experience* (ưu/nhược điểm kèm ví dụ thực tế trong dự án) và *SDLC feedback* (góp ý cải thiện quy trình/PA của môn học). | Phạm Đình Tiểu Long |
| **PA5-08** | **Cập nhật delta tài liệu PA4 → PA5:** Cập nhật phần Tech Stack / C4 / Use Case nếu có thêm controller hoặc service mới ở PA5 để không bị lệch khi nộp gói tổng. | Nguyễn Lê Đức Nhật |
| **PA5-Demo-2** | **Demo Live (2–3 phút):** Trình bày tính năng **AI Financial Advisor** chạy thật trên app + hỗ trợ giải thích Spec Kit workflow. | — |
| *Review chéo* | Review bộ Test Cases (đặc biệt các case kiểm thử AI) của Khiêm. | — |

---

### 👤 3. NGUYỄN LÊ ĐỨC NHẬT (Backend Lead — 24120403)
* **Vai trò PA5:** Bổ sung phần **Backend API còn thiếu** (do PA3–PA4 mới có Auth/User/Group/Debt, chưa có Backend cho Personal Wallets/Transactions/Budget/Savings/Reports/Admin/AI Proxy), fix bug Backend, và trình bày phần **Technical Overview** khi Demo.

| Mã Task | Việc cần làm cho PA5 | Reviewer |
| :---: | :--- | :---: |
| **PA5-09** | **Spec Kit & DB Migration (`V4+`):** Bổ sung spec/contract nhanh cho các bảng & API mới (`wallets`, `transactions`, `budgets`, `savings_goals`, `exchange_rates`). | Ngô Thái Hòa |
| **PA5-10** | **Code Backend Personal, Budget, Savings & Export:** Viết Controllers/Services/Repos cho Ví cá nhân, Giao dịch & Sync, Ngân sách (cảnh báo 80%/100%), Tiết kiệm, và Xuất báo cáo PDF/Excel. | Vương Đắc Gia Khiêm |
| **PA5-11** | **Code Backend Admin & AI Proxy:** Viết `AdminController` (Lock/Unlock user, Category mặc định, Tỷ giá, Thống kê) và `AiAdvisorController` (gọi sang `ai-service:8001` của Hòa). | Ngô Thái Hòa |
| **PA5-12** | **Fix Bug Backend:** Sửa các lỗi Backend phát sinh khi Khiêm chạy bộ 50+ test cases. | Vương Đắc Gia Khiêm |
| **PA5-Demo-3** | **Demo Live (3–4 phút):** Demo luồng **Personal Wallets, Transactions, Budget Alerts** + trình bày **Technical Overview (2–3 phút cuối)** về Tech stack, C4 & Spec Kit. | — |
| *Review chéo* | Review tích hợp API trên Mobile và Admin Web của Đạt. | — |

---

### 👤 4. NGUYỄN PHÚ ĐẠT (Frontend Lead — 24120038)
* **Vai trò PA5:** Nối API thật cho các màn hình Mobile đã có từ PA3, làm UI cho **AI Advisor** + **Admin Web** (`src/admin-web/`), fix bug giao diện, chuẩn bị dữ liệu sạch để demo.

| Mã Task | Việc cần làm cho PA5 | Reviewer |
| :---: | :--- | :---: |
| **PA5-13** | **Nối API & Hoàn thiện Mobile (`src/mobile/`):** Thay dữ liệu local fixture ở các màn Wallets, Transactions, Budgets (80%/100%), Savings, Reports Export bằng Retrofit API của Nhật; thêm tab/màn hình **AI Financial Advisor**. | Nguyễn Lê Đức Nhật |
| **PA5-14** | **Code Admin Web (`src/admin-web/`):** Dựng React + TypeScript Admin Web cho `UC-ADM-01..04` (Login Admin, Lock/Unlock user, Quản lý Categories mặc định, Tỷ giá VND/USD, Thống kê). | Nguyễn Lê Đức Nhật |
| **PA5-15** | **Fix Bug Frontend & Chuẩn bị Data Demo:** Fix các bug UI/UX trong Bug Report; tạo sẵn bộ tài khoản & dữ liệu mẫu đẹp để Demo Live không bị lỗi/khựng. | Vương Đắc Gia Khiêm |
| **PA5-Demo-4** | **Demo Live (3–4 phút):** Demo trọn vẹn luồng **Group Expense & Smart Debt Simplification** + **Admin Web Portal**. | — |
| *Review chéo* | Hỗ trợ test giao diện AI của Hòa. | — |

---

### 👤 5. VƯƠNG ĐẮC GIA KHIÊM (QA Lead & DevOps — 24120342)
* **Vai trò PA5:** Chịu trách nhiệm chính **Mục A (Test Cases + Test Execution + Bug Report)** — phần chiếm điểm tài liệu lớn nhất của PA5 (25–30đ), chạy Docker full-stack & xuất Git log, và điều phối demo + tổng duyệt.

| Mã Task | Việc cần làm cho PA5 | Reviewer |
| :---: | :--- | :---: |
| **PA5-16** | **Thiết kế & Tinh chỉnh Test Cases (≥ 50 TCs):** Chọn **5–6 Use Cases** (gồm Personal Wallet/Txn, Budget 80%/100%, Group/Debt, Savings/Report, **AI Advisor**, Admin), mỗi UC **10+ test cases** điền vào `test-cases template-v1.1.xlsx` (+ bản `.md/.pdf`). **Bắt buộc review & chỉnh sửa** các test cases Spec Kit đã sinh ở PA3–PA4 (thêm edge cases, sửa expected result). | Ngô Thái Hòa |
| **PA5-17** | **Chạy Test & Viết Bug Report:** Test tay toàn bộ 50–60 TCs trên app thật; ghi `Date`, `Pass/Fail`, `Actual Result`; điền `test-report template-v1.1.xlsx` (+ `.md/.pdf`) gồm **Test Summary** và **Bug Report** (ghi ít nhất các lỗi đã phát hiện & fix trước bản cuối, link rõ với Case ID). | Phạm Đình Tiểu Long |
| **PA5-18** | **Docker Compose Full & Git Log:** Bật đủ service trong `docker-compose.yml` (`postgres`, `backend`, `ai-service`, `admin-web`) chạy 1 lệnh cho buổi Demo; xuất `git-log.txt` & ảnh commit history tới PA5. | Nguyễn Lê Đức Nhật |
| **PA5-Demo-5** | **Demo Live (2–3 phút) & Điều phối Rehearsal:** Demo **Savings Goals, Analytics Export PDF/Excel & Mở DB/Docker kiểm chứng**; tổ chức cả nhóm chạy thử kịch bản 15 phút ít nhất 2 lần. | — |
| *Review chéo* | Chạy kiểm tra API mới của Nhật trước khi Đạt nối UI. | — |

---

## 3. ĐỀ XUẤT 5–6 USE CASES CHO BỘ TEST CASES (MỤC A)

*(Yêu cầu đề: ≥ 5 Use Cases × ≥ 10 Test Cases = ≥ 50 TC, bắt buộc test tính năng AI và refine testcase của Spec Kit)*

1. **UC1 — Personal Wallets & Transactions (`UC-CLI-02/04`):** 10 TCs *(tạo ví, thu/chi, lọc, upload hóa đơn, sync offline)*.
2. **UC2 — Budget Planning & 80%/100% Alerts (`UC-CLI-08`):** 10 TCs *(tạo budget, chạm 80%, vượt 100%, nhập số âm/trùng)*.
3. **UC3 — Group Expense & Smart Debt Simplification (`UC-CLI-11/12` — *Refine từ Spec Kit PA4*):** 10 TCs *(chia lẻ 1đ, tổng % ≠ 100%, rút gọn nợ vòng, idempotency `requestId`)*.
4. **UC4 — Savings Goals & Export Reports (`UC-CLI-09/SAV`):** 10 TCs *(nạp/rút mục tiêu tiết kiệm, filter báo cáo, xuất PDF/Excel không lỗi font)*.
5. **UC5 — AI Financial Advisor (`UC-AI-01/03` — *Bắt buộc*):** 10 TCs *(phân tích chi tiêu tháng, cảnh báo bất thường, kiểm tra payload không lộ PII, không tự áp dụng budget khi chưa Confirm, fallback khi AI timeout)*.
6. **UC6 — Admin Web Portal (`UC-ADM-01..04` — *Refine từ Spec Kit PA3*):** 10 TCs *(quyền ADMIN vs 403 User thường, Lock user thu hồi JWT ngay, archive category có giao dịch, chỉnh tỷ giá)*.

---

## 4. KỊCH BẢN LIVE DEMO 15 PHÚT (5/5 NGƯỜI CÙNG DEMO)

| Thời gian | Phần trình bày | Người phụ trách | Nội dung thao tác trên màn hình |
| :---: | :--- | :---: | :--- |
| `0:00 – 01:30` | **1. Brief Introduction** | **Long** | Nêu nhanh bài toán, định vị sản phẩm, đối tượng người dùng + mở app đăng nhập/profile. |
| `01:30 – 04:30` | **2a. Personal, Budget & Savings** | **Nhật** | Tạo ví → Nhập giao dịch chạm cảnh báo Budget 80%/100% → Nạp mục tiêu tiết kiệm. |
| `04:30 – 08:00` | **2b. Group, Debt & Admin Web** | **Đạt** | Tạo nhóm → Chia tiền lẻ → Xem gợi ý rút gọn nợ & xác nhận trả nợ → Mở Admin Web khóa user/chỉnh tỷ giá. |
| `08:00 – 10:30` | **2c. AI Financial Advisor** | **Hòa** | Bấm AI phân tích tháng → Xem cảnh báo bất thường & gợi ý ngân sách từ Gemini → Bấm Confirm áp dụng budget. |
| `10:30 – 12:30` | **2d. Reports Export & DB Check** | **Khiêm** | Xem biểu đồ thống kê → Export PDF/Excel mở kiểm tra → Mở PostgreSQL/Docker kiểm chứng dữ liệu lưu thật. |
| `12:30 – 15:00` | **3. Technical Overview** | **Nhật** *(+ Hòa)* | Trình bày nhanh Tech stack, sơ đồ C4 và cách áp dụng Spec Kit. |
