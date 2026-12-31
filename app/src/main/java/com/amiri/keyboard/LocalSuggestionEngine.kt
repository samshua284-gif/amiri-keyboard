package com.amiri.keyboard

/**
 * Offline-first bilingual suggestions.
 * Matching and ranking happen on-device; entered text is never transmitted.
 */
object LocalSuggestionEngine {
    private val englishWords = """
        about above after again against all almost along already also always am an and any are around
        as ask at away back be because become been before being below between big both but by call
        came can cannot case change child city come company could day did different do does doing
        down each early end even every example eye face fact family far feel few find first for
        form from get give go good great group had has have he head help her here high him his
        home house how however I if important in into is it its just keep kind know large last
        later learn leave left life like line little long look love made make man many may me
        mean might more most move much must my name near need never new next no not now number
        of off often old on once one only open or other our out over own part people place point
        right said same say school see seem she should show small so some something state still
        such take tell than that the their them then there these they thing think this those
        through time to too try two under up us use very want was way we well went were what
        when where which while who why will with without word work world would write year you
        your hello morning evening thank thanks today tomorrow yesterday keyboard beautiful
        please sorry welcome friend family computer phone application settings language Arabic
        English typing smart suggestion correction common language text message messages writing writer reading reader
        keyboard mobile device screen touch typing type word words sentence sentences paragraph letter letters
        number numbers date time hour minute second afternoon tonight weekend weekday month months week weeks
        people person woman women men child children family friends colleague customer user users house room
        kitchen office job student teacher class book paper table chair door window water food coffee tea breakfast
        lunch dinner happy happiness sad angry excited tired busy ready available possible impossible important
        beautiful better best worse worst easy easier difficult simple complex clear correct spelling grammar
        punctuation computer laptop tablet android internet website browser email account password security privacy
        settings option options feature features update download install application software system service support
        question answer problem solution idea project plan task start finish complete continue change improve create
        design developer development test result success failure error warning information example explanation
        understand remember search find choose select open close save delete remove share send receive buy sell pay
        price money order delivery address location country city street road map travel trip journey visit arrive
        return drive car bus train flight airport hotel restaurant shop store market health exercise sport music
        movie game photo picture video image file folder document backup restore sync offline online connection
        network signal battery charging power light dark color favorite greeting welcome goodbye congratulations
        because although while however therefore maybe really quite very always usually sometimes never often
        already again together another different same several enough little few first third next previous current
        latest young early late soon later everywhere somewhere anywhere inside outside above below between around
    """.trimIndent().split(Regex("\\s+")).map { it.lowercase() }.distinct()

