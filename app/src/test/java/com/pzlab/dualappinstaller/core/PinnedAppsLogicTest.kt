package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinnedAppsLogicTest {

    private val pickle = AppEntry("com.pickle.client", "Pickle")
    private val kakao = AppEntry("com.kakao.talk", "카카오톡")
    private val chrome = AppEntry("com.android.chrome", "Chrome")
    private val map = AppEntry("com.google.android.apps.maps", "Maps")
    private val alpha = AppEntry("com.example.alpha", "alpha")
    private val apps = listOf(pickle, kakao, chrome, map, alpha)

    @Test
    fun defaultSeedIsPickleOnly() {
        assertEquals(listOf("com.pickle.client"), PinnedAppsLogic.defaultPinned())
    }

    @Test
    fun manualPinAppendsToEnd() {
        val result = PinnedAppsLogic.togglePin(listOf("com.pickle.client"), "com.kakao.talk")
        assertEquals(listOf("com.pickle.client", "com.kakao.talk"), result)
    }

    @Test
    fun manualUnpinRemovesPackage() {
        val result = PinnedAppsLogic.togglePin(
            listOf("com.pickle.client", "com.kakao.talk"),
            "com.pickle.client",
        )
        assertEquals(listOf("com.kakao.talk"), result)
    }

    @Test
    fun unpinLastLeavesEmptyListHonored() {
        val result = PinnedAppsLogic.unpin(listOf("com.pickle.client"), "com.pickle.client")
        assertTrue(result.isEmpty())
        assertEquals("", PinnedAppsLogic.encode(result))
        assertTrue(PinnedAppsLogic.decode(PinnedAppsLogic.encode(result)).isEmpty())
    }

    @Test
    fun pinIsIdempotentAndPreservesOrder() {
        val initial = listOf("com.pickle.client", "com.kakao.talk")
        val result = PinnedAppsLogic.pin(initial, "com.pickle.client")
        assertEquals(initial, result)
    }

    @Test
    fun autoPinOnInstallAppendsToEnd() {
        val result = PinnedAppsLogic.pin(listOf("com.pickle.client", "com.kakao.talk"), "com.android.chrome")
        assertEquals(listOf("com.pickle.client", "com.kakao.talk", "com.android.chrome"), result)
    }

    @Test
    fun manualUnpinRemovesPackageFromMiddle() {
        val result = PinnedAppsLogic.unpin(
            listOf("com.pickle.client", "com.kakao.talk", "com.android.chrome"),
            "com.kakao.talk",
        )
        assertEquals(listOf("com.pickle.client", "com.android.chrome"), result)
    }

    @Test
    fun unpinAbsentPackageIsNoOp() {
        val initial = listOf("com.pickle.client")
        assertEquals(initial, PinnedAppsLogic.unpin(initial, "com.example.none"))
    }

    @Test
    fun moveUpSwapsWithPrevious() {
        val pinned = listOf("com.pickle.client", "com.kakao.talk", "com.android.chrome")
        assertEquals(
            listOf("com.kakao.talk", "com.pickle.client", "com.android.chrome"),
            PinnedAppsLogic.moveUp(pinned, "com.kakao.talk"),
        )
    }

    @Test
    fun moveUpOnFirstItemIsNoOp() {
        val pinned = listOf("com.pickle.client", "com.kakao.talk")
        assertEquals(pinned, PinnedAppsLogic.moveUp(pinned, "com.pickle.client"))
        assertFalse(PinnedAppsLogic.canMoveUp(pinned, "com.pickle.client"))
        assertTrue(PinnedAppsLogic.canMoveUp(pinned, "com.kakao.talk"))
    }

    @Test
    fun moveDownSwapsWithNext() {
        val pinned = listOf("com.pickle.client", "com.kakao.talk", "com.android.chrome")
        assertEquals(
            listOf("com.pickle.client", "com.android.chrome", "com.kakao.talk"),
            PinnedAppsLogic.moveDown(pinned, "com.kakao.talk"),
        )
    }

    @Test
    fun moveDownOnLastItemIsNoOp() {
        val pinned = listOf("com.pickle.client", "com.kakao.talk")
        assertEquals(pinned, PinnedAppsLogic.moveDown(pinned, "com.kakao.talk"))
        assertFalse(PinnedAppsLogic.canMoveDown(pinned, "com.kakao.talk"))
        assertTrue(PinnedAppsLogic.canMoveDown(pinned, "com.pickle.client"))
    }

    @Test
    fun moveUnknownPackageIsNoOpForBothDirections() {
        val pinned = listOf("com.pickle.client", "com.kakao.talk")
        assertEquals(pinned, PinnedAppsLogic.moveUp(pinned, "com.example.none"))
        assertEquals(pinned, PinnedAppsLogic.moveDown(pinned, "com.example.none"))
        assertFalse(PinnedAppsLogic.canMoveUp(pinned, "com.example.none"))
        assertFalse(PinnedAppsLogic.canMoveDown(pinned, "com.example.none"))
    }

    @Test
    fun sortAppsPinnedInCustomOrderThenUnpinnedAlphabetically() {
        val pinned = listOf("com.pickle.client", "com.google.android.apps.maps", "com.kakao.talk")
        val sorted = PinnedAppsLogic.sortApps(apps, pinned)
        assertEquals(
            listOf(
                "com.pickle.client",
                "com.google.android.apps.maps",
                "com.kakao.talk",
                "com.example.alpha",
                "com.android.chrome",
            ),
            sorted.map { it.packageName },
        )
    }

    @Test
    fun sortAppsIgnoresPinnedPackagesNotInstalled() {
        val pinned = listOf("com.example.missing", "com.pickle.client")
        val sorted = PinnedAppsLogic.sortApps(apps, pinned)
        assertEquals("com.pickle.client", sorted.first().packageName)
        assertEquals(apps.size, sorted.size)
    }

    @Test
    fun sortAppsWithEmptyPinnedListIsAlphabetical() {
        val sorted = PinnedAppsLogic.sortApps(apps, emptyList())
        // Latin labels sort before the Korean label ("카카오톡") in code point order.
        assertEquals(
            listOf(
                "com.example.alpha",
                "com.android.chrome",
                "com.google.android.apps.maps",
                "com.pickle.client",
                "com.kakao.talk",
            ),
            sorted.map { it.packageName },
        )
    }

    @Test
    fun searchFilterPreservesPinnedOrder() {
        val pinned = listOf("com.kakao.talk", "com.pickle.client")
        // "com" matches every package name, so all apps remain visible in pinned-first order.
        val all = PinnedAppsLogic.visibleApps(apps, pinned, "com")
        assertEquals(
            listOf("com.kakao.talk", "com.pickle.client", "com.example.alpha", "com.android.chrome", "com.google.android.apps.maps"),
            all.map { it.packageName },
        )
    }

    @Test
    fun searchFilterMatchesLabelCaseInsensitively() {
        val pinned = listOf("com.pickle.client")
        val visible = PinnedAppsLogic.visibleApps(apps, pinned, "CHROME")
        assertEquals(listOf("com.android.chrome"), visible.map { it.packageName })
    }

    @Test
    fun encodeDecodeRoundTripKeepsOrderAndDropsGarbage() {
        val pinned = listOf("com.kakao.talk", "com.pickle.client")
        val encoded = PinnedAppsLogic.encode(pinned)
        assertEquals("com.kakao.talk\ncom.pickle.client", encoded)
        assertEquals(pinned, PinnedAppsLogic.decode(encoded))

        assertEquals(
            listOf("com.kakao.talk", "com.pickle.client"),
            PinnedAppsLogic.decode("\n com.kakao.talk \n\ncom.pickle.client\ncom.kakao.talk\n"),
        )
        assertTrue(PinnedAppsLogic.decode(null).isEmpty())
        assertTrue(PinnedAppsLogic.decode("").isEmpty())
    }

    @Test
    fun isPinnedReflectsList() {
        val pinned = listOf("com.pickle.client")
        assertTrue(PinnedAppsLogic.isPinned(pinned, "com.pickle.client"))
        assertFalse(PinnedAppsLogic.isPinned(pinned, "com.kakao.talk"))
    }
}
