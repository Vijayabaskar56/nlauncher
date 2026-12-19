package com.vijayabaskar.nlauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.vijayabaskar.nlauncher.online.http.HttpGet
import com.vijayabaskar.nlauncher.online.http.OnlineHttpClient
import com.vijayabaskar.nlauncher.online.http.createOnlineHttpClient
import com.vijayabaskar.nlauncher.online.rates.EcbRatesSource
import com.vijayabaskar.nlauncher.online.website.WebsitePreview
import com.vijayabaskar.nlauncher.online.website.WebsiteSource
import com.vijayabaskar.nlauncher.online.website.isFetchableWebUrl
import com.vijayabaskar.nlauncher.online.wikipedia.WikipediaArticle
import com.vijayabaskar.nlauncher.online.wikipedia.WikipediaSource
import com.vijayabaskar.nlauncher.online.wikipedia.wikipediaBaseUrl
import com.vijayabaskar.nlauncher.search.ArticleItem
import com.vijayabaskar.nlauncher.search.ProviderOutput
import com.vijayabaskar.nlauncher.search.SearchProvider
import com.vijayabaskar.nlauncher.search.SearchProviderId
import com.vijayabaskar.nlauncher.search.WebsiteItem
import com.vijayabaskar.nlauncher.settings.DataStoreSettingsRepository
import com.vijayabaskar.nlauncher.settings.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.net.URI
import java.time.Duration
import java.util.Locale

/**
 * The online sources, built once per process around one [OnlineHttpClient], so the providers, the
 * picture loader and the currency rates share its caches. Building it sends nothing.
 */
internal class OnlineServices private constructor(context: Context) {
    val http: OnlineHttpClient = createOnlineHttpClient(context)
    val rates = EcbRatesSource(http)
    private val settings = DataStoreSettingsRepository.getInstance(context).settings

    suspend fun currentSettings(): LauncherSettings = settings.first()

    companion object {
        @Volatile
        private var instance: OnlineServices? = null

        fun get(context: Context): OnlineServices = instance ?: synchronized(this) {
            instance ?: OnlineServices(context.applicationContext).also { built -> instance = built }
        }
    }
}

/**
 * The Wikipedia articles a query names, from the device language's Wikipedia or the user's own
 * wiki. Only the first [WIKIPEDIA_ROWS] show: each row is tall, and more would push the apps up.
 */
internal class WikipediaProvider(private val services: OnlineServices) : SearchProvider<LauncherResult> {
    override val id = SearchProviderId.Wikipedia

    override suspend fun search(query: String): ProviderOutput<LauncherResult> {
        val wiki = wikipediaBaseUrl(services.currentSettings().wikipediaUrl.ifBlank { null }, Locale.getDefault())
        val articles = WikipediaSource(services.http, baseUrl = { wiki }).search(query, WIKIPEDIA_ROWS)
        return ProviderOutput.Ranked(articles.map { article -> articleResultOf(article, wiki) })
    }
}

/** A preview of the site a typed `https` address names. */
internal class WebsiteProvider(services: OnlineServices) : SearchProvider<LauncherResult> {
    private val source = WebsiteSource(services.http)

    override val id = SearchProviderId.Websites

    override suspend fun search(query: String): ProviderOutput<LauncherResult> {
        val preview = source.search(query) ?: return ProviderOutput.empty()
        return ProviderOutput.Ranked(listOfNotNull(websiteResultOf(preview)))
    }
}

internal const val WIKIPEDIA_ROWS = 2

/** The row for [article], found on the wiki at [wikiBaseUrl]. */
internal fun articleResultOf(article: WikipediaArticle, wikiBaseUrl: String): ArticleResult = ArticleResult(
    ArticleItem(
        title = article.title,
        summary = article.extract.ifBlank { null },
        url = article.url,
        imageUrl = article.thumbnailUrl,
        source = wikiName(wikiBaseUrl),
        description = article.description,
    ),
)

/** The row for [preview], or null when it names no title, which a row cannot do without. */
internal fun websiteResultOf(preview: WebsitePreview): WebsiteResult? {
    val title = preview.title ?: preview.siteName ?: preview.description ?: return null
    return WebsiteResult(
        WebsiteItem(
            url = preview.url,
            title = title,
            description = preview.description?.takeUnless { description -> description == title },
            iconUrl = preview.faviconUrl,
        ),
    )
}

/** `Wikipedia` for any language's Wikipedia; a custom wiki by its host. */
private fun wikiName(baseUrl: String): String {
    val host = try {
        URI(baseUrl).host
    } catch (_: Exception) {
        null
    }?.lowercase(Locale.ROOT) ?: return WIKIPEDIA_NAME
    return if (host == "wikipedia.org" || host.endsWith(".wikipedia.org")) WIKIPEDIA_NAME else host
}

private const val WIKIPEDIA_NAME = "Wikipedia"

/**
 * Article lead images and site icons. Fetched only while online results are on, only from public
 * `https` addresses ([isFetchableWebUrl]: a page picks its icon, so it must not point the launcher
 * at the user's network), and kept in memory only, like the results they belong to.
 */
internal class OnlinePictureLoader(private val services: OnlineServices) : ResultImageLoader {
    private val pictures = LruCache<String, ImageBitmap>(MAX_PICTURES)

    override fun cached(result: ProviderResult, sizePx: Int): ImageBitmap? =
        pictureUrlOf(result)?.let { url -> pictures.get(keyOf(url, sizePx)) }

    override suspend fun load(result: ProviderResult, sizePx: Int): ImageBitmap? {
        val url = pictureUrlOf(result)?.takeIf(::isFetchableWebUrl) ?: return null
        val key = keyOf(url, sizePx)
        pictures.get(key)?.let { picture -> return picture }
        if (!services.currentSettings().onlineResults) return null
        val body = services.http.get(
            HttpGet(url = url, cacheTtl = PICTURE_CACHE_TTL, maxBytes = MAX_PICTURE_BYTES, accept = PICTURE_TYPES),
        ) ?: return null
        if (body.truncated) return null
        val picture = withContext(Dispatchers.Default) { decodeSquare(body.bytes, sizePx) } ?: return null
        pictures.put(key, picture)
        return picture
    }

    private fun keyOf(url: String, sizePx: Int) = "$sizePx $url"

    private companion object {
        const val MAX_PICTURES = 48
        const val MAX_PICTURE_BYTES = 512 * 1024
        const val PICTURE_TYPES = "image/webp,image/png,image/jpeg,image/x-icon,image/*;q=0.8"
        val PICTURE_CACHE_TTL: Duration = Duration.ofMinutes(30)
    }
}

private fun pictureUrlOf(result: ProviderResult): String? = when (result) {
    is ArticleResult -> result.article.imageUrl
    is WebsiteResult -> result.website.iconUrl
    else -> null
}

/** [bytes] decoded no larger than needed, then cropped to its centre square at [sizePx]. */
private fun decodeSquare(bytes: ByteArray, sizePx: Int): ImageBitmap? {
    if (sizePx <= 0) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val shortSide = minOf(bounds.outWidth, bounds.outHeight)
    if (shortSide <= 0) return null
    var sample = 1
    while (shortSide / (sample * 2) >= sizePx) sample *= 2
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return null
    val side = minOf(decoded.width, decoded.height)
    val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
    val scaled = if (side == sizePx) square else Bitmap.createScaledBitmap(square, sizePx, sizePx, true)
    return scaled.asImageBitmap()
}
