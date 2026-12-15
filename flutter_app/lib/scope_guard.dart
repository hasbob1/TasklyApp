class ScopeGuard {
  static const refusal =
      'أنا «نور»، مساعد إسلامي متخصص في القرآن والسنة والصلاة والأذكار والمواقف الحياتية من منظور إسلامي، '
      'ولا أستطيع المساعدة في هذا الطلب. اسألني عن آية أو حديث أو معنى ديني أو ذكر من أذكار يومك 🤲';

  static final _religious = RegExp(
      r'آية|ايه|قرآن|قران|سورة|حديث|سنة|صلاة|صلوات|أذكار|اذكار|ذكر|دعاء|إسلام|اسلام|الله|رسول|نبي|صحاب|فقه|'
      r'زكاة|صيام|رمضان|حج|عمرة|توب|استغفار|تفسير|حلال|حرام|مسلم|مسجد|وضوء|جنة|آخرة|توكل|صبر|إيمان|ايمان|تقوى|قبلة|أذان|اذان');

  static final _technical = RegExp(
      r'```|\b(python|java|javascript|kotlin|flutter|dart|html|css|sql|php|react|node|algorithm|function|compile|compiler|debug|bug|json|regex|github|code|script)\b|'
      r'كود|أكواد|اكواد|برمج|بايثون|سكربت|خوارزم',
      caseSensitive: false);

  static bool isClearlyOffTopic(String text) => _technical.hasMatch(text) && !_religious.hasMatch(text);
}
