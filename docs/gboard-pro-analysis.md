# Gboard Pro: những cơ chế có thể học cho Keyline

Đối chiếu ngày 2027-01-02 tại commit `3e352b84eda5d5f50a05cea1da43af9150837db1` của
`smartworldarafath/Gboard_Pro`. Snapshot tham khảo: `/tmp/gboard-pro-review-3e352b8/`.
Đã lấy 34 tệp nguồn/tài liệu/kiểm thử liên quan, đọc các phần triển khai dưới đây
và đối chiếu với Keyline tại `387c27d`. Đây là phân tích mã tĩnh; chưa cài/chạy
Gboard Pro và chưa chạy bộ kiểm thử của repo đó. Báo cáo không xác nhận chất lượng
tiếng Việt, độ trễ hay mọi tính năng được README quảng bá.

## Phạm vi bằng chứng

[README.md](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/README.md) mô tả kiến trúc patch Kotlin và runtime extension Java áp lên
Gboard có sẵn. Các phần đã đọc cung cấp cơ chế giao diện, quản lý trạng thái và
cấu hình; chúng chưa cung cấp mã lõi decoder, mô hình ngôn ngữ hoặc corpus tiếng
Việt để chuyển sang Keyline. Nguồn quảng bá và các catalog không đồng nhất phiên
bản: README gốc ghi 2.1.5, `patches-list.json` ghi 2.1.1, RELEASE_NOTES ghi 1.0.4.
Vì vậy mọi kết luận dưới đây gắn với commit nguồn, không suy từ nhãn “latest”.

## Liên quan trực tiếp đến các lỗi đang sửa

