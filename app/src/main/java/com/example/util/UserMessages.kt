package com.example.util

/**
 * Turns an error into text that can be shown to the user.
 *
 * Messages the app creates itself are written in Persian; messages from libraries (Firebase,
 * the platform, I/O) are English and often technical ("An internal error has occurred.
 * [ 7: ]"). Showing those raw was inconsistent and unhelpful, so only messages that contain
 * Persian text are passed through and everything else gets the caller's Persian fallback.
 */
object UserMessages {
    fun of(error: Throwable?, fallback: String): String =
        error?.message?.trim()?.takeIf { it.isNotEmpty() && containsPersian(it) } ?: fallback

    fun containsPersian(text: String): Boolean = text.any { ch ->
        ch in '؀'..'ۿ' || // Arabic block (Persian letters, digits, punctuation)
            ch in 'ﭐ'..'﷿' || // Arabic presentation forms A
            ch in 'ﹰ'..'\uFEFF' // Arabic presentation forms B
    }
}
