package com.pico.cookassistant.data.remote

import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

object HttpJsonHelper {
    const val DEFAULT_DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun getText(
        url: String,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = 12_000,
        readTimeoutMs: Int = 20_000,
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", headers["User-Agent"] ?: DEFAULT_DESKTOP_UA)
            setRequestProperty("Accept", "application/json, text/plain, text/html, */*")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { readAllText(it) }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code 请求失败: ${body.take(240)}")
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    fun getBytes(
        url: String,
        headers: Map<String, String> = emptyMap(),
        maxBytes: Int = 12 * 1024 * 1024,
        connectTimeoutMs: Int = 12_000,
        readTimeoutMs: Int = 25_000,
    ): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", headers["User-Agent"] ?: DEFAULT_DESKTOP_UA)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code 下载失败")
            }
            conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        throw IllegalStateException("资源体积超过上限 ($maxBytes bytes)")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }

    fun resolveFinalUrl(url: String, maxHops: Int = 6): String {
        var current = url.trim()
        repeat(maxHops) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", DEFAULT_DESKTOP_UA)
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: return current
                    current = if (loc.startsWith("http")) {
                        loc
                    } else {
                        URL(URL(current), loc).toString()
                    }
                } else {
                    return current
                }
            } finally {
                conn.disconnect()
            }
        }
        return current
    }

    fun postJson(
        url: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 75_000,
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", headers["User-Agent"] ?: DEFAULT_DESKTOP_UA)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { readAllText(it) }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code 接口异常: ${body.take(280)}")
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Phase 3: OpenAI-compatible Server-Sent Events (SSE) streaming POST.
     * Invokes [onDataPayload] for each `data: {...}` line until `[DONE]`.
     */
    fun postSseStream(
        url: String,
        jsonBody: String,
        headers: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 90_000,
        onDataPayload: (String) -> Unit,
    ) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream, application/json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", headers["User-Agent"] ?: DEFAULT_DESKTOP_UA)
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            conn.outputStream.use { out ->
                out.write(jsonBody.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.use { readAllText(it) }.orEmpty()
                throw IllegalStateException("SSE HTTP $code 失败: ${errBody.take(260)}")
            }
            val contentType = conn.contentType.orEmpty().lowercase()
            conn.inputStream.use { input ->
                if (!contentType.contains("event-stream")) {
                    // Server ignored stream=true and returned a single JSON object
                    val full = readAllText(input)
                    if (full.isNotBlank()) onDataPayload(full)
                    return
                }
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        val trimmed = line.trim()
                        if (!trimmed.startsWith("data:")) continue
                        val payload = trimmed.removePrefix("data:").trim()
                        if (payload == "[DONE]" || payload.isEmpty()) {
                            if (payload == "[DONE]") break
                            continue
                        }
                        onDataPayload(payload)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Phase 1: Optional OpenAI Whisper compatible `/audio/transcriptions` multipart upload.
     */
    fun postMultipartAudioTranscription(
        baseUrl: String,
        apiKey: String,
        model: String,
        audioFile: File,
        language: String = "zh",
    ): String {
        val cleanBase = baseUrl.trimEnd('/')
        val endpoint = "$cleanBase/audio/transcriptions"
        val boundary = "----PicoCookBoundary${System.currentTimeMillis()}"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        return try {
            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes("\r\n")
                }
                writeField("model", model)
                writeField("language", language)
                out.writeBytes("--$boundary\r\n")
                out.writeBytes(
                    "Content-Disposition: form-data; name=\"file\"; filename=\"${audioFile.name}\"\r\n",
                )
                out.writeBytes("Content-Type: audio/wav\r\n\r\n")
                out.write(audioFile.readBytes())
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { readAllText(it) }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Whisper HTTP $code: ${body.take(200)}")
            }
            body
        } finally {
            conn.disconnect()
        }
    }

    private fun readAllText(input: InputStream): String =
        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
}
