package com.deepseed.casting.data

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebViewDiagnosticsTest {
    @Test
    fun parsesEvaluateJavascriptStringResult() {
        val jsObject = """
            {"readyState":"complete","title":"Famelack","htmlClass":"is-phone app-ready",
             "bodyTextLength":702,"appContentTextLength":690,"appContentDisplay":"block",
             "appContentVisibility":"visible","appContentContentVisibility":"visible",
             "viewportHeight":699,"appContentHeight":699}
        """.trimIndent()
        val raw = Gson().toJson(jsObject)
        val snapshot = TvPageSnapshot.fromJavascriptResult(raw)
        assertNotNull(snapshot)
        assertEquals("complete", snapshot!!.readyState)
        assertEquals("Famelack", snapshot.title)
        assertEquals(702, snapshot.bodyTextLength)
        assertEquals("visible", snapshot.appContentVisibility)
        assertEquals(699, snapshot.viewportHeight)
        assertEquals(699, snapshot.appContentHeight)
        assertFalse(snapshot.isBlank)
    }

    @Test
    fun treatsCompletePageWithoutTextAsBlank() {
        val snapshot = TvPageSnapshot(readyState = "complete", bodyTextLength = 0, appContentTextLength = 0)
        assertTrue(snapshot.isBlank)
        assertFalse(TvPageSnapshot(readyState = "loading").isBlank)
        assertFalse(
            TvPageSnapshot(
                readyState = "complete",
                bodyTextLength = 702,
                appContentTextLength = 690
            ).isBlank
        )
    }

    @Test
    fun probeSummaryIsReadable() {
        val ok = NativeProbeResult("https://famelack.com/", true, 200, 144000, 123, null)
        assertTrue(ok.shortSummary().contains("HTTP 200"))
        assertTrue(ok.shortSummary().contains("144000"))
        val failed = NativeProbeResult("https://famelack.com/", false, null, 0, 999, "timeout")
        assertTrue(failed.shortSummary().contains("timeout"))
    }
}
