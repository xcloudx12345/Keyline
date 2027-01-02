package com.keyline.ime

import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.View
import com.keyline.R

/** History, expiry and emoji ordering without changing the compact typing surface. */
internal class ClipboardActivity : Screen() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        show(R.string.clipboard_settings) {
            addView(group().apply {
                addView(choice(R.string.clipboard_retention, ClipRetention.entries, RETENTION_NAMES, Prefs::clipRetention) {
                    Prefs.setClipRetention(context, it)
                    prune()
                })
                addView(choice(R.string.clipboard_capacity, ClipCapacity.entries, CAPACITY_NAMES, Prefs::clipCapacity) {
                    Prefs.setClipCapacity(context, it)
                    prune()
                })
            }, inset())
            addView(note(R.string.clipboard_retention_note), inset())
            addView(group().apply {
                addView(choice(R.string.emoji_order, EmojiOrder.entries, EMOJI_NAMES, Prefs::emojiOrder) {
                    Prefs.setEmojiOrder(context, it)
                })
            }, inset(top = 10))
            addView(group().apply {
                addView(clearButton(R.string.clipboard_clear_unpinned, true))
                addView(clearButton(R.string.clipboard_clear_all, false))
            }, inset(top = 10))
        }
    }

    private fun prune() {
        ClipHistory.get(this).run { items(System.currentTimeMillis()); save() }
    }

    private fun clearButton(title: Int, keepPinned: Boolean): View =
        label(getString(title), 15, semibold) { it.danger }.apply {
            gravity = Gravity.CENTER
            pad(16, 16, 16, 16)
            setOnClickListener {
                AlertDialog.Builder(context)
                    .setMessage(if (keepPinned) R.string.clipboard_clear_unpinned_confirm else R.string.clipboard_clear_all_confirm)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.clipboard_delete) { _, _ ->
                        ClipHistory.get(context).run { clear(keepPinned); save() }
                    }.show()
            }
        }

    private companion object {
        val RETENTION_NAMES = mapOf(
            ClipRetention.HOUR to R.string.retention_hour, ClipRetention.DAY to R.string.retention_day,
            ClipRetention.WEEK to R.string.retention_week, ClipRetention.MONTH to R.string.retention_month,
            ClipRetention.FOREVER to R.string.retention_forever,
        )
        val CAPACITY_NAMES = mapOf(ClipCapacity.THIRTY to R.string.capacity_thirty, ClipCapacity.HUNDRED to R.string.capacity_hundred)
        val EMOJI_NAMES = mapOf(EmojiOrder.RECENT to R.string.emoji_recent, EmojiOrder.FREQUENT to R.string.emoji_frequent)
    }
}
