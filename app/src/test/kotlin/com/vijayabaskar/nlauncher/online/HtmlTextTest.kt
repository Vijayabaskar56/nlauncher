package com.vijayabaskar.nlauncher.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HtmlTextTest {
    @Test
    fun stripsTagsAndCollapsesSpace() {
        assertEquals("Kotlin is a language", htmlToPlainText("<span class=\"searchmatch\">Kotlin</span>  is\n a <b>language</b> "))
    }

    @Test
    fun decodesNamedDecimalAndHexReferences() {
        assertEquals("Tom & Jerry's “show” — ok", decodeHtmlEntities("Tom &amp; Jerry&#039;s &ldquo;show&#x201D; &mdash; ok"))
    }

    @Test
    fun leavesUnknownAndInvalidReferences() {
        assertEquals("&unknown; &#0; &#x110000; a & b", decodeHtmlEntities("&unknown; &#0; &#x110000; a & b"))
    }

    @Test
    fun decodesAnEscapedTagAsText() {
        assertEquals("<b> stays", htmlToPlainText("&lt;b&gt; stays"))
    }

    @Test
    fun resolvesRelativeAndProtocolRelativeReferences() {
        assertEquals("https://example.com/icon.png", resolveWebUrl("https://example.com/a/b", "/icon.png"))
        assertEquals("https://example.com/a/icon.png", resolveWebUrl("https://example.com/a/b", "icon.png"))
        assertEquals("https://cdn.example.com/x.png", resolveWebUrl("https://example.com/", "//cdn.example.com/x.png"))
        assertEquals("https://example.com/my%20icon.png", resolveWebUrl("https://example.com/", "my icon.png"))
    }

    @Test
    fun refusesNonWebReferences() {
        assertNull(resolveWebUrl("https://example.com/", "data:image/png;base64,AAAA"))
        assertNull(resolveWebUrl("https://example.com/", "javascript:alert(1)"))
        assertNull(resolveWebUrl("https://example.com/", "  "))
        assertNull(resolveWebUrl("https://example.com/", null))
        assertNull(resolveWebUrl("https://example.com/", "http://[bad"))
    }
}
