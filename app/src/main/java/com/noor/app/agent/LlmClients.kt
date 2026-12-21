package com.noor.app.agent

import com.noor.app.data.HttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class GeminiClient(
    private val http: HttpClient,
    private val apiKey: String = GEMINI_API_KEY
) : LlmClient {

    var lastModel = ""
        private set

    override suspend fun complete(system: String, messages: List<JSONObject>, tools: JSONArray): JSONObject {
        val key = apiKey.trim()
        check(key.isNotEmpty() && !key.startsWith("PASTE_")) { "مفتاح Gemini غير مضاف في ملف GeminiKey.kt" }
        val headers = mapOf("x-goog-api-key" to key, "content-type" to "application/json")
        val body = GeminiProtocol.request(system, messages, tools).toString()

        var failure: IOException? = null
        val cached = listOfNotNull(lastModel.ifEmpty { null })
        val candidates = cached.ifEmpty { discover(headers) }
        for (model in candidates) {
            try {
                val reply = GeminiProtocol.parse(JSONObject(http.post("$BASE/models/$model:generateContent", headers, body)))
                lastModel = model
                return reply
            } catch (error: IOException) {
                failure = error
                lastModel = ""
                if (!RETRY.containsMatchIn(error.message.orEmpty())) throw error
            }
        }
        if (cached.isNotEmpty()) return complete(system, messages, tools)
        throw failure ?: IllegalStateException("لا يوجد نموذج Gemini متاح لهذا المفتاح")
    }

    private suspend fun discover(headers: Map<String, String>): List<String> {
        val response = JSONObject(
            http.getWithHeaders("$BASE/models?pageSize=1000", headers)
        )

        val modelArray = response.getJSONArray("models")

        val names = (0 until modelArray.length())
            .map { modelArray.getJSONObject(it) }
            .filter {
                it.optJSONArray("supportedGenerationMethods")
                    ?.toString()
                    .orEmpty()
                    .contains("generateContent")
            }
            .map {
                it.getString("name").removePrefix("models/")
            }

        return GeminiProtocol.rank(names)
    }

    private companion object {
        const val BASE = "https://generativelanguage.googleapis.com/v1beta"
        val RETRY = Regex("^HTTP (400|403|404|429|5\\d\\d)")
    }
}

object GeminiProtocol {

    fun rank(names: List<String>): List<String> {
        val flash = names.filter { it.startsWith("gemini") && "flash" in it && !Regex("image|tts|audio|live").containsMatchIn(it) }
        val preferred = listOf("^gemini-flash-latest$", "^gemini-[\\d.]+-flash$", "^gemini-[\\d.]+-flash-lite$")
            .flatMap { pattern -> flash.filter { Regex(pattern).containsMatchIn(it) }.sortedDescending().take(2) }
        return (preferred + flash).distinct().take(6)
    }

    fun request(system: String, messages: List<JSONObject>, tools: JSONArray): JSONObject {
        val toolNames = mutableMapOf<String, String>()
        val contents = JSONArray()
        messages.forEach { message ->
            val role = if (message.getString("role") == "assistant") "model" else "user"
            val content = message.get("content")
            val parts = JSONArray()
            if (content is JSONArray) {
                for (index in 0 until content.length()) {
                    val block = content.getJSONObject(index)
                    if (block.getString("type") == "tool_result") {
                        val id = block.getString("tool_use_id")
                        val response = JSONObject().put("name", toolNames[id].orEmpty())
                            .put("response", JSONObject().put("result", block.get("content")))
                        if (!id.startsWith(LOCAL_ID)) response.put("id", id)
                        parts.put(JSONObject().put("functionResponse", response))
                    } else {
                        if (block.getString("type") == "tool_use") toolNames[block.getString("id")] = block.getString("name")
                        parts.put(block.opt("part") ?: JSONObject().put("text", block.optString("text")))
                    }
                }
            } else {
                parts.put(JSONObject().put("text", content.toString()))
            }
            if (parts.length() > 0) contents.put(JSONObject().put("role", role).put("parts", parts))
        }
        val body = JSONObject().put("contents", contents)
        if (system.isNotBlank()) {
            body.put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
        }
        if (tools.length() > 0) {
            val declarations = JSONArray()
            for (index in 0 until tools.length()) {
                val tool = tools.getJSONObject(index)
                declarations.put(
                    JSONObject().put("name", tool.getString("name"))
                        .put("description", tool.getString("description"))
                        .put("parametersJsonSchema", tool.getJSONObject("input_schema"))
                )
            }
            body.put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
        }
        return body
    }

    fun parse(response: JSONObject): JSONObject {
        val parts = response.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        val blocks = JSONArray()
        for (index in 0 until parts.length()) {
            val part = parts.getJSONObject(index)
            val call = part.optJSONObject("functionCall")
            if (call != null) {
                blocks.put(
                    JSONObject().put("type", "tool_use")
                        .put("id", call.optString("id").ifEmpty { "$LOCAL_ID${index}_${System.nanoTime()}" })
                        .put("name", call.getString("name"))
                        .put("input", call.optJSONObject("args") ?: JSONObject())
                        .put("part", part)
                )
            } else if (part.has("text") && !part.optBoolean("thought")) {
                blocks.put(JSONObject().put("type", "text").put("text", part.getString("text")).put("part", part))
            }
        }
        return JSONObject().put("content", blocks)
    }

    private const val LOCAL_ID = "local_"
}
