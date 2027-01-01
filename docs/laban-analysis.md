# Laban Key: phạm vi đã xác minh

Phân tích tĩnh bản APKM **26.09.01** do người dùng cung cấp, package
`com.vng.inputmethod.labankey`, SHA-256
`8cd41095e89fe86235ea46079bfa613449a28653469205e85c57f8cd1a2b8389`.
Không cài/chạy ứng dụng trong lần phân tích này. JADX báo 3.924 lỗi; đặc biệt
các nhánh mâu thuẫn trong `UserHistoryLearner.d` không đủ tin cậy để suy ra
điều kiện học chính xác. Không đưa mã hay từ điển của Laban vào Keyline.

Các vị trí dưới đây chỉ bản giải biên dịch cục bộ, không phải API công khai
hay tài liệu thuật toán chính thức. Tên trường bị rút gọn cần đối chiếu nơi
khởi tạo và nơi sử dụng. Tệp phân tích nằm ngoài repo tại
`/tmp/keyline-reference-apks/`; repo chỉ lưu báo cáo hành vi này.

## Những gì quan sát được

| Thành phần | Bằng chứng trong bản đã phân tích | Ý nghĩa và giới hạn |
| --- | --- | --- |
| Ngữ cảnh | `LatinIME.o0`, khoảng dòng 5237; `PrevWordsInfo`, `DicTraverseSession`; JNI `getSuggestionsNative` tại ARM64 `0x4bef8` | Giao diện nhận tối đa 7 từ trước cho tiếng Việt; đây là dung lượng giao diện, chưa chứng minh mô hình 7-gram. |
| Tìm ứng viên | `BinaryDictionary.j`, khoảng dòng 385–475 | Truyền ký tự hoặc tọa độ/thời gian/con trỏ, ngữ cảnh và tùy chọn sang native; bộ đệm tối đa 18 ứng viên, 48 codepoint mỗi mục. |
| Nguồn gợi ý | `Suggest.h`, khoảng dòng 359–526 | Hợp kết quả từ main, history, trend, location, additional; có truy vấn bổ sung khi chưa đủ số hiển thị. Không thể suy chất lượng từng nguồn chỉ từ tên. |
| Xếp hạng sau native | `SuggestionResults.SuggestedWordInfoComparator` và `b`; constructor `SuggestedWords.SuggestedWordInfo` | Ưu tiên trường bổ sung giảm dần, điểm native giảm dần, độ dài được truyền vào tăng dần, rồi collation theo locale; cắt theo giới hạn. Đây chưa phải công thức điểm nội bộ. |
| Thanh gợi ý | `com/android/inputmethod/keyboard/suggestions/SuggestionStripView.java`, `SuggestionStripViewParams.f`, khoảng dòng 382–408; `h`, khoảng dòng 534 | Đổi chỉ số hiển thị để hạng 0 nằm giữa; có trường hợp 5 ô. Preference `keyboard_suggestions_count_in_strip` và tài nguyên/orientation quyết định số ô; không phải mọi máy đều cố định 3 ô. |
| Cụm và kiểu chữ | `SuggestedWords.e`, `SuggestedWordInfo.b`, `Suggest.i/g` | Có xử lý phần đầu/cuối của cụm và kiểu chữ theo ngữ cảnh. Chỉ quan sát lớp trình bày này chưa xác định cách native sinh cụm. |
| Sửa liên tục | `CorrectionSession`; `BinaryDictionary.a/h/m`, khoảng dòng 126, 300–349, 510 | Có phiên sửa với thêm đầu vào, lấy kết quả và bắt đầu phiên qua JNI riêng. Nhánh lấy kết quả còn truyền trạng thái `BackspaceSession`. Không phải chỉ lấy phần tử đầu của dự đoán từ kế tiếp. |
| Sửa theo vị trí phím | `KeyCorrection`, JNI `getKeyCorrectionNative` | Đường xử lý tọa độ riêng. Cần đối chiếu cấu hình/kiểu gõ và kiểm tra trên máy thật để biết lúc nào tác động. |
| Bộ đệm học | `UserHistoryLearner.a/c`, dòng 45–100; `i/j`, khoảng dòng 606–643 | Tích lũy đầu vào, xử lý khi bộ đệm tới 60 ký tự, giữ chuỗi ngữ cảnh và truyền timestamp tính bằng giây. `i` gửi chuỗi lịch sử; `j` có cổng trạng thái trước khi thêm dấu bắt đầu. Không kết luận rằng mọi token đều được học ngay. |
| Lưu lịch sử | `UserHistoryDictionary.x/p` | Lên lịch cập nhật, đánh dấu dữ liệu thay đổi; nhánh lưu ghi mốc thời gian flush và các bộ đếm. |
| Suy giảm lịch sử | `DecayingExpandableBinaryDictionaryBase.r`; `UserHistoryDictionaryBase.w` | Metadata đặt `USES_FORGETTING_CURVE=1`, `HAS_HISTORICAL_INFO=1`; đường cập nhật có kiểm tra bảo trì trước khi thêm n-gram. Chưa xác định hàm suy giảm và chu kỳ cụ thể. |