| Cơ chế quan sát được | Bằng chứng | Cách áp dụng độc lập trong Keyline |
| --- | --- | --- |
| Bảo vệ từ do người dùng dạy khỏi tự sửa khi Space | [GboardCandidateEmojiRuntime.java:185](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/emoji/GboardCandidateEmojiRuntime.java#L185) đọc từ điển cá nhân và tập từ đã dạy, bỏ dấu hiệu autocorrection trên ứng viên khi từ nguyên văn được bảo vệ. [GboardCandidateEmojiRuntime.java:354](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/emoji/GboardCandidateEmojiRuntime.java#L354) ghi lại từ nguồn RAW khi chọn ứng viên rõ ràng. | Từ đã thêm/duyệt phải giữ đúng khi gõ chính xác và nhấn Space. Giữ yêu cầu của người dùng: chọn gợi ý thông thường **không** tự duyệt từ lạ; “Add a word” và duyệt mục cũ vẫn là hành động riêng. Không lấy logic chọn RAW làm bộ lọc “từ có nghĩa”. |
| Tách chữ, từ sửa và emoji trong thanh gợi ý | [GboardCandidateEmojiRuntime.java:105](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/emoji/GboardCandidateEmojiRuntime.java#L105) nhóm ứng viên chữ/emoji, giữ các ứng viên chữ đầu và đưa emoji đầu vào ô bên phải theo sức chứa của thanh, rồi gán lại chỉ số ô. | Giữ ứng viên tốt nhất ở giữa theo yêu cầu Keyline; kiểm tra riêng chỉ số chọn, chỉ số hiển thị và hành động của Space. Emoji không được chiếm vị trí từ/cụm quan trọng. Thứ tự của repo tham khảo không phải thứ tự phải chép nguyên. |
| Hoàn tác tự sửa là một chức năng riêng | [GboardUndoSettings.java](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/settings/GboardUndoSettings.java) quản lý cờ proactive correction, hợp các đoạn hoàn tác và giới hạn lịch sử; khi bật, giá trị chunk được đặt 100. | Hoàn tác phải phục hồi chữ gõ ban đầu và thu hồi học từ lượt sửa đã bỏ. Cần xác minh editor/cursor còn đúng trước khi thay thế; giới hạn lịch sử và vòng đời phiên rõ ràng. “Unlimited” trong tên tính năng không có nghĩa bộ nhớ vô hạn. |
| Dự đoán sớm, cụm và xếp hạng lại | [GboardPhenotypeBaselineCatalog.java:29](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/phenotype/GboardPhenotypeBaselineCatalog.java#L29) có cờ cho dự đoán sớm, inline nhiều từ và neural rescoring. [GboardPhenotypeBaselineCatalog.java:353](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/phenotype/GboardPhenotypeBaselineCatalog.java#L353) giới hạn `multiword_candidate_language_tags` thành `en-US`. | Thêm cụm như “tiếp theo” khi “tiếp” còn composing nhưng giữ nguyên chữ đang gõ cho tới lúc chọn. Sau Space mới chuyển sang dự đoán từ kế tiếp. Nguồn này chưa chứng minh mô hình multiword tiếng Việt; Keyline vẫn cần corpus và benchmark riêng. |
| Chuẩn hóa dấu câu và khoảng trắng | [GboardPhenotypeBaselineCatalog.java:96](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/phenotype/GboardPhenotypeBaselineCatalog.java#L96) có cờ chuẩn hóa spacing; dòng 139 có cờ bỏ whitespace cuối ngữ cảnh trái trước dấu câu. | Làm một đường xử lý dấu câu có kiểm tra ký tự trước, trạng thái composing và nguồn khoảng trắng. Sửa `xin ,` thành `xin, `, đồng thời bảo toàn thụt dòng, URL/email và nội dung terminal không biết. Cờ chỉ gợi ý phân chia trách nhiệm, chưa cho thuật toán đầy đủ. |
| Glide có trạng thái kết thúc riêng | [GboardPhenotypeBaselineCatalog.java:99](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/phenotype/GboardPhenotypeBaselineCatalog.java#L99) có cờ settle gesture trước reset; dòng 272–278 có tham số hình học và căn phím đầu. | Giữ trace tới lúc decode xong; phân biệt kết thúc, hủy và thao tác UI. Dùng ngữ cảnh để phân biệt các từ cùng đường `tam`, chẳng hạn “sáu bảy” → “tám” và “quan” → “tâm”. Các con số của Gboard không phải tham số đã được đo cho layout Keyline. |
| Chính sách theo editor/app | [GboardPhenotypeBaselineCatalog.java:320](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/phenotype/GboardPhenotypeBaselineCatalog.java#L320) có cấu hình riêng cho app yêu cầu NO_SUGGESTIONS, trong đó có các terminal Android. | Tách quyền glide do người dùng bật, gợi ý, autocorrect và học. Với z2term, giữ ngữ cảnh tạm của chính Keyline vì terminal xóa editable sau commit; không học lệnh và không tự sửa lệnh. Danh sách app của repo không phải danh sách đầy đủ để sao chép. |

Các cờ trên chỉ là dữ liệu cấu hình. [GboardPhenotypeRuntime.java:39](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/phenotype/GboardPhenotypeRuntime.java#L39) còn
kiểm tra kiểu giá trị, trả kết quả gốc khi không phù hợp và ngừng baseline khi nhận
ra cấu hình live. Vì vậy **có cờ trong catalog không chứng minh cờ đang có hiệu lực,
đúng với phiên bản APK, hay áp dụng cho tiếng Việt**. Các khóa `mozc_*` cũng không
được dùng làm bằng chứng cho decoder tiếng Việt.

## Những phần sản phẩm và độ ổn định đáng học thêm

| Phần | Cơ chế thực sự quan sát được | Đối chiếu Keyline |
| --- | --- | --- |
| Clipboard khi bàn phím lấy focus | [GboardClipboardSyncRuntime.java:38](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/clipboard/GboardClipboardSyncRuntime.java#L38) khởi tạo ClipboardManager và gọi đường đồng bộ khi start input view; có fallback nếu hook không khớp. | Keyline đã có listener clipboard, nhưng cần thử trường hợp OEM không phát callback khi ở nền rồi mở bàn phím. Chỉ đồng bộ trong vòng đời được phép và giữ bộ lọc sensitive/incognito hiện có. |
| Thời gian giữ clipboard | [GboardClipboardHistorySettings.java:32](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/clipboard/GboardClipboardHistorySettings.java#L32) có 1h/24h/7d/30d/Never, sanitize dữ liệu cũ và đồng bộ preference. “Never” được biểu diễn bằng 876000 giờ. | Keyline hiện giữ mục thường 1 giờ, tối đa 30 mục. Có thể thêm lựa chọn thời hạn/dung lượng sau; không tự đổi mặc định chỉ vì repo khác chọn 24 giờ. Khi đổi thời hạn phải cập nhật cả prune, lịch dọn và văn bản UI. |
| Dọn clipboard | [GboardClipboardClearRuntime.java:620](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/clipboard/GboardClipboardClearRuntime.java#L620) tách “Clear unpinned” và “Clear all”; đoạn 802–881 đếm/lọc mục ghim trước khi xóa. | Hành động giữ mục ghim và xóa toàn bộ phải rõ ràng; thống nhất dữ liệu, file lưu và danh sách đang hiển thị. |
| Screenshot mới | [GboardScreenshotClipboardRuntime.java:26](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/clipboard/GboardScreenshotClipboardRuntime.java#L26) giới hạn tuổi capture, chống trùng theo cửa sổ thời gian, bộ nhớ import hữu hạn và retry xuất bản hữu hạn. | Nếu thêm dán ảnh về sau, cần phân biệt ảnh vừa chụp với ảnh cũ vừa tải/khôi phục; không tự quét lại toàn bộ thư viện. Chưa đưa tính năng này vào phạm vi sửa glide. |
| Emoji thường dùng và gần đây | [GboardEmojiRuntime.java:25](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/emoji/GboardEmojiRuntime.java#L25) xếp theo tổng lượt dùng rồi mốc dùng cuối; khi đổi lại Recent buộc truy vấn mới để tránh cache sai thứ tự. | Keyline hiện lưu Recent. Nếu có Frequent phải tách hai khái niệm và xóa cache đúng lúc, không chỉ đổi nhãn tab. |
| Tìm emoji khi thiếu dữ liệu locale | [GboardEmojiSearchRuntime.java:18](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/emoji/GboardEmojiSearchRuntime.java#L18) lấy dữ liệu đã đóng gói làm fallback, cache bằng AtomicFile và trả null nếu thất bại. | Học cơ chế fallback và ghi nguyên tử; Keyline dùng dữ liệu emoji riêng hiện có, không chuyển asset Gboard. |
| Đổi ngôn ngữ không lặp | [GboardLanguageCycleRuntime.java:55](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/language/GboardLanguageCycleRuntime.java#L55) chuẩn hóa tập ngôn ngữ + layout, bỏ bản trùng khi bấm globe và giới hạn tối đa một vòng duyệt. | Hữu ích khi mở rộng đa ngôn ngữ/layout. Giữ Telex/VNI/Predict là các chế độ khác nhau, tránh gộp chỉ vì cùng tiếng Việt. |
| Ẩn/thu gọn dễ tìm | [GboardRamblerMinimizeKeyRuntime.java:15](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/rambler/GboardRamblerMinimizeKeyRuntime.java#L15) giữ nút đóng và nút thu gọn ở hai slot riêng có fallback. | Học cách dành slot UI rõ ràng. Runtime này thu gọn giao diện **voice Rambler**, không phải bằng chứng về cách ẩn toàn IME. Keyline vẫn cần nút ẩn trong full và gesture trong strip/compact theo yêu cầu người dùng. |
| Accessibility | [GboardFeaturesMenuAccessibilityRuntime.java:20](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/accessibility/GboardFeaturesMenuAccessibilityRuntime.java#L20) đặt pane title, phát sự kiện khi hiện menu, tìm action đầu có thể focus, debounce và retry hữu hạn. | Kiểm tra focus/nhãn cho gợi ý, nút ẩn và các menu. Vì Keyline vẽ bằng Canvas, không thể chỉ chép xử lý ViewGroup rồi xem là đã hỗ trợ TalkBack. |
| Popup, chữ hoa và rung | [GboardKeyboardRuntime.java](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/keyboard/GboardKeyboardRuntime.java) phân biệt popup nhấn/giữ, xử lý chữ theo codepoint và xoay case của vùng chọn; có fallback rung. | Kiểm tra lại các chức năng Keyline đã có trước khi thêm. Tôn trọng lựa chọn rung và popup của người dùng; kiểm tra ký tự có dấu/surrogate, không chỉ ASCII. |
| Bất đồng bộ của màn hình settings | [GboardPatchesSettingsOrchestrator.java:248](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/settings/GboardPatchesSettingsOrchestrator.java#L248) dùng generation để bỏ render cũ, hủy khi pause, ngưng refresh trong modal và thử màn phục hồi trước fatal. | Đây là mô hình tốt nếu cập nhật gợi ý/corpus hoặc preview bất đồng bộ: kết quả phiên/editor cũ phải bị loại, không ghi đè trạng thái hiện tại. |
| Motion | [M3ExpressiveMotion.java:81](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/keyboard/M3ExpressiveMotion.java#L81) kiểm tra hệ thống có bật animator và duration scale trước khi chạy hiệu ứng. | Tôn trọng tắt animation; đo độ mượt/độ trễ trên máy trước khi thêm hiệu ứng nặng. Ưu tiên độ rõ chữ và vùng chạm. |

## AI và voice: giới hạn cần giữ đúng

[GboardAiWritingToolsVoiceCommandPolicy.java](https://github.com/smartworldarafath/Gboard_Pro/blob/3e352b84eda5d5f50a05cea1da43af9150837db1/gboardpro-patches/extensions/extension/src/main/java/com/smartworldarafath/gboardpro/extension/writingtools/GboardAiWritingToolsVoiceCommandPolicy.java) có policy cho danh sách locale,
kiểu client và retry khởi tạo có điều kiện, chỉ thử khi chưa thử trước đó. Đó là bài
học về capability/lifecycle, không phải triển khai mô hình sinh văn bản. Danh sách
locale thêm trong policy đã đọc không có `vi`; điều đó cũng không chứng minh toàn bộ
Gboard không hỗ trợ tiếng Việt. Chưa có phép thử để khẳng định AI/voice chạy offline,
chạy trên máy người dùng hay hỗ trợ mọi ngôn ngữ như mô tả quảng bá.

## Thứ tự áp dụng vào công việc đang dang dở

1. Hoàn tất lỗi đã tái hiện: glide trong z2term, ngữ cảnh “tám/tâm”, gợi ý “tiếp/theo”
   khi composing và sau Space, dấu chấm/phẩy, tâm phím Space và ẩn nhanh đúng layout.
   Không thay đổi yêu cầu cũ chỉ vì tham khảo repo mới.
2. Bổ sung kiểm tra từ đã duyệt giữ nguyên khi Space; gợi ý RAW/từ lạ không trở thành
   từ đã duyệt; undo thu hồi đúng lượt học và không chạm editor khác.
3. Tiếp tục corpus theo tài liệu đã đọc trong `/sdcard/Download/Đề xuất corpus tiếng Việt Keyline.md`:
   dữ liệu có nguồn, giữ riêng tập đánh giá, đo hội thoại/tin tức; cờ cấu hình không
   thay thế được dữ liệu ngữ cảnh.
4. Sau các lỗi nhập liệu: thử clipboard lúc foreground, rồi mới xem các tùy chọn
   thời hạn clipboard, emoji Frequent, preview và accessibility.

Đã đọc thêm bốn tệp test upstream về clipboard sync, emoji, voice policy và settings
orchestrator. Chúng giúp hiểu ý định và giới hạn của từng helper; không thay thế
kiểm thử tích hợp trên Gboard hoặc Keyline. Chưa chạy build/test/APK local.

Báo cáo chỉ lưu nhận xét và nguồn đối chiếu; không đưa mã extension, từ điển,
asset hoặc mô hình Gboard vào Keyline. Nguồn Gboard Pro ghi GPLv3, trong khi LICENSE
hiện tại của Keyline ghi MIT; các thay đổi hành vi của Keyline sẽ được viết độc lập.
