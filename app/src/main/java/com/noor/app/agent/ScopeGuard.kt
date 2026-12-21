package com.noor.app.agent

object ScopeGuard {
    const val REFUSAL =
        "أنا \"نور\"، مساعد إسلامي متخصص في القرآن والسنة والصلاة والأذكار والمواقف الحياتية من منظور إسلامي، " +
            "ولا أستطيع المساعدة في هذا الطلب. اسألني عن آية أو حديث أو معنى ديني أو ذكر من أذكار يومك 🤲"

    private val religious = Regex(
        "آية|ايه|قرآن|قران|سورة|حديث|سنة|صلاة|صلوات|أذكار|اذكار|ذكر|دعاء|إسلام|اسلام|الله|رسول|نبي|صحاب|فقه|" +
            "زكاة|صيام|رمضان|حج|عمرة|توب|استغفار|تفسير|حلال|حرام|مسلم|مسجد|وضوء|جنة|آخرة|توكل|صبر|إيمان|ايمان|تقوى|قبلة|أذان|اذان"
    )

    private val technical = Regex(
        "```|\\b(python|java|javascript|kotlin|flutter|dart|html|css|sql|php|react|node|algorithm|function|compile|compiler|debug|bug|json|regex|github|code|script)\\b|" +
            "كود|أكواد|اكواد|برمج|بايثون|سكربت|خوارزم",
        RegexOption.IGNORE_CASE
    )

    fun isClearlyOffTopic(text: String): Boolean = technical.containsMatchIn(text) && !religious.containsMatchIn(text)
}
