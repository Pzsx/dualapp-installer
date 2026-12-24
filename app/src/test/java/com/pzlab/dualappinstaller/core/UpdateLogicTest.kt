package com.pzlab.dualappinstaller.core

import com.pzlab.dualappinstaller.update.UpdateChecker
import com.pzlab.dualappinstaller.update.UpdateState
import com.pzlab.dualappinstaller.update.pumpWithProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

/**
 * The GitHub Releases updater logic: version tags with a build-date suffix, comparison,
 * release JSON reading, .apk asset picking, safe file names and progress formatting.
 * Nothing here touches the network or Android.
 */
class UpdateLogicTest {

    @Test
    fun versionTagsAreReadAsNumbers() {
        assertEquals(listOf(1, 0, 4), UpdateLogic.versionNumbers("v1.0.4-261224"))
        assertEquals(listOf(1, 0, 5), UpdateLogic.versionNumbers("v1.0.5-261225"))
        assertEquals(listOf(1, 0, 4), UpdateLogic.versionNumbers("1.0.4"))
        assertEquals(listOf(1, 0, 5), UpdateLogic.versionNumbers("V1.0.5"))
        assertEquals(listOf(1, 0, 4), UpdateLogic.versionNumbers(" 1.0.4 "))
        assertEquals(listOf(1, 0, 4), UpdateLogic.versionNumbers("1.0.4+meta"))
        assertEquals(listOf(1, 5), UpdateLogic.versionNumbers("v1.5"))
        assertEquals(listOf(1, 0, 4, 2), UpdateLogic.versionNumbers("1.0.4.2"))
        assertNull(UpdateLogic.versionNumbers(null))
        assertNull(UpdateLogic.versionNumbers(""))
        assertNull(UpdateLogic.versionNumbers("   "))
        assertNull(UpdateLogic.versionNumbers("latest"))
        assertNull(UpdateLogic.versionNumbers("v1.0.x"))
        assertNull(UpdateLogic.versionNumbers("1.0.4.2.1"))
        assertNull(UpdateLogic.versionNumbers("v"))
    }

    @Test
    fun newerBuildDateTagOnSameVersionIsNotAnUpdate() {
        assertEquals(0, UpdateLogic.compareVersions("v1.0.4-261224", "1.0.4"))
        assertFalse(UpdateLogic.isNewer("v1.0.4-261224", "v1.0.4-261224"))
        assertFalse(UpdateLogic.isNewer("v1.0.4-271231", "v1.0.4-261224"))
    }

    @Test
    fun nextVersionTagIsNewerThanCurrent() {
        assertTrue(UpdateLogic.isNewer("v1.0.5-261225", "v1.0.4-261224"))
        assertTrue(UpdateLogic.isNewer("v1.0.5-261225", "1.0.4"))
        assertTrue(UpdateLogic.isNewer("v1.1.0", "1.0.4"))
        assertTrue(UpdateLogic.isNewer("v2.0.0", "1.99.99"))
        assertTrue(UpdateLogic.compareVersions("v1.0.5-261225", "v1.0.4-261224") > 0)
    }

    @Test
    fun olderVersionTagIsNotAnUpdate() {
        assertFalse(UpdateLogic.isNewer("v1.0.3-261224", "v1.0.4-261224"))
        assertFalse(UpdateLogic.isNewer("v1.0.3-261224", "1.0.4"))
        assertFalse(UpdateLogic.isNewer("v1.0.0", "1.0.4"))
        assertTrue(UpdateLogic.compareVersions("v1.0.3-261224", "v1.0.4-261224") < 0)
    }

    @Test
    fun shorterVersionsCountMissingPartsAsZero() {
        assertTrue(UpdateLogic.isNewer("v1.1", "1.0.9"))
        assertFalse(UpdateLogic.isNewer("v1.0", "1.0.4"))
        assertEquals(0, UpdateLogic.compareVersions("1.0", "v1.0.0"))
        assertEquals(0, UpdateLogic.compareVersions("v1.0.4", "1.0.4.0"))
    }

    @Test
    fun anUnreadableTagIsNeverAnUpdate() {
        assertFalse(UpdateLogic.isNewer("nightly", "1.0.4"))
        assertFalse(UpdateLogic.isNewer("", "1.0.4"))
        assertFalse(UpdateLogic.isNewer(null, "1.0.4"))
        assertFalse(UpdateLogic.isNewer("v1.0.x", "1.0.4"))
        // A readable tag still beats nothing stored.
        assertTrue(UpdateLogic.isNewer("v1.0.5-261225", ""))
        assertEquals(0, UpdateLogic.compareVersions("nightly", "release"))
    }