    private val arabicWords = listOf(
        "أنا","أنت","أنتِ","هو","هي","نحن","هذا","هذه","ذلك","التي","الذي","من","في","على",
        "إلى","عن","مع","كل","كان","كانت","يكون","يمكن","لا","نعم","مرحبا","مرحباً","السلام",
        "عليكم","السلام عليكم","شكرا","شكراً","كيف","حالك","الحمد","لله","صباح","الخير","مساء",
        "اليوم","غدا","غداً","جميل","جدا","جداً","أريد","أحتاج","ممتاز","جيد","عمل","وقت",
        "اللغة","العربية","الإنجليزية","لوحة","مفاتيح","كتابة","ذكي","ذكية","تطبيق","هاتف",
        "شكراً لك","من فضلك","إن شاء الله","ما شاء الله","بالتوفيق","مرحبا بك","أهلا","أهلاً",
        "كيف حالك","أنا بخير","الحمد لله","كتاب","مدرسة","بيت","سيارة","طريق","ماء","طعام",
        "جميلة","كبير","صغير","جديد","قديم","سريع","بطيء","الآن","بعد","قبل","غدا","أمس",
        "الذي","التي","الذين","اللذين","هناك","هنا","لأن","لكن","لذلك","أيضا","أيضاً","ربما",
        "ممكن","بالطبع","بالتأكيد","أبدا","أبداً","دائما","دائماً","عادة","عادةً","أفضل","أكثر",
        "أقل","أكبر","أصغر","سهل","صعب","مفيد","مهم","مشكلة","حل","فكرة","مشروع","برنامج",
        "معلومات","رسالة","صورة","ملف","رابط","إنترنت","اتصال","إعدادات","خصوصية","حفظ","تحديث",
        "تحميل","تنزيل","بحث","اختيار","استخدام","تجربة","مساعدة","ملاحظة","ممتازة","رائع",
        "السلام عليكم ورحمة الله","وعليكم السلام","صباح الخير","مساء الخير","كيف يمكنني","هل يمكنك",
        "من فضلك","شكرا جزيلا","شكراً جزيلاً","أنا أريد","أريد أن","أحتاج إلى","لا مشكلة",
        "لغة","لغات","مستخدم","مستخدمون","مستخدمين","مطور","مطورون","معلوماتك","بيانات","بياناتك",
        "أمان","آمن","آمنة","حماية","كلمة","كلمات","جملة","جمل","فقرة","حروف","أرقام","تاريخ",
        "ساعة","دقيقة","ثانية","أسبوع","شهر","سنة","سنوات","عائلة","صديق","أصدقاء","زميل","زملاء",
        "عميل","عملاء","طالب","طلاب","معلم","معلمون","مدير","موظف","شركة","شركات","مدينة","قرية",
        "دولة","بلد","شارع","منزل","غرفة","مكتب","مطبخ","باب","نافذة","طاولة","كرسي","جامعة",
        "مستشفى","مطار","محطة","سيارات","حافلة","قطار","طائرة","فندق","مطعم","متجر","سوق","خريطة",
        "سفر","رحلة","زيارة","وصول","عودة","قهوة","شاي","فطور","غداء","عشاء","صحة","رياضة","تمرين",
        "موسيقى","فيلم","لعبة","ألعاب","فيديو","صور","ملفات","مجلد","مستند","مستندات","نسخة","نسخ",
        "لصق","حذف","إرسال","استقبال","مشاركة","رفع","تثبيت","اتصال","شبكة","موقع","متصفح","حساب",
        "بطارية","شحن","طاقة","إضاءة","ألوان","خيار","خيارات","ميزة","ميزات","دعم","سؤال","أسئلة",
        "إجابة","إجابات","مشاكل","حلول","أفكار","خطة","خطط","مهام","بداية","نهاية","اكتمال","استمرار",
        "تغيير","تحسين","إنشاء","تصميم","تطوير","اختبار","نتيجة","نتائج","نجاح","فشل","خطأ","أخطاء",
        "تحذير","شرح","فهم","تذكر","نسيان","فتح","إغلاق","إزالة","شراء","بيع","سعر","مال","تكلفة",
        "طلب","توصيل","عنوان","قريب","بعيد","أسهل","بسيط","واضح","ضروري","متاح","سعيد","حزين","غاضب",
        "متحمس","متعب","مشغول","جاهز","أفضل","أسوأ","مختلف","متشابه","كافي","قليل","جميع","معاً"
    ).distinct()

