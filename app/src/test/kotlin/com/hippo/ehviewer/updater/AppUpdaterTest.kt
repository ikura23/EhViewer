package com.hippo.ehviewer.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {
    @Test
    fun extractsReleaseTagFromRedirectLocation() {
        assertEquals(
            "v1.16.4",
            extractReleaseTagFromLocation("https://github.com/ikura23/EhViewer/releases/tag/v1.16.4"),
        )
        assertEquals(
            "v1.17.0",
            extractReleaseTagFromLocation("/ikura23/EhViewer/releases/tag/v1.17.0?foo=bar#notes"),
        )
        // 尚无正式 Release 时 GitHub 会跳到 /releases，此时安全返回 null
        assertNull(extractReleaseTagFromLocation("https://github.com/ikura23/EhViewer/releases"))
        assertNull(extractReleaseTagFromLocation(null))
        assertNull(extractReleaseTagFromLocation(""))
    }

    @Test
    fun buildsFallbackReleaseMatchingWorkflowAssetNaming() {
        val release = buildFallbackRelease(
            repoName = "ikura23/EhViewer",
            tag = "v1.16.4",
            abi = "arm64-v8a",
        )
        assertEquals("1.16.4", release.version)
        assertEquals(
            "https://github.com/ikura23/EhViewer/releases/download/v1.16.4/EhViewer-v1.16.4-arm64-v8a.apk",
            release.downloadLink,
        )
        assertEquals(
            "https://github.com/ikura23/EhViewer/releases/tag/v1.16.4",
            release.releaseLink,
        )
    }

    @Test
    fun comparesRemoteAndCurrentVersionsCorrectly() {
        assertTrue(isRemoteVersionNewer("v1.16.5", "1.16.4"))
        assertTrue(isRemoteVersionNewer("1.16.4", "1.16.4-SNAPSHOT"))
        assertFalse(isRemoteVersionNewer("v1.16.4", "1.16.4"))
        assertFalse(isRemoteVersionNewer("1.16.3", "1.16.4"))
        assertFalse(isRemoteVersionNewer("", "1.16.4"))
    }

    @Test
    fun respectsAutoCheckScheduleAndIntervalNormalization() {
        assertFalse(shouldAutoCheckUpdate(0, "", "2026-12-09", 0L, 1_000L))
        assertTrue(shouldAutoCheckUpdate(1, "2026-12-08", "2026-12-09", 0L, 1_000L))
        assertFalse(shouldAutoCheckUpdate(1, "2026-12-09", "2026-12-09", 0L, 1_000L))
        assertTrue(shouldAutoCheckUpdate(7, "2026-12-01", "2026-12-09", 0L, 7 * 86_400L))
        assertFalse(shouldAutoCheckUpdate(7, "2026-12-05", "2026-12-09", 100_000L, 100_000L + 3 * 86_400L))

        assertEquals(0, normalizeUpdateInterval(0))
        assertEquals(1, normalizeUpdateInterval(1))
        assertEquals(1, normalizeUpdateInterval(3))
        assertEquals(7, normalizeUpdateInterval(7))
        assertEquals(7, normalizeUpdateInterval(30))
    }
}
