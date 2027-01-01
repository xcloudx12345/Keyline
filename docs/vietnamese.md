# Tiếng Việt và gợi ý từ

Chọn **Typing → Language → Tiếng Việt** trong Keyline. Trên điện thoại dùng
ngôn ngữ tiếng Việt, tên mục là **Gõ văn bản → Ngôn ngữ → Tiếng Việt**.

- Trên thanh một dòng, chạm các phím Latin không dấu; mô hình chọn âm tiết có dấu
  theo vị trí chạm và tối đa hai âm tiết trước, rồi gợi ý âm tiết kế tiếp.
- Trên bàn phím đầy đủ, gõ không dấu rồi nhấn cách để nhận dạng có dấu:
  `tieng viet` → `tiếng việt`. Dạng không dấu hợp lệ như `ban` vẫn
  có thể được đọc là `bạn` hoặc `bàn` tùy ngữ cảnh.
- Có gợi ý hoàn thành sau một ký tự; chạm một gợi ý để nhận từ đó.
- Giữ a/e/i/o/u/y/d để chọn đủ nguyên âm và thanh điệu; dấu đã chọn rõ ràng
  được giữ tại đúng vị trí. Chọn gợi ý thủ công cũng giữ nguyên lựa chọn.
- Tắt **Tự sửa** nếu muốn phím cách giữ nguyên văn bản không dấu.
- Dữ liệu đã học được lưu riêng trong `user_words_vi.tsv`, sao lưu dưới mục
  `[words vi]`. Trường mật khẩu và chế độ ẩn danh giữ quy tắc riêng tư hiện có.

Ngoài prediction, bàn phím đầy đủ có hai kiểu gõ tùy chọn trong **Typing → Kiểu gõ tiếng Việt**. **Telex** dùng `s/f/r/x/j` cho sắc, huyền, hỏi, ngã, nặng, `aa/ee/oo` cho â/ê/ô, `aw/ow/uw` cho ă/ơ/ư và `dd` cho đ. **VNI** dùng `1–5` cho thanh điệu, `6` cho â/ê/ô, `7` cho ơ/ư, `8` cho ă và `9` cho đ. Phím `z` trong Telex và `0` trong VNI bỏ dấu hoặc hình dạng vừa nhập. Ví dụ `tieengs`, `Vieetj`, `d9ang` lần lượt thành `tiếng`, `Việt`, `đang`. Chữ số không đứng sau dấu hoặc hình dạng vẫn giữ nguyên.

Bật **Gõ bằng nét vuốt** trong mục **Keyboard** để thử vuốt qua các chữ trên bàn phím đầy đủ. Nhấc tay sau một từ sẽ chọn ứng viên tốt nhất và tự thêm dấu cách. Tính năng chỉ nhận một từ mỗi lần, không chạy trong trường mật khẩu, địa chỉ hoặc chế độ ẩn danh. Đây là tính năng thử nghiệm, chưa có số đo trên thiết bị thật. Nếu đang chọn Tiếng Việt, bộ từ điển tiếng Anh chỉ tham gia glide khi đường vuốt chưa có ứng viên tiếng Việt đủ khớp. Mô hình prediction tiếng Việt không dùng từ điển tiếng Anh. Từ tiếng Anh không có trong từ điển tiếng Việt vẫn có thể được giữ theo đường vuốt làm ứng viên nguyên văn, nên có thể gõ xen kẽ một từ Việt và một từ Anh, mỗi lần vuốt một từ.

Đơn vị mô hình là âm tiết cách nhau bằng khoảng trắng, không phải từ đã phân đoạn ngôn ngữ học. Tên riêng, tiếng lóng và văn bản trộn ngôn ngữ có thể cần chọn lại.

## Nguồn tham khảo hành vi

