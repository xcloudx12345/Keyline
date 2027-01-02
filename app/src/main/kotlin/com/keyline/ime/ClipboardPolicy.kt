package com.keyline.ime

/** Retention and capacity are independent; pins have no automatic expiry. */
internal enum class ClipRetention(val millis: Long?) {
    HOUR(3_600_000L), DAY(86_400_000L), WEEK(604_800_000L), MONTH(2_592_000_000L), FOREVER(null),
}

internal enum class ClipCapacity(val count: Int) { THIRTY(30), HUNDRED(100) }
internal enum class EmojiOrder { RECENT, FREQUENT }
