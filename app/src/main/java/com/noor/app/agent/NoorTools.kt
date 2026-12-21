package com.noor.app.agent

import com.noor.app.data.AdhkarCategory
import com.noor.app.data.AdhkarData
import com.noor.app.data.AdhkarRepository
import com.noor.app.data.HadithSource
import com.noor.app.data.PrayerProvider
import com.noor.app.data.QuranSource
import com.noor.app.data.next
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

interface Reminders {
    suspend fun setEnabled(enabled: Boolean)
}

class NoorTools(
    private val prayers: PrayerProvider,
    private val adhkar: AdhkarRepository,
    private val quran: QuranSource,
    private val hadith: HadithSource,
    private val reminders: Reminders,
    private val navigate: (String) -> Unit,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val now: () -> LocalTime = { LocalTime.now() }
) : ToolExecutor {

    private val screens = setOf("home", "adhkar", "assistant", "settings")
    private val categoryNote = "morning أو evening أو sleep"

    override fun specs(): JSONArray = JSONArray(
        listOf(
            spec("get_prayer_times", "مواقيت صلاة اليوم حسب موقع المستخدم"),
            spec("get_next_prayer", "الصلاة القادمة والوقت المتبقي"),
            spec(
                "get_adhkar_progress", "تقدم المستخدم اليوم في مجموعة أذكار",
                mapOf("category" to ("string" to categoryNote))
            ),
            spec(
                "increment_dhikr", "زيادة عداد ذكر معين. رقم الذكر يبدأ من 1 كما في get_adhkar_progress",
                mapOf(
                    "category" to ("string" to categoryNote),
                    "dhikr_number" to ("integer" to "رقم الذكر"),
                    "times" to ("integer" to "عدد المرات")
                )
            ),
            spec("search_quran", "بحث في نص القرآن بكلمة عربية", mapOf("keyword" to ("string" to "كلمة البحث بالعربية"))),
            spec(
                "get_ayah", "نص آية مع التفسير الميسر",
                mapOf("reference" to ("string" to "رقم السورة:رقم الآية مثل 2:255"))
            ),
            spec(
                "get_hadith", "نص حديث من مجموعة معتمدة",
                mapOf(
                    "collection" to ("string" to "bukhari أو muslim أو nawawi"),
                    "number" to ("integer" to "رقم الحديث")
                )
            ),
            spec(
                "set_prayer_reminders", "تفعيل أو إيقاف تنبيهات الصلاة",
                mapOf("enabled" to ("boolean" to "true للتفعيل"))
            ),
            spec("open_screen", "فتح شاشة في التطبيق", mapOf("screen" to ("string" to "home أو adhkar أو assistant أو settings")))
        )
    )

    override suspend fun execute(name: String, input: JSONObject): String = when (name) {
        "get_prayer_times" -> prayers.today().times.entries.joinToString("\n") { "${it.key.arabic}: ${it.value}" }
        "get_next_prayer" -> prayers.today().next(now()).let {
            "${it.prayer.arabic} الساعة ${it.time} (باقي ${it.minutesLeft} دقيقة)"
        }
        "get_adhkar_progress" -> adhkarProgress(input.getString("category"))
        "increment_dhikr" -> incrementDhikr(input)
        "search_quran" -> quran.search(input.getString("keyword"))
        "get_ayah" -> quran.ayah(input.getString("reference"))
        "get_hadith" -> hadith.hadith(input.getString("collection"), input.getInt("number"))
        "set_prayer_reminders" -> {
            val enabled = input.getBoolean("enabled")
            reminders.setEnabled(enabled)
            if (enabled) "تم تفعيل التنبيهات" else "تم إيقاف التنبيهات"
        }
        "open_screen" -> openScreen(input.getString("screen"))
        else -> "أداة غير معروفة: $name"
    }

    private suspend fun adhkarProgress(key: String): String {
        val category = AdhkarCategory.fromKey(key) ?: return "تصنيف غير معروف"
        val done = adhkar.snapshot(today())
        return AdhkarData.byCategory.getValue(category).withIndex().joinToString("\n") { (index, dhikr) ->
            "${index + 1}. ${dhikr.text.take(40)}… ${done[dhikr.id] ?: 0}/${dhikr.target}"
        }
    }

    private suspend fun incrementDhikr(input: JSONObject): String {
        val category = AdhkarCategory.fromKey(input.getString("category")) ?: return "تصنيف غير معروف"
        val list = AdhkarData.byCategory.getValue(category)
        val dhikr = list.getOrNull(input.getInt("dhikr_number") - 1) ?: return "رقم الذكر غير موجود"
        val count = adhkar.increment(today(), dhikr, input.optInt("times", 1))
        return "العداد الآن $count/${dhikr.target}"
    }

    private fun openScreen(screen: String): String {
        if (screen !in screens) return "شاشة غير معروفة"
        navigate(screen)
        return "تم فتح الشاشة"
    }

    private fun spec(
        name: String,
        description: String,
        props: Map<String, Pair<String, String>> = emptyMap()
    ): JSONObject {
        val properties = JSONObject()
        props.forEach { (key, value) ->
            properties.put(key, JSONObject().put("type", value.first).put("description", value.second))
        }
        val schema = JSONObject().put("type", "object").put("properties", properties)
        if (props.isNotEmpty()) schema.put("required", JSONArray(props.keys.toList()))
        return JSONObject().put("name", name).put("description", description).put("input_schema", schema)
    }
}
