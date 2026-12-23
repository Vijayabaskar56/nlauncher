package com.vijayabaskar.nlauncher.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Process
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.CustomEngine
import com.vijayabaskar.nlauncher.commands.SearchEngine
import com.vijayabaskar.nlauncher.commands.defaultQuickActionOrder
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.ProviderState
import com.vijayabaskar.nlauncher.search.SearchParts
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.UsageHistory
import com.vijayabaskar.nlauncher.system.SystemActions
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** One broken part of search costs its own results, never the launcher. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchFaultsTest {
    private val faults = mutableListOf<String>()
    private val parts = SearchParts { part, _ -> faults += part }

    private fun app(label: String) = InstalledApp(ComponentName("com.example.${label.hashCode()}", "Main"), Process.myUserHandle(), 0, label)
    private val zoom = app("Zoom Call")

    /** Fails whatever reads the user's engines, as a slip in one of the query rules would. */
    private val brokenEngines = object : AbstractList<CustomEngine>() {
        override val size: Int get() = error("broken")
        override fun get(index: Int): CustomEngine = error("broken")
    }

    private fun sectionsFor(query: String, engines: List<CustomEngine>, parts: SearchParts = this.parts) = matchSections(
        candidates = listOf(appSearchCandidate(zoom, emptyMap())),
        history = UsageHistory(),
        query = query,
        nowMs = 0,
        rates = null,
        defaultCurrency = "EUR",
        quickActions = QuickActionContext(defaultQuickActionOrder, SearchEngine.Google, engines, LocalDate.of(2026, 12, 20), ZoneOffset.UTC, dayFirst = true),
        parts = parts,
    )

    @Test
    fun aBrokenQueryRuleLeavesTheMatchingApps() {
        val sections = sectionsFor("zoom c", brokenEngines)

        val matches = sections.single { section -> section.kind == ResultSectionKind.Results }
        assertEquals(listOf("Zoom Call"), matches.results.map(LauncherResult::title))
        assertEquals(true, "commands" in faults)
    }

    @Test
    fun nothingIsReportedWhenNothingBreaks() {
        sectionsFor("zoom c", emptyList())
        assertEquals(emptyList<String>(), faults)
    }

    @Test
    fun testsAndDebugBuildsStillStopOnAFault() {
        assertThrows(IllegalStateException::class.java) { sectionsFor("zoom c", brokenEngines, SearchParts.Loud) }
    }

    @Test
    fun aPartThatRecursesTooDeepIsContainedAndACancelledOneIsNot() {
        fun endless(depth: Int): Int = endless(depth + 1) + 1

        assertEquals(-1, parts.run("deep", { -1 }) { endless(0) })
        assertThrows(CancellationException::class.java) { parts.run("cancelled", { }) { throw CancellationException() } }
        assertEquals(listOf("deep"), faults)
    }

    @Test
    fun oneSourcesBrokenRowLeavesTheOtherSources() {
        // A contact with no lookup key cannot be named, so reading its key throws.
        val nameless = ContactResult(ContactItem(lookupKey = "", lookupUri = "content://contacts/0", name = "Maya"))
        val file = FileResult(FileItem(contentUri = "content://media/1", name = "maya.pdf"))

        val sections = providerSections(
            "maya",
            mapOf(SearchProviderId.Contacts to ProviderState.Ready, SearchProviderId.Files to ProviderState.Ready),
            mapOf(SearchProviderId.Contacts to ProviderOutput.Ranked(listOf(nameless)), SearchProviderId.Files to ProviderOutput.Ranked(listOf(file))),
            UsageHistory(),
            hiddenKeys = emptySet(),
            nowMs = 0,
            searchParts = parts,
        )

        assertEquals(listOf("maya.pdf"), sections.flatMap(ResultSection::results).map(LauncherResult::title))
        assertEquals(listOf("Contacts"), faults)
    }

    @Test
    fun allAppsGivesEachLetterOneHeading() {
        val names = listOf("Zoom", "Über", "Uber", "🔥 Fire", "1Password", "École", "Eat", "~tilde", "Maps")

        val letters = inLetterOrder(names.map { name -> AppResult(app(name)) }).map { row -> alphabetRailLetter(row.title) }

        val headings = letters.filterIndexed { index, letter -> index == 0 || letters[index - 1] != letter }
        assertEquals(headings.distinct(), headings)
        assertEquals(names.size, letters.size)
    }

    @Test
    fun aHandOffTheSystemRefusesSaysSoInsteadOfCrashing() {
        // What Android throws for a pasted text too long to pass to another app.
        val refusing = object : Application() {
            init {
                attachBaseContext(RuntimeEnvironment.getApplication())
            }

            override fun getApplicationContext() = this
            override fun startActivity(intent: Intent) = throw RuntimeException("Failure from system")
        }

        assertFalse(SystemActions(refusing).openLink("https://example.com"))
        assertFalse(SystemActions(refusing).openWallpaper())
    }

    @Test
    fun aContactsPhotoLoads() = runTest {
        val png = ByteArrayOutputStream().also { out -> Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, out) }
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        shadowOf(resolver).registerInputStreamSupplier(Uri.parse("content://contacts/1/photo")) { ByteArrayInputStream(png.toByteArray()) }
        val maya = ContactResult(ContactItem("k1", "content://contacts/1", "Maya", photoUri = "content://contacts/1/photo"))

        assertNotNull(contactPhotoLoader(resolver).load(maya, 32))
    }
}
