package com.deepseed.casting.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlTextTest {
    @Test
    fun decodesNamedEntities() {
        assertEquals(
            "A & B < C > D \" ' …",
            HtmlText.unescape("A &amp; B &lt; C &gt; D &quot; &#39; &hellip;")
        )
        assertEquals("中", HtmlText.unescape("&#x4E2D;"))
        assertEquals("A", HtmlText.unescape("&#65;"))
        assertEquals("&unknown;", HtmlText.unescape("&unknown;"))
        assertEquals("plain text", HtmlText.unescape("plain text"))
    }
}