    @Test
    fun semverStripsTheTagPrefixAndBuildDate() {
        assertEquals("1.0.5", UpdateLogic.semver("v1.0.5-261225"))
        assertEquals("1.0.4", UpdateLogic.semver("v1.0.4-261224"))
        assertEquals("1.0.5-261225", UpdateLogic.displayVersion("v1.0.5-261225"))
        assertEquals("1.0.5-261225", UpdateLogic.displayVersion("  V1.0.5-261225 "))
        assertEquals("nightly", UpdateLogic.semver("nightly"))
        assertEquals("", UpdateLogic.displayVersion(null))
    }

    @Test
    fun userAgentCarriesTheAppVersion() {
        assertEquals("DualAppInstaller/1.0.4", UpdateLogic.userAgent("1.0.4"))
        assertEquals("DualAppInstaller/unknown", UpdateLogic.userAgent("  "))
    }

    @Test
    fun pickApkAssetSkipsOtherFiles() {
        val assets = listOf(
            ReleaseAsset("release-notes.txt", "https://example.com/notes.txt", 120L),
            ReleaseAsset("source.zip", "https://example.com/source.zip", 5000L),
            ReleaseAsset("dualapp-installer-v1.0.5-261225.apk", "https://example.com/app.apk", 6_600_000L),
            ReleaseAsset("other.apk", "https://example.com/other.apk", 1L),
        )
        val picked = UpdateLogic.pickApkAsset(assets)!!
        assertEquals("dualapp-installer-v1.0.5-261225.apk", picked.name)
        assertEquals("https://example.com/app.apk", picked.downloadUrl)
        assertEquals(6_600_000L, picked.size)

        // A blank URL is never picked; uppercase extension still counts.
        val blankThenUpper = listOf(
            ReleaseAsset("broken.apk", "  ", 100L),
            ReleaseAsset("APP.APK", "https://example.com/upper.apk", null),
        )
        assertEquals("APP.APK", UpdateLogic.pickApkAsset(blankThenUpper)?.name)

        assertNull(UpdateLogic.pickApkAsset(emptyList()))
        assertNull(UpdateLogic.pickApkAsset(listOf(ReleaseAsset("notes.txt", "https://e/n.txt", 1L))))
    }

    @Test
    fun releaseJsonPicksTheApkAssetAndFields() {
        val json = """
            {
              "tag_name": "v1.0.5-261225",
              "name": "v1.0.5-261225",
              "body": "듀얼앱 설치기 v1.0.5-261225 릴리스\n- 설정 화면\n- 버그 수정",
              "html_url": "https://github.com/Pzsx/dualapp-installer/releases/tag/v1.0.5-261225",
              "published_at": "2026-12-25T01:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {"name": "release-notes.txt", "size": 120, "browser_download_url": "https://example.com/notes.txt"},
                {
                  "name": "dualapp-installer-v1.0.5-261225.apk",
                  "size": 6612345,
                  "state": "uploaded",
                  "browser_download_url": "https://github.com/Pzsx/dualapp-installer/releases/download/v1.0.5-261225/dualapp-installer-v1.0.5-261225.apk"
                }
              ]
            }
        """.trimIndent()

        val release = UpdateLogic.parseRelease(json)!!
        assertEquals("v1.0.5-261225", release.tagName)
        assertEquals("1.0.5", release.semver)
        assertEquals("1.0.5-261225", release.displayVersion)
        assertEquals("v1.0.5-261225", release.title)
        assertTrue(release.notes.startsWith("듀얼앱 설치기 v1.0.5-261225"))
        assertEquals("dualapp-installer-v1.0.5-261225.apk", release.apkName)
        assertEquals(6_612_345L, release.apkSize)
        assertTrue(release.apkUrl!!.endsWith("/v1.0.5-261225/dualapp-installer-v1.0.5-261225.apk"))
        assertEquals("2026-12-25T01:00:00Z", release.publishedAt)
        assertEquals(
            "https://github.com/Pzsx/dualapp-installer/releases/tag/v1.0.5-261225",
            release.htmlUrl,
        )
    }

