package com.tricklenet.press.data

import java.util.Locale

/** A language the app can filter by and hand to the system TTS engine. */
data class PressLanguage(
    val code: String,
    val english: String,
    val native: String,
    val region: String = "",
) {
    val bcp47: String get() = if (region.isBlank()) code else "$code-$region"
    val locale: Locale get() = Locale.forLanguageTag(bcp47)

    /** Compact label for chips: native name, with the English name when it differs and is short enough. */
    val chipLabel: String get() = native
}

/**
 * World-language registry. Covers the built-in catalog languages (English, Hindi, Bangla, Punjabi) plus
 * major languages that have bundled international feeds or that users can add their own feeds for.
 */
object PressLanguages {
    val all: List<PressLanguage> = listOf(
        PressLanguage("en", "English", "English", "US"),
        PressLanguage("hi", "Hindi", "हिन्दी", "IN"),
        PressLanguage("bn", "Bangla", "বাংলা", "IN"),
        PressLanguage("pa", "Punjabi", "ਪੰਜਾਬੀ", "IN"),
        PressLanguage("ur", "Urdu", "اردو", "PK"),
        PressLanguage("ta", "Tamil", "தமிழ்", "IN"),
        PressLanguage("te", "Telugu", "తెలుగు", "IN"),
        PressLanguage("mr", "Marathi", "मराठी", "IN"),
        PressLanguage("gu", "Gujarati", "ગુજરાતી", "IN"),
        PressLanguage("kn", "Kannada", "ಕನ್ನಡ", "IN"),
        PressLanguage("ml", "Malayalam", "മലയാളം", "IN"),
        PressLanguage("si", "Sinhala", "සිංහල", "LK"),
        PressLanguage("ne", "Nepali", "नेपाली", "NP"),
        PressLanguage("es", "Spanish", "Español", "ES"),
        PressLanguage("fr", "French", "Français", "FR"),
        PressLanguage("de", "German", "Deutsch", "DE"),
        PressLanguage("pt", "Portuguese", "Português", "BR"),
        PressLanguage("it", "Italian", "Italiano", "IT"),
        PressLanguage("nl", "Dutch", "Nederlands", "NL"),
        PressLanguage("sv", "Swedish", "Svenska", "SE"),
        PressLanguage("da", "Danish", "Dansk", "DK"),
        PressLanguage("no", "Norwegian", "Norsk", "NO"),
        PressLanguage("fi", "Finnish", "Suomi", "FI"),
        PressLanguage("pl", "Polish", "Polski", "PL"),
        PressLanguage("cs", "Czech", "Čeština", "CZ"),
        PressLanguage("ro", "Romanian", "Română", "RO"),
        PressLanguage("hu", "Hungarian", "Magyar", "HU"),
        PressLanguage("el", "Greek", "Ελληνικά", "GR"),
        PressLanguage("ru", "Russian", "Русский", "RU"),
        PressLanguage("uk", "Ukrainian", "Українська", "UA"),
        PressLanguage("mk", "Macedonian", "Македонски", "MK"),
        PressLanguage("tr", "Turkish", "Türkçe", "TR"),
        PressLanguage("ar", "Arabic", "العربية", "SA"),
        PressLanguage("fa", "Persian", "فارسی", "IR"),
        PressLanguage("he", "Hebrew", "עברית", "IL"),
        PressLanguage("ky", "Kyrgyz", "Кыргызча", "KG"),
        PressLanguage("uz", "Uzbek", "Oʻzbekcha", "UZ"),
        PressLanguage("az", "Azerbaijani", "Azərbaycanca", "AZ"),
        PressLanguage("id", "Indonesian", "Bahasa Indonesia", "ID"),
        PressLanguage("ms", "Malay", "Bahasa Melayu", "MY"),
        PressLanguage("vi", "Vietnamese", "Tiếng Việt", "VN"),
        PressLanguage("th", "Thai", "ไทย", "TH"),
        PressLanguage("my", "Burmese", "မြန်မာ", "MM"),
        PressLanguage("zh", "Chinese", "中文", "CN"),
        PressLanguage("ja", "Japanese", "日本語", "JP"),
        PressLanguage("ko", "Korean", "한국어", "KR"),
        PressLanguage("sw", "Swahili", "Kiswahili", "KE"),
        PressLanguage("ha", "Hausa", "Hausa", "NG"),
        PressLanguage("so", "Somali", "Soomaali", "SO"),
        PressLanguage("am", "Amharic", "አማርኛ", "ET"),
        PressLanguage("om", "Oromo", "Afaan Oromoo", "ET"),
        PressLanguage("ti", "Tigrinya", "ትግርኛ", "ET"),
    )

    private val byCode: Map<String, PressLanguage> = all.associateBy { it.code }

    /** Shortlist used on fresh installs (matches the original bundled catalog). */
    val defaultShortlist: List<String> = listOf("en", "hi", "bn", "pa")

    fun find(code: String?): PressLanguage? = byCode[code?.trim()?.lowercase()?.take(2) ?: ""]

    fun normalizeList(codes: Collection<String>): List<String> =
        codes.mapNotNull { find(it)?.code }.distinct()

    /** Label used on Stations filter chips. */
    fun chipLabel(code: String): String =
        if (code.equals("ALL", ignoreCase = true)) "All" else find(code)?.chipLabel ?: code.uppercase(Locale.US)

    fun locale(code: String): Locale = find(code)?.locale ?: Locale.ENGLISH

    fun englishName(code: String): String = find(code)?.english ?: code.uppercase(Locale.US)
}