    private val englishCorrections = mapOf(
        "teh" to "the", "thier" to "their", "recieve" to "receive",
        "adn" to "and", "taht" to "that", "dont" to "don't",
        "doesnt" to "doesn't", "im" to "I'm", "i" to "I",
        "wierd" to "weird", "becuase" to "because", "freind" to "friend",
        "seperate" to "separate", "definately" to "definitely",
        "becouse" to "because", "untill" to "until", "occured" to "occurred",
        "goverment" to "government", "wich" to "which", "thats" to "that's",
        "becaus" to "because", "throught" to "through", "begining" to "beginning",
        "knowlege" to "knowledge", "enviroment" to "environment",
        "adress" to "address", "mesage" to "message", "reccomend" to "recommend",
        "accomodation" to "accommodation", "acheivment" to "achievement",
        "beleive" to "believe", "caluclate" to "calculate", "definate" to "definite",
        "experiance" to "experience", "governer" to "governor", "harrass" to "harass",
        "maintainance" to "maintenance", "neccessary" to "necessary",
        "occurrance" to "occurrence", "persistant" to "persistent",
        "relevent" to "relevant", "succesful" to "successful", "tommorow" to "tomorrow",
        "truely" to "truly", "usefull" to "useful",
        "accomodate" to "accommodate", "acheive" to "achieve", "arguement" to "argument",
        "calender" to "calendar", "comming" to "coming", "concious" to "conscious",
        "embarass" to "embarrass", "existance" to "existence", "happend" to "happened",
        "independant" to "independent", "occassion" to "occasion", "privelege" to "privilege",
        "publically" to "publicly",
        "youre" to "you're", "couldnt" to "couldn't", "wont" to "won't",
        "cant" to "can't", "doesnt" to "doesn't", "shouldnt" to "shouldn't",
        "didnt" to "didn't", "isnt" to "isn't", "wasnt" to "wasn't",
        "werent" to "weren't", "wouldnt" to "wouldn't", "mustnt" to "mustn't",
        "youve" to "you've", "theyre" to "they're", "weve" to "we've",
        "youll" to "you'll", "theyll" to "they'll", "weve" to "we've",
        "couldve" to "could've", "wouldve" to "would've", "shouldve" to "should've"
    )

    private val arabicCorrections = mapOf(
        "انشاءالله" to "إن شاء الله", "انشالله" to "إن شاء الله",
        "شكراا" to "شكراً", "مرحباا" to "مرحباً",
        "هاذا" to "هذا", "هاذه" to "هذه", "لاكن" to "لكن",
        "اللذي" to "الذي", "اللتي" to "التي", "هاؤلاء" to "هؤلاء",
        "اولائك" to "أولئك", "زالك" to "ذلك", "مسؤل" to "مسؤول",
        "مسؤلية" to "مسؤولية", "شؤن" to "شؤون"
    )

    private data class Candidate(val display: String, val normalized: String, val learned: Boolean)

    // Built-in dictionaries are immutable, so normalize them once rather than on every keypress.
    private val normalizedEnglishWords by lazy {
        englishWords.mapNotNull { word ->
            normalize(word, true).takeIf { it.isNotEmpty() }?.let { it to word }
        }
    }
    private val normalizedArabicWords by lazy {
        arabicWords.mapNotNull { word ->
            normalize(word, false).takeIf { it.isNotEmpty() }?.let { it to word }
        }
    }

    fun suggest(prefix: String, english: Boolean, learnedWords: Set<String> = emptySet()): List<String> {
        if (prefix.length < 2) return emptyList()
        val key = normalize(prefix, english)
        if (key.isEmpty()) return emptyList()

        // Normalize each candidate once and collapse equivalent spellings before ranking.
        // Learned forms win ties, while the original spelling is preserved for display.
        val learnedKeys = learnedWords.mapTo(HashSet()) { normalize(it, english) }
        val builtInCandidates = if (english) normalizedEnglishWords else normalizedArabicWords
        val candidates = LinkedHashMap<String, String>()
        builtInCandidates.forEach { (normalized, display) ->
            if (normalized != key) candidates[normalized] = display
        }
        // A learned spelling replaces an equivalent built-in display form without duplicating it.
        learnedWords.forEach { display ->
            val normalized = normalize(display, english)
            if (normalized.isNotEmpty() && normalized != key) candidates[normalized] = display
        }
        val ranked = candidates.entries.map { (normalized, display) ->
            Candidate(display, normalized, normalized in learnedKeys)
        }
        val prefixMatches = ranked.asSequence()
            .filter { it.normalized.startsWith(key) }
            .sortedWith(compareByDescending<Candidate> { it.learned }
                .thenBy { it.normalized.length }.thenBy { it.normalized })
            .take(2)
            .toList()

        if (prefixMatches.size >= 2) return listOf(prefix) + prefixMatches.map { it.display }

        val selectedKeys = prefixMatches.mapTo(HashSet()) { it.normalized }
        val maxDistance = if (key.length <= 4) 1 else 2
        val fuzzyMatches = ranked.asSequence()
            .filter { it.normalized !in selectedKeys &&
                kotlin.math.abs(it.normalized.length - key.length) <= maxDistance }
            .map { it to editDistance(key, it.normalized, maxDistance) }
            .filter { it.second in 1..maxDistance }
            .sortedWith(compareBy<Pair<Candidate, Int>> { it.second }
                .thenByDescending { it.first.learned }
                .thenBy { kotlin.math.abs(it.first.normalized.length - key.length) }
                .thenBy { it.first.normalized })
            .take(2 - prefixMatches.size)
            .map { it.first.display }
            .toList()

        return listOf(prefix) + prefixMatches.map { it.display } + fuzzyMatches
    }

