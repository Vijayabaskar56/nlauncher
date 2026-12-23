package com.vijayabaskar.nlauncher.ui.tags

import com.vijayabaskar.nlauncher.search.ResultKey
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import com.vijayabaskar.nlauncher.settings.SavedResult
import com.vijayabaskar.nlauncher.settings.TagEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TagRulesTest {
    private val app = "1:app:com.a/.Main#0"
    private val contact = "1:contact:k1"
    private val file = "1:file:content://media/1"

    @Test
    fun effectiveTagsKeepTheStoredOrderThenAddTagsOnlyOnItems() {
        val settings = LauncherSettings(
            tagList = listOf(TagEntry("Work", pinned = false), TagEntry("Empty")),
            resultTags = mapOf(app to listOf("work", "zeta"), contact to listOf("Alpha")),
        )

        assertEquals(
            listOf(TagEntry("Work", pinned = false), TagEntry("Empty"), TagEntry("Alpha"), TagEntry("zeta")),
            settings.effectiveTags(),
        )
    }

    @Test
    fun taggedKeysMatchAnyCase() {
        val settings = LauncherSettings(resultTags = mapOf(app to listOf("Work"), contact to listOf("work"), file to listOf("home")))

        assertEquals(listOf(app, contact), settings.taggedKeys("WORK"))
    }

    @Test
    fun aNewTagIsStoredUnpinnedAndEmpty() {
        val settings = LauncherSettings().withNewTag("  Trips ")

        assertEquals(listOf(TagEntry("Trips", pinned = false)), settings.tagList)
        assertEquals(emptyList<String>(), settings.taggedKeys("trips"))
    }

    @Test
    fun aTagFirstTypedOnAnItemStartsUnpinned() {
        val settings = LauncherSettings(tagList = listOf(TagEntry("Work")))
            .withItemTags(app, listOf("work", "Trips"), saved = null)
            .withItemsTagged("Errands", mapOf(contact to null))

        assertEquals(
            listOf(TagEntry("Work"), TagEntry("Trips", pinned = false), TagEntry("Errands", pinned = false)),
            settings.effectiveTags(),
        )
    }

    @Test
    fun aTagOnlyOnItemsFromBeforeTheTagListStaysPinned() {
        // Tags migrated from an older build sit on items with no list entry; they keep their chip.
        val settings = LauncherSettings(resultTags = mapOf(app to listOf("Travel")))

        assertEquals(listOf(TagEntry("Travel")), settings.effectiveTags())
    }

    @Test
    fun aNewTagThatExistsInAnyCaseChangesNothing() {
        val settings = LauncherSettings(resultTags = mapOf(app to listOf("Work")))

        assertSame(settings, settings.withNewTag("work"))
        assertSame(settings, settings.withNewTag("   "))
    }

    @Test
    fun renamingMovesEveryItemAndKeepsThePlace() {
        val settings = LauncherSettings(
            tagList = listOf(TagEntry("Work"), TagEntry("Home", pinned = false)),
            resultTags = mapOf(app to listOf("work", "chat"), contact to listOf("Home")),
        )

        val renamed = settings.withTagRenamed("home", "Family")

        assertEquals(listOf(TagEntry("Work"), TagEntry("Family", pinned = false)), renamed.tagList)
        assertEquals(mapOf(app to listOf("work", "chat"), contact to listOf("Family")), renamed.resultTags)
    }

    @Test
    fun renamingOntoAnotherTagMergesThem() {
        val settings = LauncherSettings(
            tagList = listOf(TagEntry("Work"), TagEntry("Job")),
            resultTags = mapOf(app to listOf("Job", "Work"), contact to listOf("Job")),
        )

        val merged = settings.withTagRenamed("Job", "work")

        assertEquals(listOf(TagEntry("Work")), merged.tagList)
        assertEquals(mapOf(app to listOf("Work"), contact to listOf("Work")), merged.resultTags)
    }

    @Test
    fun aRenameMergesOnlyWithAnotherTagsName() {
        val tags = listOf(TagEntry("Work"), TagEntry("Home"))

        assertEquals(TagEntry("Home"), tags.mergeTarget(from = "Work", to = " home "))
        assertEquals("its own name in another case", null, tags.mergeTarget(from = "Work", to = "WORK"))
        assertEquals(null, tags.mergeTarget(from = "Work", to = "Office"))
    }

    @Test
    fun deletingATagUntagsItsItems() {
        val settings = LauncherSettings(
            tagList = listOf(TagEntry("Work")),
            resultTags = mapOf(app to listOf("work", "chat"), contact to listOf("Work")),
        )

        val deleted = settings.withoutTag("WORK")

        assertEquals(emptyList<TagEntry>(), deleted.tagList)
        assertEquals(mapOf(app to listOf("chat")), deleted.resultTags)
        assertFalse(deleted.effectiveTags().any { tag -> tag.name.equals("work", ignoreCase = true) })
    }

    @Test
    fun movingATagStoresTheWholeOrder() {
        val settings = LauncherSettings(tagList = listOf(TagEntry("B")), resultTags = mapOf(app to listOf("A"), contact to listOf("C")))

        val moved = settings.withTagMoved("C", -2)

        assertEquals(listOf("C", "B", "A"), moved.tagList.map(TagEntry::name))
        assertSame(moved, moved.withTagMoved("C", -1))
    }

    @Test
    fun pinningStoresTheFlag() {
        val settings = LauncherSettings(resultTags = mapOf(app to listOf("Work")))

        val unpinned = settings.withTagPinned("work", pinned = false)

        assertEquals(listOf(TagEntry("Work", pinned = false)), unpinned.effectiveTags())
    }

    @Test
    fun itemsAddedToATagKeepTheirOtherTagsAndAreSaved() {
        val saved = SavedResult(title = "Ada")
        val settings = LauncherSettings(tagList = listOf(TagEntry("People")), resultTags = mapOf(app to listOf("chat")))

        val tagged = settings.withItemsTagged("people", mapOf(app to null, contact to saved))

        assertEquals(mapOf(app to listOf("chat", "People"), contact to listOf("People")), tagged.resultTags)
        assertEquals(mapOf(contact to saved), tagged.savedResults)
    }

    @Test
    fun anItemRemovedFromItsLastTagIsUntagged() {
        val settings = LauncherSettings(resultTags = mapOf(app to listOf("Work"), contact to listOf("Work", "Home")))

        val removed = settings.withoutItemInTag("work", app).withoutItemInTag("Work", contact)

        assertEquals(mapOf(contact to listOf("Home")), removed.resultTags)
    }

    @Test
    fun itemTagsAreCleanedAndAnEmptyListUntags() {
        val settings = LauncherSettings().withItemTags(file, listOf(" work ", "Work", ""), SavedResult(title = "Report.pdf"))

        assertEquals(mapOf(file to listOf("work")), settings.resultTags)
        assertEquals(setOf(file), settings.savedResults.keys)
        assertEquals(emptyMap<String, List<String>>(), settings.withItemTags(file, emptyList(), null).resultTags)
    }

    @Test
    fun aFavouriteIsPlacedAfterTheRowItWasDroppedUnder() {
        val settings = LauncherSettings(favoriteResults = listOf(app, contact, file))

        assertEquals(listOf(contact, file, app), settings.withFavoritePlacedAfter(app, file).favoriteResults)
        assertEquals(listOf(file, app, contact), settings.withFavoritePlacedAfter(file, null).favoriteResults)
        assertEquals("a row that is gone moves nothing", settings, settings.withFavoritePlacedAfter(file, "1:file:gone"))
    }

    @Test
    fun aRemovedFavouriteGoesBackWhereItWas() {
        val settings = LauncherSettings(favoriteResults = listOf(app, contact, file))
        val removed = settings.withFavorite(contact, isFavorite = false, saved = null)

        assertEquals(settings, removed.withFavoritePlacedAfter(contact, app))
        assertEquals("last when the one above it left too", listOf(file, contact), removed.withFavorite(app, isFavorite = false, saved = null).withFavoritePlacedAfter(contact, app).favoriteResults)
    }

    @Test
    fun anItemPutBackInATagKeepsItsPlaceThere() {
        val settings = LauncherSettings(
            tagList = listOf(TagEntry("Work")),
            resultTags = mapOf(app to listOf("Work"), contact to listOf("Work"), file to listOf("Work", "Home")),
        )

        val restored = settings.withoutItemInTag("Work", contact).withItemTaggedAfter(TagEntry("Work"), contact, after = app, saved = null)
        val restoredFirst = settings.withoutItemInTag("Work", app).withItemTaggedAfter(TagEntry("Work"), app, after = null, saved = null)
        val stillTagged = settings.withoutItemInTag("Work", file).withItemTaggedAfter(TagEntry("Work"), file, after = null, saved = null)

        assertEquals(listOf(app, contact, file), restored.taggedKeys("Work"))
        assertEquals(listOf(app, contact, file), restoredFirst.taggedKeys("Work"))
        assertEquals("another tag held its place", listOf(app, contact, file), stillTagged.taggedKeys("Work"))
        assertEquals(setOf("Home", "Work"), stillTagged.resultTags.getValue(file).toSet())
    }

    @Test
    fun anItemPutBackGoesLastWhenTheOneAboveItLeftToo() {
        val settings = LauncherSettings(tagList = listOf(TagEntry("Work")), resultTags = mapOf(file to listOf("Work")))

        assertEquals(listOf(file, contact), settings.withItemTaggedAfter(TagEntry("Work"), contact, after = app, saved = null).taggedKeys("Work"))
    }

    @Test
    fun anItemPutBackHasItsSavedNameAgain() {
        // Storing drops what no mark names, so an Undo finds the name gone.
        val saved = SavedResult(title = "Ada")
        val stored = LauncherSettings(tagList = listOf(TagEntry("Work")))

        assertEquals(mapOf(contact to saved), stored.withItemTaggedAfter(TagEntry("Work"), contact, after = null, saved = saved).savedResults)
        assertEquals(mapOf(contact to saved), stored.withFavoritePlacedAfter(contact, after = null, saved = saved).savedResults)
        assertEquals("the one above it left too", mapOf(contact to saved), stored.withFavoritePlacedAfter(contact, after = app, saved = saved).savedResults)
    }

    @Test
    fun aTagThatLeftWithItsLastItemComesBackPinnedAsItWas() {
        val settings = LauncherSettings(resultTags = mapOf(app to listOf("Work")))
        val tag = settings.effectiveTags().single()

        val restored = settings.withoutItemInTag("Work", app).withItemTaggedAfter(tag, app, after = null, saved = null)

        assertEquals(listOf(TagEntry("Work", pinned = true)), restored.effectiveTags())
        assertEquals(listOf(app), restored.taggedKeys("Work"))
    }

    @Test
    fun favouritesToggle() {
        val saved = SavedResult(title = "Ada")
        val settings = LauncherSettings(favoriteResults = listOf(app))
            .withFavorite(contact, isFavorite = true, saved = saved)
            .withFavorite(file, isFavorite = true, saved = null)

        assertEquals(listOf(app, contact, file), settings.favoriteResults)
        assertEquals(saved, settings.savedResults[contact])
        assertEquals(listOf(app, file), settings.withFavorite(contact, isFavorite = false, saved = null).favoriteResults)
        assertTrue(settings.isFavorite(contact))
    }

    @Test
    fun appsHideByIdAndEverythingElseByKey() {
        val appKey = ResultKey(ResultKind.App, "com.a/.Main#0")
        val contactKey = ResultKey(ResultKind.Contact, "k1")

        val hidden = LauncherSettings()
            .withHidden(appKey, isHidden = true, saved = null)
            .withHidden(contactKey, isHidden = true, saved = SavedResult(title = "Ada"))

        assertEquals(setOf("com.a/.Main#0"), hidden.hiddenApps)
        assertEquals(setOf(contact), hidden.hiddenResults)
        assertTrue(hidden.isHidden(appKey))
        assertTrue(hidden.isHidden(contactKey))
        val shown = hidden.withHidden(appKey, isHidden = false, saved = null).withHidden(contactKey, isHidden = false, saved = null)
        assertFalse(shown.isHidden(appKey))
        assertFalse(shown.isHidden(contactKey))
    }
}
