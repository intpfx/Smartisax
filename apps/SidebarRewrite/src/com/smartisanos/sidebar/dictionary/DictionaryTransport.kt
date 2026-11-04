package com.smartisanos.sidebar.dictionary

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Properties
import java.util.UUID

/** Runtime-only credentials. Deliberately not a data class: never render secrets in toString. */
internal class DictionaryCredentials private constructor(val appKey: String, val appSecret: String) {
    companion object {
        const val FILE_NAME = "dictionary-youdao.properties"

        fun load(file: File): DictionaryCredentials? = runCatching {
            // Android may alias an ancestor (for example /data/user/0); reject only
            // a redirected final file, not a legitimate canonical app directory.
            val parent = file.absoluteFile.parentFile ?: return null
            val expected = File(parent.canonicalFile, file.name)
            if (!file.isFile || file.canonicalFile != expected || file.length() > 4096) {
                return null
            }
            val properties = Properties()
            file.inputStream().use { input ->
                val bytes = input.readBytesBounded(4096) ?: return null
                bytes.inputStream().use(properties::load)
            }
            if (properties.stringPropertyNames() != setOf("appKey", "appSecret")) return null
            val key = properties.getProperty("appKey")
            val secret = properties.getProperty("appSecret")
            if (!valid(key) || !valid(secret)) return null
            DictionaryCredentials(key, secret)
        }.getOrNull()

        private fun valid(value: String?): Boolean =
            value != null && value.length in 1..256 &&
                value.all { it.isLetterOrDigit() && it.code < 128 } &&
                !value.contains("REPLACE", ignoreCase = true) &&
                !value.contains("REDACTED", ignoreCase = true) &&
                !value.contains("EXAMPLE", ignoreCase = true)
    }
}

/** Same v3 API, with credentials supplied at runtime and no credential-bearing redirects. */
internal class DictionaryTransport(
    private val credentials: () -> DictionaryCredentials?,
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
    private val now: () -> Long = System::currentTimeMillis,
    private val salt: () -> String = { UUID.randomUUID().toString() },
) {
    fun request(text: String): String? {
        // Load every time so removal/rotation takes effect without restarting the process.
        val config = runCatching { credentials() }.getOrNull() ?: return null
        if (text.isBlank()) return null
        val nonce = salt()
        val time = (now() / 1000L).toString()
        val input = if (text.length <= 20) text else text.take(10) + text.length + text.takeLast(10)
        val signature = MessageDigest.getInstance("SHA-256")
            .digest((config.appKey + input + nonce + time + config.appSecret).toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { byte -> "%02X".format(byte) }
        val form = linkedMapOf(
            "from" to "auto", "to" to "auto", "signType" to "v3", "curtime" to time,
            "appKey" to config.appKey, "q" to text, "salt" to nonce, "sign" to signature,
        ).entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }
        val connection = open(URL("https://openapi.youdao.com/api"))
        return try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = "POST"
            connection.connectTimeout = 6_000
            connection.readTimeout = 6_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            connection.outputStream.use { it.write(form.toByteArray(StandardCharsets.UTF_8)) }
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { inputStream ->
                inputStream.readBytesBounded(1_048_576)?.toString(StandardCharsets.UTF_8)
            }
        } finally {
            connection.disconnect()
        }
    }
}

private fun java.io.InputStream.readBytesBounded(limit: Int): ByteArray? {
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(4096)
    while (true) {
        val count = read(buffer)
        if (count < 0) return output.toByteArray()
        if (count > limit - output.size()) return null
        output.write(buffer, 0, count)
    }
}
