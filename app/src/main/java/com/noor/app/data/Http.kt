package com.noor.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

interface HttpClient {
    suspend fun get(url: String): String
    suspend fun getWithHeaders(url: String, headers: Map<String, String>): String
    suspend fun post(url: String, headers: Map<String, String>, body: String): String
}

class HttpUrlClient : HttpClient {

    override suspend fun get(url: String): String = call(url, "GET", emptyMap(), null)

    override suspend fun getWithHeaders(url: String, headers: Map<String, String>): String =
        call(url, "GET", headers, null)

    override suspend fun post(url: String, headers: Map<String, String>, body: String): String =
        call(url, "POST", headers, body)

    private suspend fun call(
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?
    ): String = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 90_000
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("HTTP $code: $text")
            text
        } finally {
            connection.disconnect()
        }
    }
}
