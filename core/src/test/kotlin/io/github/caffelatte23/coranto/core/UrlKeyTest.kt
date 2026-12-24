package io.github.caffelatte23.coranto.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UrlKeyTest {
    @Test
    fun dropsSchemeTrackingSlashAndFragment() {
        assertEquals("example.com/a", urlKey("http://Example.com/a/?utm_source=x&fbclid=1#top"))
        assertEquals(urlKey("https://example.com/a"), urlKey("http://example.com:80/a/"))
    }

    @Test
    fun keepsUnknownQueryAndPort() {
        assertEquals("example.com/a?id=1&ref=b", urlKey("https://example.com/a?id=1&ref=b"))
        assertEquals("example.com:8080/a", urlKey("https://example.com:8080/a"))
    }

    @Test
    fun acceptsUrlsJavaCannotSplitIntoHost() {
        assertNotNull(urlKey("https://ja.wikipedia.org/wiki/日本語"))
        assertEquals("my_host.example.com/a", urlKey("https://my_host.example.com/a#top"))
    }

    @Test
    fun rejectsOtherSchemes() {
        assertNull(urlKey("javascript:alert(1)"))
        assertNull(urlKey("ftp://example.com/a"))
        assertNull(urlKey(""))
    }
}
