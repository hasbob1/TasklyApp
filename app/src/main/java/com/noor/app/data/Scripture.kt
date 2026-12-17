package com.noor.app.data

import org.json.JSONObject
import java.net.URLEncoder

interface QuranSource {
    suspend fun ayah(reference: String): String
    suspend fun search(keyword: String): String
}

interface HadithSource {
    suspend fun hadith(collection: String, number: Int): String
}

class AlQuranCloud(private val http: HttpClient) : QuranSource {

    override suspend fun ayah(reference: String): String {
        require(Regex("""\d{1,3}:\d{1,3}""").matches(reference.trim())) { "الصيغة المطلوبة مثل 2:255" }
        val url = "https://api.alquran.cloud/v1/ayah/${reference.trim()}/editions/quran-uthmani,ar.muyassar"
        val data = JSONObject(http.get(url)).getJSONArray("data")
        val editions = (0 until data.length()).map { data.getJSONObject(it) }
        val text = editions.first { it.getJSONObject("edition").getString("identifier") == "quran-uthmani" }
        val tafsir = editions.firstOrNull { it.getJSONObject("edition").getString("identifier") == "ar.muyassar" }
        val surah = text.getJSONObject("surah").getString("name")
        return buildString {
            append("﴿${text.getString("text")}﴾\n[$surah - آية ${text.getInt("numberInSurah")}]")
            tafsir?.let { append("\nالتفسير الميسر: ${it.getString("text")}") }
        }
    }

    override suspend fun search(keyword: String): String {
        val encoded = URLEncoder.encode(keyword.trim(), "UTF-8")
        val data = JSONObject(http.get("https://api.alquran.cloud/v1/search/$encoded/all/quran-simple")).getJSONObject("data")
        val matches = data.getJSONArray("matches")
        if (matches.length() == 0) return "لا توجد نتائج"
        return (0 until minOf(5, matches.length())).joinToString("\n") {
            val match = matches.getJSONObject(it)
            val surah = match.getJSONObject("surah")
            "${surah.getInt("number")}:${match.getInt("numberInSurah")} (${surah.getString("name")}) ${match.getString("text")}"
        }
    }
}

class FawazHadithSource(private val http: HttpClient) : HadithSource {

    private val editions = mapOf(
        "bukhari" to "ara-bukhari",
        "muslim" to "ara-muslim",
        "nawawi" to "ara-nawawi"
    )

    override suspend fun hadith(collection: String, number: Int): String {
        val edition = editions[collection.lowercase()]
            ?: throw IllegalArgumentException("المجموعات المتاحة: bukhari, muslim, nawawi")
        require(number in 1..10_000) { "رقم الحديث غير صحيح" }
        val url = "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/$edition/$number.json"
        val json = JSONObject(http.get(url))
        val item = json.optJSONArray("hadiths")?.optJSONObject(0) ?: json
        return "${item.getString("text")}\n[${collection.lowercase()} رقم $number]"
    }
}