1. [Google Research: Advances in private training for production on-device language models (21/02/2024)](https://research.google/blog/advances-in-private-training-for-production-on-device-language-models/)
   mô tả các chức năng dự đoán từ kế tiếp và hoàn thành trên thiết bị của Gboard.
   Áp dụng ở đây: suy luận cục bộ, ngữ cảnh và cá nhân hóa cục bộ. Keyline vẫn dùng
   mô hình thống kê nhỏ; không triển khai mạng neural, federated learning hay
   differential privacy của Gboard.
2. [Laban Key — trang Google Play do Zalo Group công bố](https://play.google.com/store/apps/details?id=com.vng.inputmethod.labankey&hl=en)
   mô tả gợi ý thống kê từ tiền tố 1–2 ký tự, nhập Telex/VNI và gõ trộn ngôn ngữ.
   Tham khảo ở đây là hành vi gợi ý sớm và nhập tiếng Việt. Trang giới thiệu không
   công bố trọng số hoặc thuật toán nội bộ. Không lấy mã, dữ liệu bàn phím hay mô
   hình đóng của Gboard/Laban Key và không tuyên bố chất lượng tương đương.

## Dữ liệu và giấy phép

Tệp sinh ra trong `app/src/main/assets/vi/` được phát hành theo **CC BY-SA 4.0**;
đây là dữ liệu đã biến đổi, tách biệt với mã MIT của Keyline.

- [FrequencyWords / OpenSubtitles 2018](https://github.com/hermitdave/FrequencyWords/tree/f8a65e6ddc17e0baa2e366a909986798d8dbe55b/content/2018/vi),
  tác giả duy trì Hermit Dave: tần suất âm tiết. Giấy phép nội dung CC BY-SA 4.0.
- [UD Vietnamese VTB r2.15](https://github.com/UniversalDependencies/UD_Vietnamese-VTB/tree/c1a8853e9ba599e0c0825f5960a1d7cdd2712ea3),
  từ Vietnamese Treebank/VLSP; contributors Nguyễn Thị Lương, Hà Mỹ Linh,
  Lê Hồng Phương, Nguyễn Thị Minh Huyền. CC BY-SA 4.0. Chỉ tập train được dùng
  cho bigram/trigram; dev dùng đánh giá và loại câu trùng train; test để nguyên.
- Các câu hội thoại mới trong `tools/data/vi_conversation.txt` được viết cho bản
  tích hợp này, CC BY-SA 4.0. Trọng số 32 bổ sung miền hội thoại cho corpus tin tức.

Biến đổi: chuẩn hóa NFC, chuyển chữ thường, tách theo khoảng trắng, bỏ ký tự
ngoài bảng chữ cái hỗ trợ, ngắt ngữ cảnh ở số/dấu câu, gộp tần suất, giữ tối đa
20.000 mục từ. Bigram giữ tối đa 64 từ theo sau và trigram 24, tổng ngữ cảnh vẫn
bao gồm phần bị cắt để backoff đúng. Không lấy dev làm từ vựng bổ sung.
Nguồn tải được cố định bằng commit và kiểm tra định danh Git blob; thông tin
nguồn đi kèm trong `sources.json` và toàn văn giấy phép trong language pack.

Tham khảo corpus: Nguyen et al. (2009), [Building a Large Syntactically-Annotated Corpus of Vietnamese](https://aclanthology.org/W09-3035/).

## GitHub Actions

Workflow **Build** chạy khi push main/nhánh tính năng và khi mở pull request:

1. Kiểm tra bộ tạo dữ liệu bằng unittest Python.
2. Tải các nguồn cố định, sinh lại dữ liệu và kiểm tra tính tái lập.
3. Build debug/release, chạy toàn bộ unit/Robolectric test và Android lint.
4. Đo prediction trên tối đa 2.000 âm tiết của tập dev riêng: unigram/bigram/trigram
   top-3, trigram top-1, khôi phục dấu top-1 và p95 thời gian predict trên CI.
5. Lưu APK cài được dưới artifact **keyline-vietnamese-debug**, dữ liệu dưới
   **vietnamese-language-data** và báo cáo dưới **reports**.

Sau push thành công lên nhánh tính năng của fork này, job riêng có quyền ghi
sẽ commit language pack đã kiểm tra. Vì vậy source tải về sau đó có thể build
ngoại tuyến với dữ liệu tiếng Việt đã đóng gói. PR build chỉ có quyền đọc.
Nếu chưa có dữ liệu lần đầu, workflow tự chuẩn bị trước build.

Báo cáo số đo nằm trong Run summary và `build/reports/vietnamese/benchmark.json`.
Corpus đánh giá là tin tức, không đại diện đầy đủ cho chat. FrequencyWords là dữ
liệu subtitle có sẵn nên không bảo đảm mọi câu chưa từng xuất hiện ở pretraining.
Độ trễ runner GitHub không phải độ trễ điện thoại; đây chưa phải benchmark trên máy thật.