`UserHistoryLearner` có xử lý riêng cho địa chỉ email và dấu câu; vì một số
nhánh giải biên dịch bị lặp/mâu thuẫn, báo cáo không diễn giải chúng thành
bộ lọc từ rác hoặc cam kết riêng tư. Cũng chưa có bằng chứng đủ để nói Laban
hiểu nghĩa của mọi từ lạ, hay từ một lần nhập có thể trở thành gợi ý mạnh ngay.

## Ranh giới native còn mở

Đã ánh xạ bảng JNI thông thường thành 98 bản ghi bằng đọc section/relocation
ELF, không giải mã hoặc vượt bảo vệ. Các đường gợi ý, correction, probability,
n-gram và key correction có entry riêng. Trong disassembly ARM64, đường
`getSuggestionsNative` gọi routine nội bộ `0x666c4`;
`calcNormalizedScoreNative` (`0x51c90`) gọi `0xbd190`, rồi `0xbce34`.
Việc thấy helper độ dài/điểm chưa chứng minh nó quyết định toàn bộ ranking
hoặc nằm trên đường hoạt động chính của cấu hình đang dùng.

Chưa xác minh đầy đủ cấu trúc tìm kiếm/pruning, công thức và trọng số điểm,
điều kiện chuyển từ gợi ý sang tự sửa, nguồn sinh cụm, lịch suy giảm, tác động
dữ liệu tải về và độ trễ/chất lượng trên điện thoại. Các tùy chọn tự sửa và
dự đoán từ kế tiếp tồn tại riêng; giá trị tài nguyên không được chuyển nguyên
thành ngưỡng của Keyline. Vì vậy chưa thể khẳng định đã hiểu mọi cơ chế Laban.

## Cách áp dụng độc lập trong Keyline

- Trung tâm thanh là ứng viên tốt nhất; ánh xạ hiển thị tách khỏi chỉ số chọn.
- Gõ tiếng Việt bình thường chỉ học từ đã biết/đã duyệt. Tên riêng và viết tắt
  thêm có chủ đích; mục lạ cũ giữ để duyệt, chưa tham gia điểm/ngữ cảnh.
- Cụm tiếp diễn gồm hai âm tiết chỉ lấy từ trigram thực sự quan sát trong
  corpus công khai của Keyline. Cần ít nhất 8 lần xuất hiện và chiếm ít nhất
  60% ngữ cảnh đó; giữ hai dự đoán đơn đầu, một cụm đủ điều kiện ở ô thứ ba.
  Đây là quy tắc bảo thủ do Keyline lựa chọn, chưa tối ưu theo benchmark cụm.
  Không ghép chuỗi dự đoán độc lập thành cụm chưa từng xuất hiện.
- Chấp nhận cụm học từng âm tiết; hoàn tác thu hồi cùng các lượt học. Từ bị
  quên hoặc chờ duyệt không được xuất hiện trong cụm.

Đây là cải thiện hành vi và cơ chế an toàn dữ liệu cá nhân. Chưa có benchmark
cụm trên tập giữ riêng hoặc xác minh thiết bị thật; không tuyên bố chất lượng
tương đương Laban.
