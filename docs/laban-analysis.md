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

## Đào sâu đường tự sửa — 2027-01-02

Tái sử dụng source giải biên dịch và ARM64 đã có, không tải hay chạy APK mới.
Thư viện ARM64 có SHA-256
`f10157fe85745fc3c260cb5ef36f9d86d0d528ce4a1b7facd111e64b963a7ef9`.
REA xác nhận inventory export, parent Evidence
`ev_229df517d2069665c9e9dbcf40f6e1a003e24e22094e5a76bef20619bf0ba047`.
Chỉ 1.953 dynamic export được liệt kê; chúng không đặt tên đầy đủ engine.

### Các cổng Java đã quan sát

- `LatinIME.h0`, dòng 4341–4406: chỉ khởi tạo correction khi `m0` bật,
  composer là `VietComposer`, có Suggest và keyboard. Nó lấy tối đa **3 từ
  trước** từ input connection hoặc history learner. Giới hạn này khác giao
  diện 7 từ của đường suggestions; không suy ra correction dùng mô hình 7-gram.
- `SettingsValues`, dòng 199–203, 222–247, 315: `m0` phụ thuộc lựa chọn
  `auto_correction_threshold_v3` khác Off và thuộc tính field. Dự đoán từ kế
  tiếp có cờ `next_word_prediction_force_enable` riêng. Session còn nhận
  input method, enhanced Telex, modern style, spell check và quick prefix/suffix.
  Hàm đọc threshold float `SettingsValues.i` có tồn tại, nhưng constructor
  đang xem bỏ giá trị trả về; không gán float này thành ngưỡng native.
- `CorrectionThread.c`, dòng 113–209: gom handle main, history và từ điển bổ
  sung; gọi `BinaryDictionary.c` để kiểm tra từ trước khi lấy kết quả correction.
  Có nhánh riêng cho trạng thái backspace, không chỉ xóa một ký tự khỏi gợi ý cũ.
- `LatinIME.b0`, dòng 3684–3765: khi chốt, lấy phần tử đầu của **kết quả phiên
  correction**, giữ nguyên đầu vào nếu không có kết quả, và bỏ ứng viên sửa
  khi chuỗi composing chứa dấu cách. Không lấy trực tiếp hạng 0 của next-word.

### Nhánh native được đối chiếu bằng disassembly

| Vị trí ARM64 | Quan sát | Giới hạn |
| --- | --- | --- |
| `0x4f074` → `0x79fac` | JNI `checkWordExistInAnyDictNative` chuyển handle/từ/độ dài vào routine kiểm tra. Nhánh wrapper trả false khi thiếu một số handle hoặc độ dài lớn hơn 47. | Không hiểu false là từ sai trong mọi trường hợp: còn trường hợp dữ liệu chưa sẵn sàng. |
| `0x79ffc`–`0x7a038` | Main và handle bổ sung dùng kết quả lookup khác -1; nhánh history so sánh kết quả với 30, chỉ đi nhánh nhận biết khi lớn hơn 30. | 30 thuộc cổng nhận biết từ ở nhánh này, không là ngưỡng autocorrect chung hoặc số lần người dùng gõ. |
| `0x7a13c`–`0x7a184` | Có lookup fallback qua hai handle còn lại. Sau các lookup còn gọi helper khác và kiểm tra cờ. | Chưa xác định đầy đủ ý nghĩa helper/cờ; không tuyên bố mọi từ nằm trong dictionary đều được giữ tuyệt đối. |
| `0x4f198`, `0x4f1d4` | Append đầu vào nhảy tới `0x7ac58`; start phiên gọi `0x7a718`. | Bằng chứng phiên native có trạng thái; chưa xác định thuật toán tìm kiếm trong phiên. |

Lookup ở `0x9353c` gọi virtual slot 64 rồi slot 80; đường
`getProbabilityNative` (`0x4cfcc`) đi qua `0x93324` và lookup slot 40.
Hai đường khác nhau trước bước lấy điểm: không coi chúng hoàn toàn tương đương
chỉ vì cùng trả số nguyên hoặc dùng -1.

Hai capture objdump của REA giữ đủ raw stdout (4.688 và 5.284 byte, exit 0);
một số bản render terminal bị lược, không phải mất raw instruction. Evidence:
`ev_eca04a91073dcbbe245fd5d2691b57f4a2e057a220544b3c0043a14d3d3368b5` và
`ev_de42e4de7b3146eb2d67919babf408615a4405f76fef61006551b94b7bbd5d2d`.
Bundle lưu ngoài repo ở
`/tmp/keyline-reference-apks/laban-native/core-correction-evidence-20270102.json`.
Đây là chạy công cụ disassembly, không là chạy Laban hoặc đo hành vi điện thoại.

### Kết quả và phần còn mở

- **Đã trả lời:** cổng bật correction, ngữ cảnh Java tối đa 3 từ, đường chốt
  correction riêng với next-word và một phần cổng nhận biết từ native.
- **Trả lời một phần:** lookup nhiều từ điển và history có điều kiện điểm riêng.
  Còn helper/cờ sau lookup, công thức điểm và giới hạn search/pruning chưa rõ.
- **Chưa xác minh:** đầu ra với dữ liệu/thiết lập thực tế và độ trễ trên máy.

Đối chiếu Keyline: Decoder đã tách `autocorrection` khỏi `Context.predict`,
bảo vệ dấu người dùng gõ và từ đã duyệt; chưa cần thêm worker/state machine
chỉ để giống kiến trúc Laban. Phần cần đo tiếp là correction precision/false
replacement trên tập lỗi gõ riêng, bên cạnh next-top3 và phục hồi dấu hiện có.
Không đưa ngưỡng 30 hoặc mã Laban vào Keyline khi chưa có thước đo tương ứng.
