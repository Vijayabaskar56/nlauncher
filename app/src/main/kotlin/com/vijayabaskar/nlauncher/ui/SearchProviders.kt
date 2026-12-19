package com.vijayabaskar.nlauncher.ui

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import com.vijayabaskar.nlauncher.search.ResultKind
import com.vijayabaskar.nlauncher.search.SearchProvider
import com.vijayabaskar.nlauncher.search.SearchProviderId

/**
 * One search provider the launcher runs. [create] is called once, by the view model, with the
 * application context; Settings lists the provider by [id] without creating it.
 */
internal class ProviderRegistration(
    val id: SearchProviderId,
    val create: (Context) -> SearchProvider<LauncherResult>,
)

/**
 * Every provider the launcher runs, besides apps, shortcuts and settings, which are searched
 * together in the view model. A batch adds its provider with one line here; Search then runs it
 * and Settings shows its switch and permission state. Nothing is registered until a provider
 * exists, so neither Search nor Settings offers a source that finds nothing.
 */
internal val providerRegistry: List<ProviderRegistration> = listOf(
    ProviderRegistration(SearchProviderId.Wikipedia) { context -> WikipediaProvider(OnlineServices.get(context)) },
    ProviderRegistration(SearchProviderId.Websites) { context -> WebsiteProvider(OnlineServices.get(context)) },
)

/**
 * Sources that feed a command rather than a section of their own, so they run no search: currency
 * rates answer a conversion through `commandsFor`. Settings lists their switches after the providers'.
 */
internal val commandSourceIds: List<SearchProviderId> = listOf(SearchProviderId.Currency)

/**
 * Draws pictures for one kind of provider row, such as contact photos. Return the picture square
 * and uncropped, at [load]'s size; the row crops it to its round plate.
 */
internal interface ResultImageLoader {
    suspend fun load(result: ProviderResult, sizePx: Int): ImageBitmap?

    /** [load]'s picture if it is in memory; cheap enough to call while composing. */
    fun cached(result: ProviderResult, sizePx: Int): ImageBitmap?
}

/** Picture loaders by result kind. A kind with none draws its glyph. A batch adds its loader with one line here. */
internal fun resultImageLoaders(context: Context): Map<ResultKind, ResultImageLoader> {
    val onlinePictures = OnlinePictureLoader(OnlineServices.get(context))
    return mapOf(
        ResultKind.Article to onlinePictures,
        ResultKind.Website to onlinePictures,
    )
}
