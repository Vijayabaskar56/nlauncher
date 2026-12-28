package com.vijayabaskar.nlauncher.ui

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.UserHandle
import android.provider.DocumentsContract
import com.vijayabaskar.nlauncher.apps.AppShortcut
import com.vijayabaskar.nlauncher.apps.InstalledApp
import com.vijayabaskar.nlauncher.commands.OpenLink
import com.vijayabaskar.nlauncher.commands.QuickAction
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ContactItem
import com.vijayabaskar.nlauncher.search.EventItem
import com.vijayabaskar.nlauncher.search.FileItem
import com.vijayabaskar.nlauncher.system.SystemActions
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.util.TimeZone

/** What each of a row's own actions hands to another app, and what happens when no app takes it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rGB")
class RowActionRunnerTest {
    private val started = mutableListOf<Intent>()

    /** Whether some app takes an intent; every start is recorded either way. */
    private var takes: (Intent) -> Boolean = { true }

    private val context: Context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
        override fun getApplicationContext(): Context = this
        override fun startActivity(intent: Intent) {
            started += intent
            if (!takes(intent)) throw ActivityNotFoundException()
        }
    }
    private val zone = TimeZone.getDefault()

    private val file = FileResult(FileItem(contentUri = "content://media/external/file/7", name = "Lease.pdf", mimeType = "application/pdf"))
    private val article = ArticleResult(ArticleItem(title = "Mercury", url = "https://en.example.org/Mercury", source = "Wikipedia"))

    // 21 December 2026, 19:30 to 21:00 UTC.
    private val dinner = EventItem(eventId = 1, title = "Dinner", beginMs = 1_797_881_400_000, endMs = 1_797_886_800_000, detail = "Tomorrow", place = "12 High Street")

    @Before
    fun useUtc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    @After
    fun restoreZone() = TimeZone.setDefault(zone)

    private fun run(result: LauncherResult, action: ResultAction): Boolean = runBlocking { SystemActions(context).runOwnAction(context, result, action) }

    @Test
    fun everyActionARowCanAskForReachesWhatDoesIt() {
        val asked = mutableListOf<String>()
        val actions = resultRowActions(
            onQuickAction = { quick -> asked += quick.action.toString() },
            onSetFavorite = { result, adds -> asked += "favourite ${result.title} $adds" },
            onAppInfo = { app -> asked += "info ${app.label}" },
            onOwnAction = { result, action -> asked += "${action.name} ${result.title}" },
        )
        val sam = ContactResult(
            ContactItem(lookupKey = "s", lookupUri = "content://contacts/s", name = "Sam", phones = listOf("+44 20 7946 0958", "+44 20 7946 0142"), emails = listOf("sam@example.com")),
        )
        val maps = AppResult(InstalledApp(ComponentName("com.example.maps", ".Main"), UserHandle.getUserHandleForUid(0), userSerial = 0L, label = "Maps"))
        val home = ShortcutResult(AppShortcut("com.example.maps", "home", maps.app.user, 0L, "Home", maps.app.component), maps.app)

        actions.run(sam, ResultAction.Call, null)
        actions.run(sam, ResultAction.Message, "+44 20 7946 0142")
        actions.run(sam, ResultAction.Email, null)
        actions.run(maps, ResultAction.AddToFavourites, null)
        actions.run(maps, ResultAction.RemoveFromFavourites, null)
        actions.run(maps, ResultAction.AppInfo, null)
        actions.run(home, ResultAction.AddToFavourites, null)
        actions.run(home, ResultAction.AppInfo, null)
        val own = listOf(ResultAction.Share, ResultAction.ShowInFolder, ResultAction.CopyLink, ResultAction.Directions)
        for (action in own) actions.run(file, action, null)

        assertEquals(
            listOf(
                QuickAction.Call("+44 20 7946 0958").toString(),
                QuickAction.Message("+44 20 7946 0142").toString(),
                QuickAction.Email("sam@example.com").toString(),
                "favourite Maps true",
                "favourite Maps false",
                "info Maps",
                "favourite Home true",
                "info Maps",
            ) + own.map { action -> "${action.name} Lease.pdf" },
            asked,
        )
    }

    @Suppress("DEPRECATION")
    private fun Intent.shared(): Intent {
        assertEquals(Intent.ACTION_CHOOSER, action)
        return getParcelableExtra(Intent.EXTRA_INTENT)!!
    }

    @Suppress("DEPRECATION")
    @Test
    fun aFileIsSharedByItsAddressWithLeaveToReadIt() {
        assertTrue(run(file, ResultAction.Share))

        val send = started.single().shared()
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("application/pdf", send.type)
        assertEquals(Uri.parse(file.file.contentUri), send.getParcelableExtra(Intent.EXTRA_STREAM))
        assertEquals(Uri.parse(file.file.contentUri), send.clipData?.getItemAt(0)?.uri)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals("the picked app gets the grant through the chooser", Uri.parse(file.file.contentUri), started.single().clipData?.getItemAt(0)?.uri)
    }

    @Test
    fun anEventIsSharedAsTextWithItsDateWrittenOut() {
        assertTrue(run(EventResult(dinner), ResultAction.Share))

        val send = started.single().shared()
        assertEquals("text/plain", send.type)
        assertEquals("Dinner", send.getStringExtra(Intent.EXTRA_SUBJECT))
        val lines = send.getStringExtra(Intent.EXTRA_TEXT).orEmpty().lines()
        assertEquals("Dinner", lines.first())
        assertEquals("12 High Street", lines.last())
        assertTrue("was ${lines[1]}", "21 December 2026" in lines[1] && "19:30" in lines[1] && "21:00" in lines[1])
    }

    @Test
    fun aWholeDayEventIsSharedAsItsOneDayInAnyZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        // Midnight to midnight UTC on 21 December 2026.
        val text = eventShareText(context, dinner.copy(beginMs = 1_797_811_200_000, endMs = 1_797_897_600_000, allDay = true, place = null))
        val lines = text.lines()
        assertEquals(2, lines.size)
        assertTrue("was ${lines[1]}", "21 December 2026" in lines[1] && "22" !in lines[1] && ":" !in lines[1])
    }

    @Test
    fun aLinkIsSharedOrCopied() {
        val typed = CommandResult(OpenLink(url = "https://example.org/a", display = "example.org/a"))
        assertTrue(run(article, ResultAction.Share))
        assertTrue(run(typed, ResultAction.Share))
        assertEquals(listOf(article.article.url, "https://example.org/a"), started.map { it.shared().getStringExtra(Intent.EXTRA_TEXT) })

        assertTrue(run(article, ResultAction.CopyLink))
        val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
        assertEquals(article.article.url, clip?.getItemAt(0)?.text.toString())
        assertEquals("copying opens nothing", 2, started.size)
    }

    @Test
    fun directionsAskGoogleMapsThenAnyMapsApp() {
        takes = { intent -> intent.`package` == null }
        assertTrue(run(EventResult(dinner), ResultAction.Directions))

        assertEquals("com.google.android.apps.maps", started[0].`package`)
        assertEquals("12 High Street", started[0].data?.getQueryParameter("destination"))
        assertEquals("geo:0,0?q=12%20High%20Street", started[1].dataString)
        assertFalse(run(EventResult(dinner.copy(place = null)), ResultAction.Directions))
    }

    @Test
    fun aFilesFolderOpensInTheFilesApp() {
        Robolectric.setupContentProvider(OneFolder::class.java, "media")
        assertTrue(run(file, ResultAction.ShowInFolder))

        val view = started.single()
        assertEquals(Intent.ACTION_VIEW, view.action)
        assertEquals(DocumentsContract.Document.MIME_TYPE_DIR, view.type)
        assertEquals("com.android.externalstorage.documents", view.data?.authority)
        assertEquals("primary:Download/Work", DocumentsContract.getDocumentId(view.data))
        assertEquals("nothing to grant: this app has no right to the folder", 0, view.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Test
    fun aFolderThatCannotOpenFallsBackToTheFilesAppThenDownloads_andSaysNothingItself() {
        Robolectric.setupContentProvider(OneFolder::class.java, "media")
        takes = { false }
        assertFalse(run(file, ResultAction.ShowInFolder))

        assertEquals(listOf(Intent.ACTION_VIEW, Intent.ACTION_MAIN, DownloadManager.ACTION_VIEW_DOWNLOADS), started.map { it.action })
        assertEquals(setOf(Intent.CATEGORY_APP_FILES), started[1].selector?.categories)
        assertNull("the row's notice says it, not a toast as well", ShadowToast.getLatestToast())
    }

    /** A media store that has every file in Download/Work. */
    class OneFolder : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor =
            MatrixCursor(projection).apply { addRow(arrayOf("external_primary", "Download/Work/")) }
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
    }
}
