package com.deepseed.casting.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebViewCompatTest {
    @Test
    fun removesWebViewMarkersButKeepsChromeMobileTokens() {
        val webViewUa =
            "Mozilla/5.0 (Linux; Android 16; sdk_gphone16k_x86_64 Build/CP21.260330.005; wv) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/145.0.7632.218 " +
                "Mobile Safari/537.36"
        val chromeUa = WebViewCompat.chromeMobileUserAgent(webViewUa)
        assertFalse(chromeUa.contains("; wv"))
        assertFalse(chromeUa.contains("Version/4.0"))
        assertTrue(chromeUa.contains("Chrome/145.0.7632.218"))
        assertTrue(chromeUa.contains("Mobile Safari/537.36"))
        assertEquals(
            "Mozilla/5.0 (Linux; Android 16; sdk_gphone16k_x86_64 Build/CP21.260330.005) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.7632.218 " +
                "Mobile Safari/537.36",
            chromeUa
        )
    }

    @Test
    fun chromeUaPassesThroughWhenAlreadyClean() {
        val ua = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 Chrome/145.0.0.0 Mobile Safari/537.36"
        assertEquals(ua, WebViewCompat.chromeMobileUserAgent(ua))
    }

}
