# Keyline: mốc bàn giao và việc còn mở

Cập nhật ngày 2027-01-02 theo yêu cầu đẩy toàn bộ công việc dang dở lên repo.
Người dùng đã dừng và xóa goal tự động; tài liệu này lưu trạng thái để tiếp tục
khi có yêu cầu mới, không tự khởi động lại phạm vi đã gác.

## Workspace và giới hạn

- Repo: xcloudx12345/Keyline; workspace /tmp/keyline-next.
- Nhánh: feat/keyline-suggestions-glide-polish; PR #3 giữ Draft, không merge.
- Giữ nguyên /tmp/keyline-work.
- Build, test, benchmark và tạo APK chỉ trên GitHub Actions.
- Giữ UI một dòng/compact, magnifier và đường gửi phím/paste tương thích z2term.
- Phạm vi hiện hành trong [keyline-feature-integration.md](keyline-feature-integration.md):
  gõ/dự đoán/tự sửa tiếng Việt, clipboard văn bản, emoji, undo; giữ voice đã có.
- Đã gỡ thử nghiệm OCR. Gác AI viết lại/dịch, clipboard ảnh/GIF/sticker, layout
  một tay/floating/split, updater và mở rộng theme/toolbox.

## Bản đã kiểm chứng

Commit ứng dụng và tài liệu trước mốc bàn giao này:
`1ffbc944cf2323e0d045ef002105486ae128e42ef932a0702652b28e1286b973`.
OCR gỡ ở `d33ef799c2a3c4ec7c38ca508314f8d28fb9aba070b1151cbb1e1671bb3d273f`;
mã ứng dụng/workflow sau gỡ khớp baseline 822ed4b.

Actions **53305080549**, cả build và persist-language-data đều thành công:

- 380 tests, 0 lỗi, 0 skip theo báo cáo HTML tải về.
- Build debug/release, lint, tái lập corpus, byte comparison asset đều qua.
- Quality/latency/size gate w4a32 và kiểm tra identity/chữ ký APK đều qua.
- w4a32 news/chat next-top3: 19,55% / 45,60%; phục hồi dấu top1:
  75,60% / 90,85%. Matrix p95 trên runner sau warmup: 0,191439 / 0,193077 ms.
  Phép đo model ban đầu trước warmup: 2,580027 ms; không là độ trễ điện thoại.

| Artifact | ID | SHA-256 |
| --- | --- | --- |
| APK ZIP keyline-vietnamese-debug | 18467999160 | 2af819b22d888931e70fea3c207f351a60bcc0ef2f2558c91898dd36fa709b02 |
| Reports ZIP | 18469220725 | 94df2ccb22d9795804b437acbce3d481f9e1036b4f992ebd5c7074bbc02d4982 |
| APK đã giải nén | — | 9e7787a561dfae64c148316443cb9a41811052298404d6ac48a1e489a255ee33 |

APK 4.433.390 byte, identity com.keyline 0.5, chữ ký v2 đạt. ZIP đã đối chiếu
digest của Actions; APK đã đối chiếu SHA256SUMS trong report. Bản cài cục bộ:
`/sdcard/Download/Keyline-1ffbc94-debug.apk` và `/tmp/keyline-1ffbc94-debug.apk`.
APK artifact hết hạn theo retention của Actions; bản cục bộ không nằm trong Git.

## Phân tích Laban đã lưu

[laban-analysis.md](laban-analysis.md) lưu kết quả và ranh giới chưa xác minh.
Checksum artifact/native/Java và định danh Evidence trong
[evidence/laban-core-provenance.json](evidence/laban-core-provenance.json).

- Đường correction Java lấy tối đa 3 từ trước; giao diện suggestions tới 7 từ.
- Correction có phiên native và cổng lookup nhiều dictionary riêng; một nhánh
  history so sánh điểm với 30. Đây không là ngưỡng autocorrect chung hay số lần gõ.
- Chưa rõ công thức điểm, search/pruning, helper/cờ sau lookup và hành vi thực
  trên điện thoại. Không chép mã/từ điển hoặc áp ngưỡng chưa đánh giá vào Keyline.
- APKM, source giải biên dịch, thư viện và raw Evidence chứa mã bên thứ ba giữ
  ngoài repo tại /tmp/keyline-reference-apks/. Các đường dẫn này chỉ hữu ích
  trên host hiện tại; checksum giúp ghép đúng artifact khi phân tích tiếp.
- REA đã export bundle rồi reset investigation, không còn target đang mở.

## Việc đã khảo sát nhưng chưa triển khai

Lượt tiếp tục cuối chỉ đọc mã; **chưa viết hoặc chạy test mới**, chưa đổi engine.
Điểm cần kiểm tra tiếp là bảo vệ chính tả của từ tiếng Việt được Add/Review
duyệt rõ ràng khi từ đó có biến thể cùng phím nhưng khác dấu và ngữ cảnh mạnh.
Đây là câu hỏi còn mở, chưa phải lỗi đã tái hiện.

Nguồn đã đọc:

- engine/Decoder.kt: autocorrection phục hồi dấu theo cùng phím trước, rồi
  mới xét literal/slip; decode và next-word là các đường riêng.
- engine/LanguageModel.kt: approved/review, addWord, preferredAccents, context.
  approved hiện chỉ đánh dấu mục có baseP bằng 0; cần xét cả từ đã có trong corpus.
- ime/Readings.kt: quyết định fix, giữ kiểu chữ, apostrophe và keepTyped.
- tools/VietnameseBenchmark.kt: hiện đo next-top3 và phục hồi dấu từ đầu vào bỏ
  dấu; chưa đo riêng precision/false replacement của sửa lỗi gõ.
- VietnameseLearningReviewTest.kt đã kiểm tra migration/quarantine/duyệt/học/undo.
- FeatureIntegrationTest.deliberatelyAddedWordsKeepTheirExactSpellingOnSpace
  dùng từ tiếng Anh zorblax; chưa chứng minh ca cạnh tranh dấu trong tiếng Việt.

## Bước tiếp theo khi được yêu cầu tiếp tục

1. Thêm regression dùng model nhỏ độc lập cho từ được duyệt cạnh tranh với
   biến thể cùng phím: khác dấu, khác ngữ cảnh; kiểm tra sau lưu/khôi phục và undo.
   Giữ phục hồi dấu cho đầu vào thông thường như ban → bạn theo ngữ cảnh.
2. Bổ sung tập correction riêng gồm lỗi gõ và câu đúng cần giữ; báo số lần
   thay, số thay đúng, precision, false replacement và coverage theo loại lỗi.
   Dữ liệu đánh giá tách khỏi train; không gọi tập tổng hợp là chat thực.
3. Chạy trên Actions trước khi thay ngưỡng; giữ benchmark cũ và các gate hiện có.
   Chỉ đổi engine khi có regression hoặc phép đo chứng minh cần đổi.
4. Xác minh provider/microphone voice, thao tác/chạm thực và z2term trên thiết bị
   khi có phiên kiểm tra được phép. Robolectric không thay thế bằng chứng thiết bị.
5. Cập nhật các trạng thái lịch sử “đang thêm/chờ CI” trong spec dựa trên bằng
   chứng cuối; rà nghiệm thu từng mục trước khi tuyên bố toàn bộ công việc xong.

Không có build/test/upload đang chạy do lượt đọc mã cuối. Tài liệu bàn giao
này không khẳng định những việc còn mở đã hoàn tất.
