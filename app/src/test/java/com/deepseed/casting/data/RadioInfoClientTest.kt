package com.deepseed.casting.data

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.IOException

class RadioInfoClientTest {
    @Test(expected = IOException::class)
    fun rejectsInvalidBaseUrl() {
        RadioInfoClient().search("ftp://radio.example", "jazz")
    }

    /**
     * 真站联调，默认不跑；设置环境变量 LIVE_RADIOINFO_TEST=1 后运行：
     *   LIVE_RADIOINFO_TEST=1 ./gradlew :app:testDebugUnitTest --tests "...RadioInfoClientTest"
     */
    @Test
    fun liveSearchAgainstRadioInfoSite() {
        assumeTrue(System.getenv("LIVE_RADIOINFO_TEST") == "1")
        val results = RadioInfoClient().search(AppSettings.DEFAULT_RADIOINFO_URL, "jazz")
        assertTrue("expected search results", results.isNotEmpty())
        assertTrue(results.all { it.url.startsWith("http") })
        assertTrue(results.all { it.name.isNotBlank() })
    }
}
