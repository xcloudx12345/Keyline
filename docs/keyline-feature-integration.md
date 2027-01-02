# Keyline: mở rộng tính năng, giữ bản sắc

Phạm vi hiện tại (thu gọn theo yêu cầu ngày 2027-01-02): hoàn thiện phần gõ,
dự đoán/tự sửa tiếng Việt, clipboard văn bản, emoji và undo trong Keyline.
Đào sâu Laban Key từ APK/source giải biên dịch sẵn có để hiểu cơ chế cốt lõi;
triển khai độc lập, giữ tương thích z2term. Phạm vi này thay thế mục tiêu mở rộng
đầy đủ Gboard Pro trước đó.
Users and use: người dùng hiện tại trên Android; gõ một dòng, compact và full.

Mốc đã kiểm chứng và việc còn dang dở: [keyline-pending.md](keyline-pending.md).
Các ghi chú CI cũ bên dưới là lịch sử, không thay thế trạng thái tại mốc bàn giao.

## Must have

- Giữ one-row/compact, magnifier, glide tiếng Việt, Telex/VNI/Predict; gợi ý tốt nhất ở giữa.
- Giữ đường gửi phím hiện tại của Keyline. Không chuyển cơ chế dispatch/hook Gboard.
- Sửa z2term/context, đếm một–mười, tiếp/theo, dấu câu, tâm Space và ẩn nhanh trước.
- Chỉ duyệt từ lạ qua Add/Review. Từ đã duyệt không bị tự sửa khi gõ đúng.
- Ưu tiên các nhóm cốt lõi; không mở rộng theo danh sách cờ Gboard Pro.
- Giữ voice đã có; provider/microphone trên thiết bị vẫn cần xác minh.
- Gác AI viết lại/proofread/tone, dịch, OCR/camera, clipboard ảnh, GIF/sticker,
  layout một tay/floating/split, updater và mở rộng theme/toolbox. Không thêm
  dependency/model/UI cho các nhóm này trong đợt hiện tại.

## Constraints

Repo /tmp/keyline-next; nhánh feat/keyline-suggestions-glide-polish; PR #3 không merge.
Chỉ GitHub Actions chạy build, test và tạo APK. Giữ nguyên worktree /tmp/keyline-work.
Nguồn tham khảo ghim commit 3e352b84eda5d5f50a05cea1da43af9150837db1; xem gboard-pro-analysis.md.
Mã và tài nguyên Keyline độc lập; không đưa APK, mô hình/từ điển Google hay cơ chế vượt
kiểm tra chữ ký vào sản phẩm. Ngôn ngữ phản hồi và trải nghiệm chính: tiếng Việt.

## Danh mục theo dõi

| Nhóm | Hiện trạng / phần cần làm | Điều kiện nghiệm thu |
| --- | --- | --- |
| Nhập liệu cơ bản | Đã qua 9 regression trong CI 53235379508; full gate tiếp tục theo HEAD | Glide terminal, context, punctuation, Space, hide đều qua test |
| Dự đoán/cụm/tự sửa | Có bigram/trigram; thiếu coverage và cụm composing | “tiếp theo”, “sáu bảy tám”, “quan tâm”; benchmark hội thoại/tin tức |
| Từ điển cá nhân | Có Add/Review và persistence | Duyệt rõ ràng, bảo vệ từ, không học lệnh/rác; undo đúng |
| Clipboard text | Đã triển khai thời hạn, 30/100 mục và xóa giữ ghim/tất cả; chờ full CI | 1h/24h/7d/30d/Never; tùy chọn100 mục; nhãn đúng thời hạn |
| Đồng bộ clipboard | Đã thêm foreground refresh có chống unhide/làm mới tuổi; chờ full CI | Không mất copy do OEM; không lưu sensitive/incognito |
| Emoji | Đã thêm Frequent, lưu số lượt và đổi thứ tự; giữ recent/skin tone/search; sizing còn mở | Thứ tự đúng sau đổi chế độ; không lấn ứng viên giữa; fallback offline |
| Voice | Đã nối Android SpeechRecognizer, quyền micro và panel preview; đang kiểm tra Actions/thiết bị | Partial/final không nhân đôi; dấu câu; sửa lời; hủy/dừng/ẩn/rotate đúng |
| Undo/redo | Đã qua 9 test trong CI 53264202609; chờ full gate | Lịch sử hữu hạn, thu hồi học, không thay editor/cursor khác |
| Toolbar/toolbox | Giữ menu hiện có cho clipboard/undo/redo/settings/voice | Không thêm nhóm công cụ nâng cao |
| Ẩn/thu gọn | Đang thêm | Full có nút; strip/compact vuốt xuống trên gợi ý, không đụng vuốt số |
| Theme/AMOLED/Monet | Giữ nền tảng hiện có; gác mở rộng palette/shape | Giữ phong cách Keyline, tương phản tốt, preview trực tiếp |
| Rung/popup/animation | Đã có nền tảng | Đúng thiết lập, hỗ trợ tắt animation; không ép rung |
| Đổi case/chọn/đổi ngôn ngữ | Có cơ bản; cần hoàn thiện | Unicode đúng; không lặp locale+layout; giữ Telex/VNI khác nhau |
| Accessibility | Ghi nhận thiếu virtual nodes; gác hạng mục lớn riêng | Đọc đúng key/candidate/action, focus ổn định qua đổi panel |
| Settings | Có nhóm màn hình; bổ sung các nhóm mới | Preview giữ trạng thái; async cũ không đè phiên mới; back đúng |
| Backup/restore | Đã có; mở rộng lựa chọn mới | Giữ schema cũ; reset/restore các lựa chọn mới đúng |

