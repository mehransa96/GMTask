package com.example.calendar

/** Runs [block] with Persian (۱۲۳) display digits, then restores the previous setting. */
fun <T> withPersianDigits(block: () -> T): T {
    val previous = PersianText.usePersianDigits
    PersianText.usePersianDigits = true
    try {
        return block()
    } finally {
        PersianText.usePersianDigits = previous
    }
}
