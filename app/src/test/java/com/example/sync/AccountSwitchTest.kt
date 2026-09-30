package com.example.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountSwitchTest {
    @Test
    fun firstSameAndOtherAccount() {
        assertEquals(AccountSwitch.FIRST_ACCOUNT, AccountSwitch.decide(null, "a"))
        assertEquals(AccountSwitch.FIRST_ACCOUNT, AccountSwitch.decide("", "a"))
        assertEquals(AccountSwitch.SAME_ACCOUNT, AccountSwitch.decide("a", "a"))
        assertEquals(AccountSwitch.OTHER_ACCOUNT, AccountSwitch.decide("a", "b"))
    }
}