    @Test
    fun realV103ReleaseIsNotOfferedToA104Install() {
        // releases/latest 응답을 그대로 옮긴 것 — 2026-12-24 03:48Z 게시, 자산은
        // dualapp-installer-v1.0.3-261224.apk (6,560,708 bytes).
        val json = """
            {
              "tag_name": "v1.0.3-261224",
              "name": "v1.0.3-261224",
              "body": "듀얼앱 설치기 v1.0.3-261224 릴리스 (Shizuku 기반 DUAL_APP 프로필 앱 복사 설치)",
              "html_url": "https://github.com/Pzsx/dualapp-installer/releases/tag/v1.0.3-261224",
              "published_at": "2026-12-24T03:48:43Z",
              "assets": [
                {
                  "name": "dualapp-installer-v1.0.3-261224.apk",
                  "size": 6560708,
                  "browser_download_url": "https://github.com/Pzsx/dualapp-installer/releases/download/v1.0.3-261224/dualapp-installer-v1.0.3-261224.apk"
                }
              ]
            }
        """.trimIndent()

        val release = UpdateLogic.parseRelease(json)!!
        assertEquals("1.0.3", release.semver)
        assertEquals(6_560_708L, release.apkSize)

        // A phone on 1.0.4 sees "최신 버전" (with the release kept for re-download);
        // a phone on 1.0.2 would be offered this release.
        val current = UpdateChecker.stateFor("1.0.4", release)
        assertTrue(current is UpdateState.UpToDate)
        assertEquals(release, (current as UpdateState.UpToDate).release)
        assertTrue(UpdateChecker.stateFor("1.0.2", release) is UpdateState.Available)
    }

    @Test
    fun releaseWithoutAnApkOrTagIsHandled() {
        val noApk = UpdateLogic.parseRelease(
            """{"tag_name":"v1.0.5","assets":[{"name":"source.zip","browser_download_url":"https://e/x.zip"}]}"""
        )!!
        assertNull(noApk.apkUrl)
        assertNull(noApk.apkName)
        assertNull(noApk.apkSize)
        assertEquals("v1.0.5", noApk.title.ifBlank { noApk.tagName })
        assertEquals("1.0.5", noApk.semver)

        assertNull(UpdateLogic.parseRelease("""{"tag_name":""}"""))
        assertNull(UpdateLogic.parseRelease("""{"tag_name":"latest"}"""))
        assertNull(UpdateLogic.parseRelease("""{"message":"Not Found"}"""))
        assertNull(UpdateLogic.parseRelease("not json"))
    }

    @Test
    fun stateForNewerReleaseOffersUpdateAndNoReleaseMeansCurrent() {
        val newer = ReleaseInfo(
            tagName = "v1.0.5-261225",
            title = "v1.0.5-261225",
            notes = "설정 화면 · 업데이터",
            apkUrl = "https://example.com/app.apk",
            apkName = "dualapp-installer-v1.0.5-261225.apk",
            apkSize = 100L,
            htmlUrl = "",
            publishedAt = "",
        )
        val available = UpdateChecker.stateFor("1.0.4", newer)
        assertTrue(available is UpdateState.Available)
        assertEquals(newer, (available as UpdateState.Available).release)
        assertEquals("1.0.4", available.current)

        val upToDate = UpdateChecker.stateFor("1.0.5", newer)
        assertTrue(upToDate is UpdateState.UpToDate)
        assertEquals(newer, (upToDate as UpdateState.UpToDate).release)

        val none = UpdateChecker.stateFor("1.0.4", null)
        assertTrue(none is UpdateState.UpToDate)
        assertNull((none as UpdateState.UpToDate).release)
    }

    @Test
    fun safeFileNameRemovesPathCharactersAndKeepsApkExtension() {
        assertEquals(
            "dualapp-installer-v1.0.5-261225.apk",
            UpdateLogic.safeFileName("dualapp-installer-v1.0.5-261225.apk", "v1.0.5-261225"),
        )
        assertEquals("_evil_app.apk", UpdateLogic.safeFileName("../evil/app.apk", "v1.0.5"))
        assertEquals("my_file.apk", UpdateLogic.safeFileName("my file", "v1.0.5"))
        assertEquals(
            "dualapp-installer-1.0.5-261225.apk",
            UpdateLogic.safeFileName(null, "v1.0.5-261225"),
        )
        assertEquals(
            "dualapp-installer-1.0.5.apk",
            UpdateLogic.safeFileName("   ", "v1.0.5"),
        )
        assertEquals("dualapp-installer.apk", UpdateLogic.safeFileName("...", "nightly"))
    }