## Done when

Các mục cốt lõi đang làm có bằng chứng thực thi phù hợp, full Actions xanh tại HEAD cuối,
APK được kiểm tra, benchmark không bị mô tả vượt dữ liệu. Các mục đã gác không là
điều kiện nghiệm thu đợt này. Phân tích Laban phân biệt rõ mã Java quan sát được,
ranh giới native và phần chưa biết; không chép mã/từ điển riêng vào Keyline.

## Pieces (build order)

1. Regression đang đỏ + Space/hide + bảo vệ từ; CI, APK.
2. Clipboard/emoji/undo và nền settings/toolbox; CI, APK.
3. Corpus nguồn cố định và benchmark hai miền; đối chiếu baseline; CI.
4. Phân tích sâu đường gợi ý/tự sửa/ngữ cảnh Laban từ source sẵn có.
5. Áp dụng phần hữu ích độc lập trong Keyline; CI, APK; giữ UI một dòng/compact.

## Mockup

[keyline-features-preview.html](keyline-features-preview.html) là preview tĩnh cho bố cục.
Preview không thực thi tính năng. Các công cụ AI/dịch/OCR/layout nâng cao đã gỡ khỏi preview.

## Evidence update — 2027-01-02

- CI 53234409476: 336 tests,9 lỗi trước sửa.
- CI 53235379508: 341 tests,9 lỗi ban đầu đã qua;4 regression mới clipboard/emoji
  còn đỏ như dự kiến;1 kỳ vọng chiều rộng autofill cần chừa nút ẩn, đã cập nhật.
- HEAD 278cf846 triển khai nhóm clipboard/emoji; chưa dùng kết quả CI cũ để nhận là xanh.
- CI 53236089646: 341 tests, 3 lỗi clipboard đều nhận 0 mục. Báo cáo HTML
  (SHA-256 ZIP `33a9be0853aa998e3c58d8a626c4ddf3e2be7fc3ddfd8a3a80d0d3609a532d76`)
  đối chiếu `RunningKeyboard` cho thấy test trộn giờ thật với giờ Robolectric của service.
  Đã đổi ba phép đo sang `ShadowSystemClock.currentTimeMillis()`; chờ Actions xác nhận.
- Thời hạn clipboard ban đầu vẫn1 giờ để giữ lựa chọn riêng tư hiện có; có đủ tùy chọn24h/7d/30d/giữ tới khi xóa.
- Voice/AI/OCR/dịch/GIF, layout nâng cao, undo/redo nhiều bước, accessibility và updater
  **chưa hoàn thành**; không suy chúng đã chạy từ mockup hoặc từ cờ của repo tham khảo.
- CI 53263271213 tại 49fdea75: 350 tests, ba lỗi clipboard đã qua; sáu lỗi
  còn lại là các hành vi undo/redo mới chưa triển khai (đúng lượt đỏ trước thay đổi).
