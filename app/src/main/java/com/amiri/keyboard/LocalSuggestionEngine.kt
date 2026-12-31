package com.amiri.keyboard

/**
 * Small offline-first suggestion and autocorrection dictionary.
 * It never reads or transmits text outside the active input connection.
 */
object LocalSuggestionEngine {
    private val englishWords = """
        about above after again all also always am an and any are around as ask at away back
        be because been before being below between big both but by call can come could day did
        different do does doing down each even every example feel few find first for from get
        give go good great had has have he help her here him his how I if in into is it its
        just know like little long look love make many may me more most much must my new no not
        now of off often on one only or other our out over people please right said same say see
        she should so some something still such take than that the their them then there these
        they thing think this those through time to too try two up us use very want was way we
        well were what when where which who why will with work would write yes you your hello
        world keyboard beautiful morning evening thank thanks today tomorrow yesterday
    """.trimIndent().split(Regex("\\s+")).map { it.lowercase() }.distinct()

    private val arabicWords = listOf(
        "أنا","أنت","أنتِ","هو","هي","نحن","هذا","هذه","ذلك","التي","الذي","من","في","على",
        "إلى","عن","مع","كل","كان","كانت","يكون","يمكن","لا","نعم","مرحبا","السلام","عليكم",
        "السلام عليكم","شكرا","شكراً","كيف","حالك","الحمد","لله","صباح","الخير","مساء","الخير",
        "اليوم","غدا","غداً","جميل","جدا","جداً","أريد","أحتاج","ممتاز","جيد","عمل","وقت",
        "اللغة","العربية","الإنجليزية","لوحة","مفاتيح","كتابة","ذكي","ذكية","تطبيق","هاتف"
    )

    private val englishCorrections = mapOf(
        "teh" to "the", "thier" to "their", "recieve" to "receive",
        "adn" to "and", "taht" to "that", "dont" to "don't",
        "doesnt" to "doesn't", "im" to "I'm", "i" to "I"
    )
    private val arabicCorrections = mapOf(
        "انشاءالله" to "إن شاء الله", "انشالله" to "إن شاء الله",
        "شكراا" to "شكراً", "مرحباا" to "مرحباً"
    )

    fun suggest(prefix: String, english: Boolean): List<String> {
        if (prefix.length < 2) return emptyList()
        val words = if (english) englishWords else arabicWords
        val normalized = if (english) prefix.lowercase() else prefix
        val matches = words.filter {
            if (english) it.startsWith(normalized) && !it.equals(normalized, true)
            else it.startsWith(normalized) && it != normalized
        }.sortedBy { it.length }.take(3)
        return if (matches.isEmpty()) listOf(prefix) else listOf(prefix) + matches.take(2)
    }

    fun correct(word: String, english: Boolean): String? {
        if (word.isBlank()) return null
        return if (english) englishCorrections[word.lowercase()] else arabicCorrections[word]
    }
}
