package com.vijayabaskar.nlauncher.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vijayabaskar.nlauncher.R
import com.vijayabaskar.nlauncher.files.FileAccess
import com.vijayabaskar.nlauncher.files.READ_MEDIA_IMAGES
import com.vijayabaskar.nlauncher.files.READ_MEDIA_VIDEO
import com.vijayabaskar.nlauncher.files.READ_MEDIA_VISUAL_USER_SELECTED
import com.vijayabaskar.nlauncher.files.canGrantAllFiles
import com.vijayabaskar.nlauncher.search.ResultFilter
import com.vijayabaskar.nlauncher.search.SearchFilters
import com.vijayabaskar.nlauncher.system.Permissions
import com.vijayabaskar.nlauncher.system.SystemActions
import com.vijayabaskar.nlauncher.theme.V2Spacing

// What Search offers beside file results when it can read only some of them.

/**
 * Whether Search says that documents need access to all files: only while files are all it shows,
 * the query matched one, and [access] covers media but not documents. Someone who shared only some
 * photos is offered more of those instead, and Android before 11 has no such access to give.
 */
internal fun offersDocumentsAccess(filters: SearchFilters, sections: List<ResultSection>, access: FileAccess, sdkInt: Int): Boolean =
    access == FileAccess.Media && canGrantAllFiles(sdkInt) && filters.showsOnly(ResultFilter.Files) &&
        sections.any { section -> section.results.any { result -> result is FileResult } }

/** What Allow on the [DocumentsAccessRow] runs, or null while that row does not show; see [offersDocumentsAccess]. */
@Composable
internal fun rememberDocumentsAccessAsk(filters: SearchFilters, sections: List<ResultSection>): (() -> Unit)? {
    val context = LocalContext.current
    val permissions = remember(context) { Permissions.getInstance(context) }
    val readable by permissions.readableFiles.collectAsStateWithLifecycle()
    val ask: () -> Unit = remember(context) {
        { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) SystemActions(context).openAllFilesAccess() }
    }
    return ask.takeIf { offersDocumentsAccess(filters, sections, readable.access, Build.VERSION.SDK_INT) }
}

/** The quiet line under file results that says why no document is among them, with Allow. */
@Composable
internal fun DocumentsAccessRow(onAllow: () -> Unit, modifier: Modifier = Modifier) {
    AccessPlate(title = stringResource(R.string.access_documents_row), onAllow = onAllow, modifier = modifier) {
        Spacer(Modifier.width(V2Spacing.searchPillGap))
    }
}

/**
 * Asks again which photos to share, or null unless the user shared only some (Android 14 and
 * later). Android then shows its photo picker, and Search looks again once it closes.
 */
@Composable
internal fun rememberSharePhotosAsk(): (() -> Unit)? {
    val context = LocalContext.current
    val permissions = remember(context) { Permissions.getInstance(context) }
    val readable by permissions.readableFiles.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions.onPhotosPicked() }
    val ask: () -> Unit = remember(launcher) { { launcher.launch(PhotoPermissions) } }
    return ask.takeIf { readable.access == FileAccess.SomePhotos }
}

/** Asked together, these bring up the photo picker again; audio is left out, so no dialog about it follows. */
private val PhotoPermissions = arrayOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED)