- Đang thêm lịch sử chỉnh sửa tối đa 32 bước / 262.144 ký tự lưu trong RAM,
  gộp composing thành từng từ, hoàn tác lượt học và khôi phục vùng chọn.
  Chỉ áp dụng cho editor trả toàn bộ extracted text tối đa 16.384 ký tự; xóa lịch sử
  khi đổi editor, đóng bàn phím hoặc điều hướng. Không phát undo văn bản vào PTY,
  không giữ lịch sử ở trường mật khẩu/incognito. Chưa nhận là hoàn tất trước full CI.
- CI 53264202609 tại 32b05efb: 352 tests, 9 test lịch sử chỉnh sửa đều qua;
  chỉ 2 test menu mới đỏ đúng vì menu chưa có. Đã thêm các mục clipboard,
  undo, redo và settings vào giữ bánh răng / giữ Shift của compact; chờ full gate.
- CI 53265436466 tại 1f17443f: hai test chuẩn bị corpus đỏ do thiếu hàm
  `prepare_corpora`; đang triển khai lọc, dedupe và held-out trước train.
  Tatoeba v2023-04-12 tải được 24.445 câu; ALT v20191206 là 18.088 câu.
  Nguồn mới ghim SHA-256; bản thử nghiệm trọng số 2/4/8 nằm ngoài app assets.
  Workflow đo cùng tập news/chat cho baseline đã loại overlap và ba variant.
  Chưa chọn/trộn variant vào bản cài; chỉ chọn khi đủ quality/latency/size gate.

## Open questions

- Không có cấu hình backend/model mới trong phạm vi thu gọn.

## Voice integration checkpoint — 2027-01-02

- CI 53272357713 tại 4e0c6f8: 358 tests, sáu test VoiceDraft đỏ do lớp chưa tồn tại.
  352 test cũ tiếp tục qua; không dùng lượt đỏ làm bằng chứng voice đã chạy.
- Đã triển khai VoiceDraft + VoiceInput + SpeechRecognizer thực, permission Activity,
  vi-VN/en-US/es-ES, partial/final, dấu câu, xóa từ cuối/thay lời, dừng/hủy,
  giới hạn bản nháp và timeout chờ kết quả cuối.
- Giữ bánh răng/Shift compact để mở Voice. Mở panel không thu âm; có trạng thái
  thiếu service/quyền/mạng. Chỉ chèn sau thao tác Chèn, qua đường paste Keyline.
  Snapshot và thế hệ editor chặn chèn bản nháp vào editor đã đổi; lifecycle đóng recorder.
- Đã thêm test controller và tích hợp IME cho stale callback, chỉnh tay,
  trường riêng tư, editor switch, undo và terminal. Chưa xác nhận xanh trước Actions.
- Khả năng nhận giọng thực và sửa bằng bàn phím mềm trong panel IME cần kiểm tra
  trên thiết bị; chưa tuyên bố tương đương toàn bộ trải nghiệm Gboard.

- CI 53293056920 tại 628ac8ed: build debug/release, lint và benchmark xanh;
  HTML xác nhận368 tests,0 lỗi,0 skip. Có16 test giọng nói mới (draft/controller/IME).
  APK tải từ artifact18463474390, SHA256
  b5685ff715bac8066246b80ab2de142a6ae7706ebd88e9e2f2775e303a1e4d61.
  Đây là bằng chứng mô phỏng tích hợp, chưa phải thu âm trên thiết bị.
- Đang chọn corpus w4 đã đo cho bản cài; thêm kiểm tra asset trùng recipe,
  gate chất lượng/độ trễ/dung lượng, chữ ký APK và bước commit dữ liệu đã qua CI.
  Chưa dùng lượt xanh trước thay đổi để xác nhận corpus mới đã đóng gói.

- CI53293813010 tại ba00cc2:368 tests,5 lỗi về vị trí “chào” và cụm composing.
  Không đạt promotion; data-persistence chưa chạy. Thử variant w4a32 (authored32)
  và hai cụm composing có dữ liệu, giữ nguyên các test hành vi cũ.
- Bổ sung bàn phím sửa preview riêng trong panel voice: không đổi InputConnection
  của app, có Telex/VNI, vùng chọn, Shift và xóa grapheme Unicode. Chờ Actions.

