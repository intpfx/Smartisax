package com.smartisanos.sidebar.dictionary

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.nio.file.Files
import java.security.MessageDigest

class DictionaryTransportTest {
    private fun config(contents: String = "appKey=testkey\nappSecret=testsecret\n"): DictionaryCredentials? {
        val file = File.createTempFile("dictionary-unit-", ".properties")
        return try {
            file.writeText(contents)
            DictionaryCredentials.load(file)
        } finally {
            file.delete()
        }
    }

    private class FakeConnection(private val status: Int = 200, body: String = "{}") :
        HttpURLConnection(URL("https://openapi.youdao.com/api")) {
        val sent = ByteArrayOutputStream()
        private val response = body.toByteArray(Charsets.UTF_8)
        var disconnected = false
        override fun connect() = Unit
        override fun disconnect() { disconnected = true }
        override fun usingProxy() = false
        override fun getOutputStream() = sent
        override fun getInputStream() = ByteArrayInputStream(response)
        override fun getResponseCode() = status
    }

    @Test fun missingInvalidAndUnreadableCredentialsFailClosed() {
        assertNull(DictionaryCredentials.load(File("/nonexistent/dictionary-test")))
        for (value in listOf("", "appKey=x", "appKey=x\nappSecret= ", "appKey=REPLACE_ME\nappSecret=x",
            "appKey=x\nappSecret=x\nunexpected=value", "appKey=x\nappSecret=" + "a".repeat(5000))) {
            assertNull(config(value))
        }
        var opens = 0
        assertNull(DictionaryTransport({ null }, { opens++; FakeConnection() }).request("hello"))
        assertNull(DictionaryTransport({ error("locked storage") }, { opens++; FakeConnection() }).request("hello"))
        assertEquals(0, opens)
    }

    @Test fun rejectsSymlinkCredentialFile() {
        val dir = Files.createTempDirectory("dictionary-unit-")
        val actual = dir.resolve("actual")
        val link = dir.resolve("link")
        try {
            Files.write(actual, "appKey=testkey\nappSecret=testsecret".toByteArray())
            Files.createSymbolicLink(link, actual)
            assertNull(DictionaryCredentials.load(link.toFile()))
        } finally {
            Files.deleteIfExists(link)
            Files.deleteIfExists(actual)
            Files.deleteIfExists(dir)
        }
    }

    @Test fun sendsSameV3FormForShortLongAndUnicodeQueriesWithoutNetwork() {
        for (query in listOf("hello", "abcdefghijklmnopqrstuvwxyz", "你好 & + café")) {
            val connection = FakeConnection(body = """{"errorCode":"0","translation":["你好"]}""")
            var opens = 0
            val client = DictionaryTransport({ config() }, {
                assertEquals("https://openapi.youdao.com/api", it.toString())
                opens++
                connection
            }, { 1234000L }, { "testnonce" })
            assertTrue(client.request(query)!!.contains("translation"))
            val form = connection.sent.toString("UTF-8").split("&").associate {
                val parts = it.split("=", limit = 2)
                URLDecoder.decode(parts[0], "UTF-8") to URLDecoder.decode(parts[1], "UTF-8")
            }
            val input = if (query.length <= 20) query else query.take(10) + query.length + query.takeLast(10)
            val expected = MessageDigest.getInstance("SHA-256")
                .digest(("testkey" + input + "testnonce1234testsecret").toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02X".format(it) }
            assertEquals(mapOf("from" to "auto", "to" to "auto", "signType" to "v3", "curtime" to "1234",
                "appKey" to "testkey", "q" to query, "salt" to "testnonce", "sign" to expected), form)
            assertFalse(form.containsKey("appSecret"))
            assertFalse(connection.instanceFollowRedirects)
            assertEquals("POST", connection.requestMethod)
            assertEquals(6000, connection.connectTimeout)
            assertEquals(6000, connection.readTimeout)
            assertTrue(connection.disconnected)
            assertEquals(1, opens)
        }
    }

    @Test fun redirectsErrorsAndOversizedResponsesAreRejected() {
        for (status in listOf(301, 302, 307, 308, 401, 429, 500)) {
            val connection = FakeConnection(status)
            assertNull(DictionaryTransport({ config() }, { connection }).request("hello"))
            assertFalse(connection.instanceFollowRedirects)
            assertTrue(connection.disconnected)
        }
        val connection = FakeConnection(body = "x".repeat(1_048_577))
        assertNull(DictionaryTransport({ config() }, { connection }).request("hello"))
        assertTrue(connection.disconnected)
    }

    @Test fun removalTakesEffectOnNextLookup() {
        var current = config()
        var opens = 0
        val client = DictionaryTransport({ current }, { opens++; FakeConnection() })
        assertEquals("{}", client.request("hello"))
        current = null
        assertNull(client.request("hello"))
        assertEquals(1, opens)
    }

    @Test fun blankInputDoesNotOpenConnectionOrExposeSecretInToString() {
        val credentials = config()!!
        assertFalse(credentials.toString().contains("testsecret"))
        assertNull(DictionaryTransport({ credentials }, { error("must not open") }).request("  "))
    }
}
