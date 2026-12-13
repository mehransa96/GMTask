package com.example.util

import com.example.util.SessionDiagnostics.Event
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionDiagnosticsTest {
    @Test fun boundedReportContainsOnlyBuildAndEventCodes() {
        val log = SessionDiagnostics()
        log.record(Event.START)
        repeat(31) { log.record(Event.BACKUP_READ_FAILED) }
        log.record(Event.CLOUD_INIT_FAILED)
        assertEquals(
            "GMTask build=18 Android API=35\n" + "BACKUP_READ_FAILED\n".repeat(31) + "CLOUD_INIT_FAILED\n",
            log.report(18, 35)
        )
        assertEquals("GMTask build=18 Android API=35\n", SessionDiagnostics().report(18, 35))
    }
}