    // Phrase keys are normalized once and reused on every keystroke.
    private val normalizedEnglishPhrases by lazy {
        mapOf(
            "how" to listOf("are", "do"),
            "thank" to listOf("you"),
            "good" to listOf("morning", "day", "evening"),
            "see" to listOf("you"),
            "nice" to listOf("to"),
            "i" to listOf("am", "think", "want", "need"),
            "i'm" to listOf("going", "sure", "sorry", "happy"),
            "are" to listOf("you", "we"),
            "have" to listOf("a", "you"),
            "what" to listOf("is", "are", "do", "about"),
            "where" to listOf("are", "is", "can"),
            "can" to listOf("you", "i", "we"),
            "please" to listOf("let", "help", "send"),
            "let" to listOf("me", "us"),
            "looking" to listOf("for", "forward"),
            "on" to listOf("the", "my", "this"),
            "in" to listOf("the", "my", "this"),
            "it" to listOf("is", "was", "will"),
            "this" to listOf("is", "will", "one"),
            "we" to listOf("can", "will", "are"),
            "you" to listOf("can", "are", "will"),
            "i'll" to listOf("be", "send", "try"),
            "i've" to listOf("been", "got", "already"),
            "i'd" to listOf("like", "love", "prefer")
        ).mapKeys { (key, _) -> normalize(key, true) }
    }
    private val normalizedArabicPhrases by lazy {
        mapOf(
            "كيف" to listOf("حالك", "يمكن"),
            "السلام" to listOf("عليكم"),
            "صباح" to listOf("الخير"),
            "مساء" to listOf("الخير"),
            "شكرا" to listOf("لك", "جزيلا"),
            "من" to listOf("فضلك", "أجل", "الممكن"),
            "الحمد" to listOf("لله"),
            "ان" to listOf("شاء", "كان"),
            "شاء" to listOf("الله"),
            "انا" to listOf("أريد", "أحتاج", "بخير", "أعتقد"),
            "أريد" to listOf("أن", "هذا", "مساعدة"),
            "أحتاج" to listOf("إلى", "مساعدة"),
            "هل" to listOf("يمكن", "لديك", "هذا"),
            "يمكن" to listOf("أن", "إضافة", "استخدام"),
            "كل" to listOf("شيء", "يوم", "عام"),
            "هذا" to listOf("هو", "جيد", "ممتاز"),
            "لا" to listOf("يوجد", "يمكن", "أريد"),
            "بما" to listOf("أن"),
            "وعليكم" to listOf("السلام"),
            "مرحبا" to listOf("بك"),
            "أعتقد" to listOf("أن"),
            "أرجو" to listOf("أن"),
            "يسعد" to listOf("صباحك", "مساؤك")
        ).mapKeys { (key, _) -> normalize(key, false) }
    }

