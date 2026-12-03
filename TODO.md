# HelpDesk · Đề 03

## 4.1 · Intern
- [x] Đọc mã nguồn, cấu hình, dữ liệu H2 và test gốc.
- [x] I1 — Khởi động, chạy test gốc và đóng gói JAR.
- [x] I2 — B1, mới nhất trước, trùng thời gian thì ID giảm.
- [x] I3 — B2, kiểm tra các bước chuyển trạng thái.
- [x] I4 — B3, ghi và xoá resolvedAt đúng lúc.

## 4.2 · Fresher
- [x] F1–F2 — Phân công, đổi người và kiểm tra lỗi.
- [x] F3–F4 — Giờ tròn, ngưỡng SLA và thứ tự.
- [x] F5 — Thống kê đủ nhóm kể cả nhóm trống.
- [x] F6–F7 — Chạy test riêng cho tính năng mới.

## 4.3 · Junior
- [x] J1–J2 — Triage, prompt và bài viết từ H2.
- [x] J3 — Chuẩn hoá kết quả và lọc bài viết.
- [x] J4–J5 — JSON, retry, timeout, lỗi 400/502/503.
- [x] J6 — Cấu hình khoá và kiểm tra tệp trước khi nộp.
- [x] JA1 — Cache 10 phút.
- [x] JA2 — Thử lại khi gặp 429.
- [x] JA3 — Test với LLM giả.
- [x] JA4 — Tách dữ liệu khách khỏi chỉ dẫn và kiểm tra kết quả.

## 4.4 · Báo cáo và nộp bài
- [x] Ghi bằng chứng sửa lỗi, prompt và kết quả kiểm thử.
- [x] Kiểm tra test, bootJar, Git và Gradle Wrapper lần cuối.
- [x] Điền thông tin sinh viên và 7 dòng nhật ký.
- [ ] I5 — Người làm bài đọc lại và xác nhận quyết định, cách kiểm chứng và nhận xét thực tế.
- [ ] Người làm bài commit, push và kiểm tra GitHub trước hạn.

## Kết quả kiểm tra cục bộ

- `.\gradlew.bat test bootJar --rerun-tasks` đạt 21/21 (2 gốc, 8 ticket, 11 AI). Không sử dụng API key thật.
- Chạy JAR trên localhost. Danh sách ticket, bài viết, SLA và thống kê trả 200. Tạo rồi phân công chuyển OPEN sang IN_PROGRESS, đọc lại thấy email viết thường. Triage với JSON rỗng trả 400.
- Giữ nguyên TuKiemTraTest, Gradle Wrapper và dữ liệu mẫu. Git bỏ qua .env. Không tìm thấy tiền tố khoá Gemini hoặc Groq trong các tệp đã theo dõi và tệp mới.

## Gợi ý thông điệp commit

- `fix: sửa thứ tự ticket, chuyển trạng thái và thời gian giải quyết`
- `feat: thêm phân công, theo dõi SLA và thống kê ticket`
- `feat: tích hợp triage, kiểm tra phản hồi và thử lại khi LLM lỗi`
- `test: kiểm tra API ticket và triage bằng LLM giả`
- `docs: cập nhật nhật ký AI và tiến độ đề 03`
