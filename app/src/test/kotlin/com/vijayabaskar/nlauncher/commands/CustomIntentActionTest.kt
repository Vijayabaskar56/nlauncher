package com.vijayabaskar.nlauncher.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomIntentActionTest {
    private val duckDuckGo = CustomIntentAction(
        id = "d",
        label = "DuckDuckGo",
        uriTemplate = "https://duckduckgo.com/?q={query}",
    )

    @Test
    fun theQueryIsUrlEncodedWithSpacesAsPercentTwenty() {
        assertEquals("https://duckduckgo.com/?q=caf%C3%A9%20%26%20bar%3F", fillQueryTemplate(duckDuckGo.uriTemplate, "café & bar?"))
    }

    @Test
    fun everyPlaceholderIsFilled() {
        assertEquals("app://a/hi?x=hi", fillQueryTemplate("app://a/{query}?x={query}", "hi"))
    }

    @Test
    fun aFileUriIsAProblem() {
        assertEquals(setOf(CustomActionProblem.InvalidUri), customActionProblems(duckDuckGo.copy(uriTemplate = "file:///sdcard/{query}")))
    }

    @Test
    fun theDefaultActionIsView() {
        assertEquals("android.intent.action.VIEW", DEFAULT_CUSTOM_INTENT_ACTION)
    }

    @Test
    fun aValidActionHasNoProblems() {
        assertTrue(customActionProblems(duckDuckGo).isEmpty())
        assertTrue(customActionProblems(duckDuckGo.copy(uriTemplate = "geo:0,0?q={query}", packageName = "com.google.android.apps.maps")).isEmpty())
    }

    @Test
    fun aBlankLabelIsAProblem() {
        assertEquals(setOf(CustomActionProblem.BlankLabel), customActionProblems(duckDuckGo.copy(label = "  ")))
    }

    @Test
    fun aBlankOrSpacedIntentActionIsAProblem() {
        assertEquals(setOf(CustomActionProblem.InvalidIntentAction), customActionProblems(duckDuckGo.copy(intentAction = "")))
        assertEquals(setOf(CustomActionProblem.InvalidIntentAction), customActionProblems(duckDuckGo.copy(intentAction = "android intent")))
    }

    @Test
    fun aTemplateWithoutThePlaceholderIsAProblem() {
        assertEquals(setOf(CustomActionProblem.MissingPlaceholder), customActionProblems(duckDuckGo.copy(uriTemplate = "https://duckduckgo.com/")))
    }

    @Test
    fun aTemplateThatIsNotAUriOnceFilledIsAProblem() {
        listOf("duckduckgo.com/?q={query}", "https://exa mple.com/{query}", "{query}", "ht tp://x/{query}").forEach { template ->
            assertEquals(template, setOf(CustomActionProblem.InvalidUri), customActionProblems(duckDuckGo.copy(uriTemplate = template)))
        }
    }

    @Test
    fun aMalformedPackageIsAProblem() {
        listOf("youtube", "com..x", "com.x y", "1com.x").forEach { name ->
            assertEquals(name, setOf(CustomActionProblem.InvalidPackage), customActionProblems(duckDuckGo.copy(packageName = name)))
        }
    }

    @Test
    fun anActionForAQueryFillsTheTemplateAndKeepsTheRest() {
        val action = duckDuckGo.copy(packageName = "com.duckduckgo.mobile.android").actionFor("red panda")

        assertEquals(
            QuickAction.CustomIntent(
                actionId = "d",
                label = "DuckDuckGo",
                intentAction = DEFAULT_CUSTOM_INTENT_ACTION,
                uri = "https://duckduckgo.com/?q=red%20panda",
                packageName = "com.duckduckgo.mobile.android",
            ),
            action,
        )
    }

    @Test
    fun aBlankPackageLetsTheSystemChoose() {
        assertNull(duckDuckGo.actionFor("x")?.packageName)
    }

    @Test
    fun anInvalidStoredActionOffersNothing() {
        assertNull(duckDuckGo.copy(uriTemplate = "nothing here").actionFor("x"))
        assertNull(duckDuckGo.copy(label = "").actionFor("x"))
    }
}
