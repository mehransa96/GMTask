package com.example.util

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseCheckTest {
    private fun release(tag: String, suffix: String) = JSONObject(
        """{"tag_name":"$tag","draft":false,"prerelease":false,
           "assets":[{"name":"GMTask-$tag$suffix","state":"uploaded","size":123}]}"""
    )

    @Test fun platformSpecificAssetsAndNumericOrdering() {
        val win = release("v2.10.0", "-windows-portable.zip")
        assertNull(ReleaseCheck.available(win, "2.9.0", false))
        assertEquals("v2.10.0", ReleaseCheck.available(win, "2.9.0", true))
        val apk = release("v2.0.1", ".apk")
        assertEquals("v2.0.1", ReleaseCheck.available(apk, "2.0.0", false))
        assertNull(ReleaseCheck.available(apk, "2.0.0", true))
        assertNull(ReleaseCheck.available(apk, "2.0.1", false))
        assertNull(ReleaseCheck.available(apk, "2.1.0", false))
    }

    @Test fun ignoresDraftsPreviewsUntrustedTagsAndIncompleteFiles() {
        for (key in listOf("draft", "prerelease")) {
            assertNull(ReleaseCheck.available(release("v3.0.0", ".apk").put(key, true), "2.0.0", false))
        }
        for (tag in listOf("v3.0.0-rc1", "v3.0.0/abc", "v99999999999.0.0")) {
            assertNull(ReleaseCheck.available(release(tag, ".apk"), "2.0.0", false))
        }
        val apk = release("v3.0.0", ".apk")
        apk.getJSONArray("assets").getJSONObject(0).put("size", 0)
        assertNull(ReleaseCheck.available(apk, "2.0.0", false))
    }
}