    // Two-word context patterns improve predictions beyond a single previous token.
    private val normalizedEnglishContextPhrases by lazy {
        mapOf(
            "how are" to listOf("you"),
            "thank you" to listOf("for"),
            "good morning" to listOf("everyone", "to"),
            "i am" to listOf("ready", "here", "happy"),
            "i need" to listOf("help", "to"),
            "do you" to listOf("want", "need", "think", "know"),
            "are you" to listOf("ready", "okay", "sure"),
            "can you" to listOf("help", "please", "send"),
            "would you" to listOf("like", "please", "mind"),
            "see you" to listOf("soon", "tomorrow", "again")
        ).mapKeys { (key, _) -> key.split(" ").joinToString(" ") { normalize(it, true) } }
    }
    private val normalizedArabicContextPhrases by lazy {
        mapOf(
            "كيف حالك" to listOf("اليوم", "الآن"),
            "السلام عليكم" to listOf("ورحمة", "أهلا"),
            "صباح الخير" to listOf("جميعا", "عليك"),
            "مساء الخير" to listOf("جميعا", "عليك"),
            "هل يمكن" to listOf("أن", "مساعدتي"),
            "أنا أريد" to listOf("أن", "شراء", "معرفة"),
            "إن شاء" to listOf("الله"),
            "الحمد لله" to listOf("دائما", "على")
        ).mapKeys { (key, _) -> key.split(" ").joinToString(" ") { normalize(it, false) } }
    }

    fun nextWords(context: String, english: Boolean): List<String> {
        val previous = context.trimEnd()
            .takeLastWhile { !it.isWhitespace() }
            .trim('.', ',', '،', '!', '?', '؟', ';', ':', '"', '\'', '(', ')', '[', ']')
        if (previous.isEmpty()) return emptyList()
        val key = normalize(previous, english)
        val words = context.trimEnd()
            .split(Regex("\\s+"))
            .takeLast(2)
            .map { token -> token.trim('.', ',', '،', '!', '?', '؟', ';', ':', '"', '\'', '(', ')', '[', ']') }
            .filter { it.isNotBlank() }
            .map { normalize(it, english) }
        val contextKey = words.joinToString(" ")
        val contextual = if (english) normalizedEnglishContextPhrases[contextKey]
            else normalizedArabicContextPhrases[contextKey]
        val phrases = if (english) normalizedEnglishPhrases else normalizedArabicPhrases
        return (contextual ?: phrases[key].orEmpty())
            .distinctBy { normalize(it, english) }
    }

    fun correct(word: String, english: Boolean): String? {
        if (word.isBlank()) return null
        if (!english) {
            val normalized = normalize(word, false)
            return arabicCorrections.entries.firstOrNull {
                normalize(it.key, false) == normalized
            }?.value
        }
        val replacement = englishCorrections[word.lowercase()] ?: return null
        return when {
            word.all { !it.isLetter() || it.isUpperCase() } -> replacement.uppercase()
            word.firstOrNull()?.isUpperCase() == true ->
                replacement.replaceFirstChar { it.uppercase() }
            else -> replacement
        }
    }

    /** Stable key for local word-pair learning; never leaves the device. */
    fun normalizeForLearning(value: String, english: Boolean): String = normalize(value, english)

    // Precompiled Arabic mark matcher: covers harakat, Quranic annotation marks,
    // and tatweel so equivalent spellings share one local suggestion key.
    private val arabicMarks = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

    private fun normalize(value: String, english: Boolean): String {
        val lowered = value.lowercase()
        if (english) return lowered
        return lowered.replace(arabicMarks, "")
            // Canonicalize common Arabic/Persian keyboard variants for matching only.
            // Candidate spelling remains unchanged in the suggestion UI.
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
            .replace('ى', 'ي')
            .replace('ی', 'ي').replace('ې', 'ي')
            .replace('ک', 'ك')
    }

    /** Bounded Levenshtein distance; stops once a row cannot meet the limit. */
    private fun editDistance(a: String, b: String, limit: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > limit) return limit + 1
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in a.indices) {
            current[0] = i + 1
            var rowMin = current[0]
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                current[j + 1] = minOf(
                    current[j] + 1,
                    previous[j + 1] + 1,
                    previous[j] + cost
                )
                rowMin = minOf(rowMin, current[j + 1])
            }
            if (rowMin > limit) return limit + 1
            val recycled = previous
            previous = current
            current = recycled
        }
        return previous[b.length]
    }
}
