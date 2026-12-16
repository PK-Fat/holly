package org.stypox.dicio.skills.todoist

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Minimal Todoist API client. Only Quick Add for now: Todoist parses dates,
 * "#project", "@label" and "p1" out of the text by itself.
 */
object TodoistApi {
    private const val QUICK_ADD_URL = "https://api.todoist.com/api/v1/tasks/quick"

    /** What came back from Todoist: the HTTP status code and the response body. */
    data class Response(val code: Int, val body: String)

    @Throws(IOException::class)
    fun quickAdd(token: String, text: String): Response {
        val connection = URL(QUICK_ADD_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")

            val payload = JSONObject().put("text", text).toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            // on errors the body is in errorStream, which may be null
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return Response(code, body)
        } finally {
            connection.disconnect()
        }
    }
}
