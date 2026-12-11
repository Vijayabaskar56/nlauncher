package com.vijayabaskar.nlauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val BROWSER = "com.example.browser"
private const val NOTES = "com.example.notes"
private const val PERSONAL = 0L
private const val WORK = 10L

private fun record(
    packageName: String = BROWSER,
    shortcutId: String = "new_tab",
    userSerial: Long = PERSONAL,
    isDeclaredInManifest: Boolean = true,
    rank: Int = 0,
    isEnabled: Boolean = true,
    shortLabel: String? = "New tab",
    longLabel: String? = null,
) = ShortcutRecord(
    packageName = packageName,
    shortcutId = shortcutId,
    userSerial = userSerial,
    isDeclaredInManifest = isDeclaredInManifest,
    rank = rank,
    isEnabled = isEnabled,
    shortLabel = shortLabel,
    longLabel = longLabel,
    source = "$packageName/$shortcutId@$userSerial",
)

class ShortcutRulesTest {
    @Test
    fun shortcutLabel_prefersTheShortLabel() {
        assertEquals("New tab", shortcutLabel("New tab", "Open a new tab"))
    }

    @Test
    fun shortcutLabel_fallsBackToTheLongLabelWhenTheShortOneIsBlank() {
        assertEquals("Open a new tab", shortcutLabel("  ", "Open a new tab"))
        assertEquals("Open a new tab", shortcutLabel(null, "Open a new tab"))
    }

    @Test
    fun shortcutLabel_isNullWhenBothAreBlank() {
        assertNull(shortcutLabel("", " "))
        assertNull(shortcutLabel(null, null))
    }

    @Test
    fun shortcutLabel_trimsSurroundingSpace() {
        assertEquals("New tab", shortcutLabel(" New tab\n", null))
    }

    @Test
    fun keptShortcuts_dropDisabledAndUnlabelledShortcuts() {
        val kept = keptShortcuts(
            listOf(
                record(shortcutId = "enabled"),
                record(shortcutId = "disabled", isEnabled = false),
                record(shortcutId = "unlabelled", shortLabel = " ", longLabel = ""),
            ),
        )

        assertEquals(listOf("enabled"), kept.map { it.record.shortcutId })
    }

    @Test
    fun keptShortcuts_carryTheChosenLabel() {
        val kept = keptShortcuts(listOf(record(shortLabel = "", longLabel = "Compose a note")))

        assertEquals("Compose a note", kept.single().label)
    }

    @Test
    fun keptShortcuts_orderByPackageThenProfileThenManifestFirstThenRankThenId() {
        val records = listOf(
            record(packageName = NOTES, shortcutId = "compose"),
            record(shortcutId = "dynamic_first", isDeclaredInManifest = false, rank = 0),
            record(shortcutId = "work_tab", userSerial = WORK),
            record(shortcutId = "manifest_second", rank = 1),
            record(shortcutId = "manifest_first_b", rank = 0),
            record(shortcutId = "manifest_first_a", rank = 0),
        )

        val order = keptShortcuts(records).map { it.record.shortcutId }

        assertEquals(
            listOf("manifest_first_a", "manifest_first_b", "manifest_second", "dynamic_first", "work_tab", "compose"),
            order,
        )
    }

    @Test
    fun shortcutIconKey_dependsOnlyOnItsOwnPackage() {
        val key = ShortcutIconKey(shortcutKey = "shortcut:$BROWSER/new_tab@0", packageName = BROWSER, sizePx = 96)

        assertTrue(key.dependsOn(BROWSER))
        assertFalse(key.dependsOn(NOTES))
    }

    @Test
    fun shortcutIconKey_differsBySize() {
        val small = ShortcutIconKey(shortcutKey = "shortcut:$BROWSER/new_tab@0", packageName = BROWSER, sizePx = 96)
        val large = small.copy(sizePx = 144)

        assertFalse(small == large)
    }
}
