package com.example.data.api

import android.graphics.Bitmap
import android.util.Base64
import com.example.BuildConfig
import com.example.data.model.EventCategory
import com.example.data.model.EventEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** A scan failure whose message is safe to show to the user. */
class ScanException(message: String) : Exception(message)

object ClaudeParserService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private const val MODEL = "claude-haiku-5-5"
    private const val API_URL = "https://api.anthropic.com/v1/messages"
    private const val API_VERSION = "2026-10-21"
    private const val MAX_TOKENS = 16000

    suspend fun parseSyllabusText(textInput: String): List<ParsedEventCandidate> = withContext(Dispatchers.IO) {
        val prompt = """
Extract all events, classes, deadlines, exams, work shifts, extracurriculars, study sessions, social events and holidays from the course outline, syllabus or schedule below.

${extractionRules()}

<document>
$textInput
</document>
        """.trim()

        executeClaudeRequest(JSONArray().put(textBlock(prompt)))
    }

    suspend fun parseScheduleImage(bitmap: Bitmap): List<ParsedEventCandidate> = withContext(Dispatchers.IO) {
        val prompt = """
This image shows a school calendar, class timetable, syllabus or academic schedule. Extract all visible classes, deadlines, exams, work shifts, activities, study sessions, social events and holidays.

${extractionRules()}
        """.trim()

        val imageBlock = JSONObject()
            .put("type", "image")
            .put(
                "source", JSONObject()
                    .put("type", "base64")
                    .put("media_type", "image/jpeg")
                    .put("data", bitmap.toBase64())
            )

        executeClaudeRequest(JSONArray().put(imageBlock).put(textBlock(prompt)))
    }

    private fun extractionRules(): String {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return """
Rules:
- Today is $today. If a date has no year, use the year that best fits the semester described.
- dateStr is YYYY-MM-DD. startTime and endTime are HH:mm in 24-hour time.
- Only include events that appear in the source. Use an empty string for unknown text fields.
- If there are no events, return an empty events list.
        """.trim()
    }

    private fun textBlock(text: String): JSONObject =
        JSONObject().put("type", "text").put("text", text)

    /** JSON schema that Claude's reply must follow. */
    private fun eventsSchema(): JSONObject {
        fun string() = JSONObject().put("type", "string")
        fun oneOf(values: List<String>) = string().put("enum", JSONArray(values))

        val fields = linkedMapOf(
            "title" to string(),
            "courseCode" to string(),
            "category" to oneOf(EventCategory.values().map { it.name }),
            "location" to string(),
            "dateStr" to string(),
            "startTime" to string(),
            "endTime" to string(),
            "notes" to string(),
            "priority" to oneOf(listOf("HIGH", "MEDIUM", "LOW"))
        )
        val properties = JSONObject()
        fields.forEach { (name, schema) -> properties.put(name, schema) }

        val event = JSONObject()
            .put("type", "object")
            .put("properties", properties)
            .put("required", JSONArray(fields.keys.toList()))
            .put("additionalProperties", false)

        return JSONObject()
            .put("type", "object")
            .put(
                "properties",
                JSONObject().put("events", JSONObject().put("type", "array").put("items", event))
            )
            .put("required", JSONArray(listOf("events")))
            .put("additionalProperties", false)
    }

    internal fun buildPayload(content: JSONArray): JSONObject = JSONObject()
        .put("model", MODEL)
        .put("max_tokens", MAX_TOKENS)
        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
        .put(
            "output_config",
            JSONObject().put(
                "format",
                JSONObject().put("type", "json_schema").put("schema", eventsSchema())
            )
        )

    private fun executeClaudeRequest(content: JSONArray): List<ParsedEventCandidate> {
        val apiKey = BuildConfig.ANTHROPIC_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_ANTHROPIC_API_KEY") {
            throw ScanException("No Claude API key is set. Add ANTHROPIC_API_KEY to the .env file and rebuild the app.")
        }

        val request = Request.Builder()
            .url(API_URL)
            .header("x-api-key", apiKey)
            .header("anthropic-version", API_VERSION)
            .post(buildPayload(content).toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) throw ScanException(describeHttpError(response.code, body))
                return parseResponse(body)
            }
        } catch (e: IOException) {
            throw ScanException("Could not reach Claude. Check your internet connection and try again.")
        }
    }

    internal fun describeHttpError(code: Int, body: String): String = when (code) {
        401, 403 -> "Claude rejected the API key. Check ANTHROPIC_API_KEY."
        429 -> "Too many requests. Wait a moment and try again."
        in 500..599 -> "Claude is temporarily unavailable. Try again shortly."
        else -> {
            val detail = try {
                JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
            } catch (_: Exception) {
                ""
            }
            detail.ifBlank { "Claude returned an error (HTTP $code)." }
        }
    }

    internal fun parseResponse(body: String): List<ParsedEventCandidate> {
        try {
            val root = JSONObject(body)
            when (root.optString("stop_reason")) {
                "end_turn" -> Unit
                "max_tokens" -> throw ScanException("This document has too many events for one scan. Try a smaller section.")
                "refusal" -> throw ScanException("Claude could not process this document.")
                else -> throw ScanException("Claude did not return a complete schedule. Try again.")
            }

            // The reply can contain other block types, such as thinking, so only read text.
            val blocks = root.getJSONArray("content")
            val json = buildString {
                for (i in 0 until blocks.length()) {
                    val block = blocks.getJSONObject(i)
                    if (block.optString("type") == "text") append(block.optString("text"))
                }
            }
            return parseEvents(JSONObject(json).getJSONArray("events"))
        } catch (e: JSONException) {
            throw ScanException("Claude returned a reply the app could not read. Try again.")
        }
    }

    private fun parseEvents(eventsArray: JSONArray): List<ParsedEventCandidate> {
        val list = mutableListOf<ParsedEventCandidate>()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val defaultCal = Calendar.getInstance()

        for (i in 0 until eventsArray.length()) {
            val item = eventsArray.getJSONObject(i)
            val title = item.optString("title", "Untitled Event")
            val courseCode = item.optString("courseCode", "")
            val categoryStr = item.optString("category", "CLASS")
            val location = item.optString("location", "Campus")
            val dateStr = item.optString("dateStr", "")
            val startTime = item.optString("startTime", "09:00")
            val endTime = item.optString("endTime", "10:00")
            val notes = item.optString("notes", "")
            val priority = item.optString("priority", "MEDIUM")

            var millis = defaultCal.timeInMillis
            if (dateStr.isNotBlank()) {
                try {
                    val parsedDate = sdf.parse(dateStr)
                    if (parsedDate != null) {
                        millis = parsedDate.time
                    }
                } catch (_: Exception) {}
            }

            val category = try {
                EventCategory.valueOf(categoryStr.uppercase())
            } catch (_: Exception) {
                EventCategory.CLASS
            }

            list.add(
                ParsedEventCandidate(
                    title = title,
                    courseCode = courseCode,
                    category = category,
                    location = location,
                    dateMillis = millis,
                    dateStr = dateStr,
                    startTime = startTime,
                    endTime = endTime,
                    notes = notes,
                    priority = priority
                )
            )
        }
        return list
    }

    private fun Bitmap.toBase64(): String {
        val outputStream = ByteArrayOutputStream()
        // Compress image to reasonable size for the Claude API
        val maxDim = 1024
        var width = this.width
        var height = this.height
        if (width > maxDim || height > maxDim) {
            val ratio = width.toFloat() / height.toFloat()
            if (width > height) {
                width = maxDim
                height = (maxDim / ratio).toInt()
            } else {
                height = maxDim
                width = (maxDim * ratio).toInt()
            }
        }
        val scaled = Bitmap.createScaledBitmap(this, width, height, true)
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }
}

data class ParsedEventCandidate(
    val title: String,
    val courseCode: String,
    val category: EventCategory,
    val location: String,
    val dateMillis: Long,
    val dateStr: String,
    val startTime: String,
    val endTime: String,
    val notes: String,
    val priority: String,
    var isSelected: Boolean = true
) {
    fun toEntity(): EventEntity {
        return EventEntity(
            title = title,
            courseCode = courseCode,
            category = category,
            location = location,
            dateMillis = dateMillis,
            startTime = startTime,
            endTime = endTime,
            notes = notes,
            priority = priority,
            isCompleted = false
        )
    }
}
