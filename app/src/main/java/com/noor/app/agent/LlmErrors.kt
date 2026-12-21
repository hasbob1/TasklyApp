package com.noor.app.agent

import org.json.JSONArray
import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object LlmErrors {

    fun friendly(error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            error is UnknownHostException || error is ConnectException || error is SocketTimeoutException ->
                "تعذر الاتصال بالخادم، تأكد من الإنترنت"
            message.startsWith("HTTP 401") -> "رفض المزود المفتاح (401). ${detail(message)}"
            message.startsWith("HTTP 403") -> "رفض المزود الطلب (403): صلاحية المفتاح أو المنطقة أو النموذج. ${detail(message)}"
            message.startsWith("HTTP 404") -> "لم يتم العثور على نموذج صالح. ${detail(message)}"
            message.startsWith("HTTP 429") -> "تجاوزت حد الاستخدام أو الرصيد منتهٍ. ${detail(message)}"
            message.startsWith("HTTP") -> "رفض الخادم الطلب. ${detail(message)}"
            message.isBlank() -> "حدث خطأ غير متوقع"
            else -> message
        }.trim()
    }

    fun detail(message: String): String {
        val body = message.substringAfter(": ", "").trim()
        if (body.isEmpty()) return ""
        val parsed = runCatching {
            val root = if (body.startsWith("[")) JSONArray(body).getJSONObject(0) else JSONObject(body)
            root.optJSONObject("error")?.optString("message")
        }.getOrNull()
        return (parsed?.takeIf { it.isNotBlank() } ?: body).take(220)
    }
}