    @Test
    fun percentIsFlooredAndClamped() {
        assertNull(UpdateLogic.percent(0L, null))
        assertNull(UpdateLogic.percent(100L, 0L))
        assertNull(UpdateLogic.percent(100L, -5L))
        assertEquals(0, UpdateLogic.percent(0L, 1000L))
        assertEquals(50, UpdateLogic.percent(500L, 1000L))
        assertEquals(99, UpdateLogic.percent(999L, 1000L))
        assertEquals(100, UpdateLogic.percent(1000L, 1000L))
        assertEquals(100, UpdateLogic.percent(1500L, 1000L))
        assertEquals(0, UpdateLogic.percent(-10L, 1000L))
    }

    @Test
    fun fractionIsZeroToOne() {
        assertNull(UpdateLogic.fraction(10L, null))
        assertNull(UpdateLogic.fraction(10L, 0L))
        assertEquals(0.5f, UpdateLogic.fraction(500L, 1000L)!!, 0.0001f)
        assertEquals(1f, UpdateLogic.fraction(1000L, 1000L)!!, 0.0001f)
        assertEquals(1f, UpdateLogic.fraction(2000L, 1000L)!!, 0.0001f)
        assertEquals(0f, UpdateLogic.fraction(-1L, 1000L)!!, 0.0001f)
    }

    @Test
    fun bytesAreFormattedWithFixedDecimalMark() {
        assertEquals("0 B", UpdateLogic.formatBytes(0L))
        assertEquals("512 B", UpdateLogic.formatBytes(512L))
        assertEquals("1.5 KB", UpdateLogic.formatBytes(1536L))
        assertEquals("100 KB", UpdateLogic.formatBytes(102400L))
        assertEquals("4.2 MB", UpdateLogic.formatBytes(4_404_019L))
        assertEquals("11.5 MB", UpdateLogic.formatBytes(12_058_624L))
        assertEquals("1.25 GB", UpdateLogic.formatBytes(1_342_177_280L))
        assertEquals("0 B", UpdateLogic.formatBytes(-50L))
    }

    @Test
    fun sizeFormatShowsTotalOnlyWhenKnown() {
        assertEquals("4.2 MB / 11.5 MB", UpdateLogic.formatSize(4_404_019L, 12_058_624L))
        assertEquals("4.2 MB", UpdateLogic.formatSize(4_404_019L, null))
        assertEquals("4.2 MB", UpdateLogic.formatSize(4_404_019L, 0L))
        // Completed download: received == total reads 100%.
        assertEquals(100, UpdateLogic.percent(6_560_708L, 6_560_708L))
        assertEquals("6.3 MB / 6.3 MB", UpdateLogic.formatSize(6_560_708L, 6_560_708L))
    }

    @Test
    fun pumpReportsCumulativeBytesFromZeroToEnd() {
        val data = "hello world".toByteArray()
        val output = ByteArrayOutputStream()
        val seen = ArrayList<Pair<Long, Long?>>()
        val copied = pumpWithProgress(
            input = data.inputStream(),
            output = output,
            totalBytes = data.size.toLong(),
            bufferSize = 4,
            onProgress = { downloaded, total -> seen.add(downloaded to total) },
        )
        assertEquals(data.size.toLong(), copied)
        assertEquals("hello world", output.toString("UTF-8"))
        assertEquals(listOf(0L, 4L, 8L, 11L), seen.map { it.first })
        assertTrue(seen.all { it.second == 11L })
    }

    @Test
    fun pumpWithoutKnownTotalStillCountsEveryByte() {
        val data = ByteArray(10) { it.toByte() }
        val output = ByteArrayOutputStream()
        val seen = ArrayList<Long>()
        val copied = pumpWithProgress(
            input = data.inputStream(),
            output = output,
            totalBytes = null,
            bufferSize = 3,
            onProgress = { downloaded, total ->
                assertNull(total)
                seen.add(downloaded)
            },
        )
        assertEquals(10L, copied)
        assertEquals(data.toList(), output.toByteArray().toList())
        assertEquals(listOf(0L, 3L, 6L, 9L, 10L), seen)
    }
}
