package com.example.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** Opens the system share sheet with plain [text] (messengers, email, notes apps). */
fun Context.shareText(text: String, chooserTitle: String) {
    // The share sheet passes the text through a size-limited system buffer; a very long text
    // would crash the hand-over, so it goes out as a .txt file instead.
    if (text.length > MAX_SHARE_CHARS) {
        Toast.makeText(this, "متن برای اشتراک‌گذاری مستقیم طولانی است؛ از «ذخیره به‌صورت فایل متنی» استفاده کنید", Toast.LENGTH_LONG).show()
        return
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "برنامه‌ای برای اشتراک‌گذاری پیدا نشد", Toast.LENGTH_SHORT).show()
    }
}

/** Longest text handed to the share sheet directly (well under the system's ~1 MB buffer). */
const val MAX_SHARE_CHARS = 200_000
