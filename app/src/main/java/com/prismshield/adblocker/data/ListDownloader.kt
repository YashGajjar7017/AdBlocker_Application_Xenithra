package com.prismshield.adblocker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

object ListDownloader {

    data class DownloadResult(
        val success: Boolean,
        val rawText: String = "",
        val errorMessage: String = ""
    )

    suspend fun fetchFilterList(urlString: String, maxLines: Int = 25_000): DownloadResult =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(urlString.trim())
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "PrismShield/1.0")
                }
                val code = connection.responseCode
                if (code !in 200..299) {
                    return@withContext DownloadResult(
                        success = false,
                        errorMessage = "HTTP $code from server"
                    )
                }

                val builder = StringBuilder()
                var count = 0
                BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                    var line = reader.readLine()
                    while (line != null && count < maxLines) {
                        val trimmed = line.trim()
                        if (trimmed.isNotEmpty() && !trimmed.startsWith("#") && !trimmed.startsWith("!")) {
                            builder.append(trimmed).append('\n')
                            count++
                        }
                        line = reader.readLine()
                    }
                }
                DownloadResult(success = true, rawText = builder.toString())
            } catch (e: Exception) {
                DownloadResult(
                    success = false,
                    errorMessage = e.localizedMessage ?: "Download failed"
                )
            } finally {
                connection?.disconnect()
            }
        }
}
