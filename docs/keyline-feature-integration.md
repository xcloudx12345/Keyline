# Keyline: mở rộng tính năng, giữ bản sắc

Goal: đưa các tính năng tương ứng của Gboard Pro vào Keyline bằng triển khai độc lập,
ưu tiên chất lượng gõ tiếng Việt và tính tương thích z2term.
Users and use: người dùng hiện tại trên Android; gõ một dòng, compact và full.

## Must have

- Giữ one-row/compact, magnifier, glide tiếng Việt, Telex/VNI/Predict; gợi ý tốt nhất ở giữa.
- Giữ đường gửi phím hiện tại của Keyline. Không chuyển cơ chế dispatch/hook Gboard.
- Sửa z2term/context, đếm một–mười, tiếp/theo, dấu câu, tâm Space và ẩn nhanh trước.
- Chỉ duyệt từ lạ qua Add/Review. Từ đã duyệt không bị tự sửa khi gõ đúng.
- Mở rộng đầy đủ nhóm tính năng trong bảng; theo dõi từng mục, không dùng UI giả thay engine.
- AI/voice có trải nghiệm tương ứng Gboard Pro theo câu trả lời người dùng: voice có dấu câu,
  chỉnh lời và giữ chỉnh tay; proofreading, tone, dịch. Cho phép backend online hỗ trợ chính thức.
  Kết nối backend/model cần kiểm tra khả dụng thực tế và cấu hình trên thiết bị.

## Constraints

Repo /tmp/keyline-next; nhánh feat/keyline-suggestions-glide-polish; PR #3 không merge.
Chỉ GitHub Actions chạy build, test và tạo APK. Giữ nguyên worktree /tmp/keyline-work.
Nguồn tham khảo ghim commit 3e352b84eda5d5f50a05cea1da43af9150837db1; xem gboard-pro-analysis.md.
Mã và tài nguyên Keyline độc lập; không đưa APK, mô hình/từ điển Google hay cơ chế vượt
kiểm tra chữ ký vào sản phẩm. Ngôn ngữ phản hồi và trải nghiệm chính: tiếng Việt.

## Danh mục theo dõi

| Nhóm | Hiện trạng / phần cần làm | Điều kiện nghiệm thu |
| --- | --- | --- |
| Nhập liệu cơ bản | Đang sửa 6 regression; thêm UI tests | Glide terminal, context, punctuation, Space, hide đều qua test |
| Dự đoán/cụm/tự sửa | Có bigram/trigram; thiếu coverage và cụm composing | “tiếp theo”, “sáu bảy tám”, “quan tâm”; benchmark hội thoại/tin tức |
| Từ điển cá nhân | Có Add/Review và persistence | Duyệt rõ ràng, bảo vệ từ, không học lệnh/rác; undo đúng |
| Clipboard text | Có pin/history; bổ sung thời hạn/dung lượng/xóa nhóm | 1h/24h/7d/30d/Never; tùy chọn100 mục; nhãn đúng thời hạn |
| Đồng bộ clipboard | Có listener; thêm foreground refresh | Không mất copy do OEM; không lưu sensitive/incognito |
| Clipboard ảnh/screenshot | Mới | Gửi content URI đúng quyền, capture mới, chống trùng, có opt-in |
| OCR/camera | Mới, cần engine OCR | Scan từ ảnh/camera ra văn bản tiếng Việt; kết quả xem trước |
| Emoji | Có recent/skin tone/search; thêm Frequent, sizing | Thứ tự đúng sau đổi chế độ; không lấn ứng viên giữa; fallback offline |
| GIF/sticker/quick insert | Cần provider và UI | Tìm/chèn đúng kiểu nội dung được editor hỗ trợ; fallback rõ ràng |
| Voice | Mới, engine/permission | Partial/final không nhân đôi; dấu câu; sửa lời; hủy/dừng/ẩn/rotate đúng |
| AI writing | Mới, backend chính thức | Proofread, Professional/Casual/Concise/Emotive; preview trước thay |
| Dịch | Mới | Dịch văn bản chọn/đang soạn; chọn đích; giữ vùng thay hợp lệ |
| Undo/redo | Có backspace undo và deleted-word undo | Lịch sử hữu hạn, thu hồi học, không thay editor/cursor khác |
| Toolbar/toolbox | Mới theo mockup, không chiếm strip | Truy cập nhóm tính năng; có thể sắp xếp; trạng thái engine rõ |
| Ẩn/thu gọn | Đang thêm | Full có nút; strip/compact vuốt xuống trên gợi ý, không đụng vuốt số |
| Theme/AMOLED/Monet | Đã có nền tảng; mở rộng palette/shape | Giữ phong cách Keyline, tương phản tốt, preview trực tiếp |
| Rung/popup/animation | Đã có nền tảng | Đúng thiết lập, hỗ trợ tắt animation; không ép rung |
| Đổi case/chọn/đổi ngôn ngữ | Có cơ bản; cần hoàn thiện | Unicode đúng; không lặp locale+layout; giữ Telex/VNI khác nhau |
| Một tay/floating/split/resize | Mới | Layout/hit target đồng bộ; không phá strip hoặc insets |
| Accessibility | Cần virtual nodes cho Canvas | Đọc đúng key/candidate/action, focus ổn định qua đổi panel |
| Settings | Có nhóm màn hình; bổ sung các nhóm mới | Preview giữ trạng thái; async cũ không đè phiên mới; back đúng |
| Cập nhật ứng dụng | Mới | Kiểm tra release, thông báo tùy chọn, tải/cài qua Android; xác minh file |
| Backup/restore | Đã có; mở rộng lựa chọn mới | Giữ schema cũ; reset/restore các lựa chọn mới đúng |

## Done when

Từng mục có bằng chứng thực thi phù hợp, full Actions xanh tại HEAD cuối, APK được kiểm tra,
benchmark không bị mô tả vượt dữ liệu. Tính năng cần service/model chỉ được ghi hoàn thành
sau khi provider thực sự hoạt động; không tuyên bố chuyển được engine Gboard từ feature flags.

## Pieces (build order)

1. Regression đang đỏ + Space/hide + bảo vệ từ; CI, APK.
2. Clipboard/emoji/undo và nền settings/toolbox; CI, APK.
3. Corpus nguồn cố định và benchmark hai miền; đối chiếu baseline; CI.
4. Voice/OCR/AI/dịch theo khả năng backend; kiểm tra tích hợp và vòng đời.
5. Layout nâng cao/accessibility/update; CI và kiểm tra thiết bị.

## Mockup

[keyline-features-preview.html](keyline-features-preview.html) là preview tĩnh cho bố cục.
Những nút AI/voice trong preview chỉ minh họa vị trí, chưa phải tính năng chạy.

## Open questions

- Không còn câu hỏi thiết kế chặn nhóm1/2. Cấu hình tài khoản/model cho AI sẽ nhập trên máy,
  không yêu cầu người dùng dán khóa bí mật vào hội thoại.
