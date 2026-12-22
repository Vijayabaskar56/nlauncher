package com.vijayabaskar.nlauncher.commands

import java.net.URI
import java.net.URISyntaxException
import java.net.URLEncoder
import java.util.Locale
import kotlinx.serialization.Serializable

/** The action a custom quick action sends unless the user picks another: open the address. */
const val DEFAULT_CUSTOM_INTENT_ACTION = "android.intent.action.VIEW"

/** Where a custom action's template takes the typed query, URL-encoded. */
const val QUERY_PLACEHOLDER = "{query}"

/**
 * An intent the user set up as a quick action: [intentAction] on the address [uriTemplate] makes
 * once the query fills its [QUERY_PLACEHOLDER], sent to [packageName] when one is set. Stored in
 * settings; it holds no query text, only the template.
 */
@Serializable
data class CustomIntentAction(
    /** Stable and unique among the user's custom actions; never shown. */
    val id: String,
    val label: String,
    val intentAction: String = DEFAULT_CUSTOM_INTENT_ACTION,
    val uriTemplate: String,
    /** The one app to send it to, or null to let the system choose. */
    val packageName: String? = null,
)

/** An app the user added to search inside, by its package, with the name its row shows. */
data class SearchableApp(val packageName: String, val label: String)

/** What can be wrong with a custom action as the user wrote it. */
enum class CustomActionProblem { BlankLabel, InvalidIntentAction, MissingPlaceholder, InvalidUri, InvalidPackage }

/** Everything wrong with [action]; empty when it can be saved and offered. */
fun customActionProblems(action: CustomIntentAction): Set<CustomActionProblem> = buildSet {
    if (action.label.isBlank()) add(CustomActionProblem.BlankLabel)
    if (!INTENT_ACTION.matches(action.intentAction)) add(CustomActionProblem.InvalidIntentAction)
    if (QUERY_PLACEHOLDER !in action.uriTemplate) {
        add(CustomActionProblem.MissingPlaceholder)
    } else if (!isUsableUri(fillQueryTemplate(action.uriTemplate, SAMPLE_QUERY))) {
        add(CustomActionProblem.InvalidUri)
    }
    val packageName = action.packageName
    if (packageName != null && !isPackageName(packageName)) add(CustomActionProblem.InvalidPackage)
}

/** [template] with every [QUERY_PLACEHOLDER] replaced by [query], URL-encoded. */
fun fillQueryTemplate(template: String, query: String): String {
    // URLEncoder writes a space as `+`, which a path or another app may read literally; `%20` reads the same everywhere.
    val encoded = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
    return template.replace(QUERY_PLACEHOLDER, encoded)
}

/** The action [query] fills in, or null when this stored action is not valid, so it is skipped rather than sent broken. */
fun CustomIntentAction.actionFor(query: String): QuickAction.CustomIntent? {
    if (customActionProblems(this).isNotEmpty()) return null
    return QuickAction.CustomIntent(
        actionId = id,
        label = label.trim(),
        intentAction = intentAction,
        uri = fillQueryTemplate(uriTemplate, query),
        packageName = packageName,
    )
}

/** Whether [name] is shaped like an Android package: two or more dotted parts, each starting with a letter. */
fun isPackageName(name: String): Boolean = PACKAGE_NAME.matches(name)

private const val SAMPLE_QUERY = "sample query"
private val INTENT_ACTION = Regex("[A-Za-z0-9_.]+")
private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

/**
 * A file address would hand another app a path on this phone, which Android refuses to send
 * since 7.0; every other scheme is left to the app that takes it.
 */
private val REFUSED_SCHEMES = setOf("file")

private fun isUsableUri(text: String): Boolean {
    val uri = try {
        URI(text)
    } catch (_: URISyntaxException) {
        return false
    }
    val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
    return scheme !in REFUSED_SCHEMES
}