- CI53294448350 tại0369fe3:374 tests,2 lỗi; sáu test mới cho bàn phím sửa bản nháp
  và timeout voice đều qua. w4a32 khôi phục “chào” trong top3 engine, nhưng cụm
  “chào bạn” từ hạng3 chiếm chỗ của từ đơn. Đã giữ từ đơn thứ3 khi cụm của nó
  được thêm; có regression model nhỏ độc lập. Giữ nguyên expectation hiện có.
- Đang kiểm tra đổi case theo codepoint/combining mark, vùng chọn ngược và ký tự
  mở rộng (ß→Ss/SS); tắt transition/theme fade khi hệ thống tắt animator.

- CI53295260974 tại10909509:377 tests,0 lỗi/skip; build/lint, corpus gate,
  so sánh model đóng gói và chữ ký APK đều qua. Actions đã commit dữ liệu tại
  cdb5ffff. w4a32: news/chat next-top3 19,55%/45,60%, accent top1 75,60%/90,85%,
  p95 CI 0,361547/0,355127ms; model2.050.697byte. Không suy ra độ trễ điện thoại.
- Sửa lỗi nhãn provenance do biến vòng lặp bị che (ends.txt thay tên variant),
  thêm test offline cho đủ bốn recipe và bật so sánh asset đã commit vô điều kiện.
  File model giữ nguyên; lần CI tiếp theo xác nhận byte tái tạo ở HEAD cuối.
- Voice, draft keyboard, Unicode case và reduced motion đã qua CI mô phỏng;
  microphone/provider và cảm giác thao tác trên điện thoại chưa được xác nhận.
  Các nhóm AI/OCR/media/layout/accessibility/updater vẫn là công việc mở.

- Byte check tại CI53296227387 bắt được metadata w8 ghi ngưỡng3/5 dù pruning
  thực tế7/9. Sửa đúng theo diff CI, không đổi mô hình; CI53296461123 đã qua
  strict asset comparison và đang chạy full gate.
- Kiểm tra panel IME phát hiện vùng touch/insets vẫn dựa vào typing view đang GONE.
  Đã tính theo frame công cụ, xử lý Back lần đầu đóng sửa/lần sau đóng panel,
  đóng recorder khi tạo lại input view; có regression đo touch region thực sau layout.
- CI 53296461123 tại 17d79e0 kết thúc đỏ ở latency gate: w4a32 news p95
  1,373383ms so với baseline 0,325881ms. Build/test/lint và byte comparison đã qua;
  không có APK được promote từ lượt này. Giữ nguyên giới hạn 20%, quality và size gate.
- CI 53299254875 tại 5318f5a: 379 tests, chỉ hai regression mới về vùng chạm
  panel và tái tạo input view thất bại. Bản sửa vô hiệu hóa cả callback chèn của
  panel đã đóng bằng generation riêng, không thay InputConnection hoặc đường paste.
- Đang kiểm tra heap top-k cho dự đoán tiếng Việt: không sắp xếp cả 20.000 từ
  mỗi lần lấy vài gợi ý; giữ posterior, thứ tự khi bằng điểm, học và từ đã chặn.
  Chỉ nhận hiệu quả sau phép đo và full gate ở Actions của commit mới.

## Phạm vi thu gọn — 2027-01-02

- Đã gỡ đợt OCR thử nghiệm: activity, engine, menu, camera provider, mô hình vie,
  thư viện Tesseract, instrumentation test và job emulator chỉ phục vụ OCR.
- CI 53302163591 của đợt OCR có 390 test qua nhưng lint đỏ; không dùng nó làm
  bằng chứng bản cài đạt kiểm tra. Đợt này được rút khỏi phạm vi theo yêu cầu.
- Giữ sửa panel voice và heap top-k từ baseline 822ed4b; CI 53299927359 của baseline
  ghi nhận 380 tests, 0 lỗi/skip và build/lint/data/quality/latency/size/signature qua.
  Matrix w4a32 news/chat p95 0,125312/0,121466ms là số đo runner sau warmup,
  không là độ trễ điện thoại. APK baseline SHA256
  4ffb5c7b9019da8121491b1730e9eacdf5d5e43a506c80237f4c488ddafbdaff.
- Bằng chứng CI cũ ở trên là lịch sử; commit thu gọn cần full Actions riêng.
- Source giải biên dịch và thư viện native Laban đã có trong
  /tmp/keyline-reference-apks/; dùng lại kết quả trong laban-analysis.md.
