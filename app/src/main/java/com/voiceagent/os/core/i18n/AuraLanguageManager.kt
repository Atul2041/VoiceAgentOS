package com.voiceagent.os.core.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.compositionLocalOf
import java.util.Locale

enum class AuraLangRegion { GLOBAL, INDIA }

/**
 * Full multilingual registry covering major world languages and all 22 scheduled Indian languages.
 * English (en-US) is the default; users can also select "System Language" or any language below.
 */
enum class AuraAppLanguage(
    val tag: String,
    val label: String,
    val nativeLabel: String,
    val region: AuraLangRegion,
    val isRtl: Boolean = false
) {
    // Global Major Languages
    ENGLISH("en-US", "English (US)", "English", AuraLangRegion.GLOBAL),
    ENGLISH_IN("en-IN", "English (India)", "English (India)", AuraLangRegion.GLOBAL),
    SPANISH("es-ES", "Spanish", "Español", AuraLangRegion.GLOBAL),
    FRENCH("fr-FR", "French", "Français", AuraLangRegion.GLOBAL),
    GERMAN("de-DE", "German", "Deutsch", AuraLangRegion.GLOBAL),
    ARABIC("ar-SA", "Arabic", "العربية", AuraLangRegion.GLOBAL, isRtl = true),
    CHINESE("zh-CN", "Chinese", "中文", AuraLangRegion.GLOBAL),
    JAPANESE("ja-JP", "Japanese", "日本語", AuraLangRegion.GLOBAL),
    KOREAN("ko-KR", "Korean", "한국어", AuraLangRegion.GLOBAL),
    RUSSIAN("ru-RU", "Russian", "Русский", AuraLangRegion.GLOBAL),
    PORTUGUESE("pt-BR", "Portuguese", "Português", AuraLangRegion.GLOBAL),
    ITALIAN("it-IT", "Italian", "Italiano", AuraLangRegion.GLOBAL),
    TURKISH("tr-TR", "Turkish", "Türkçe", AuraLangRegion.GLOBAL),
    INDONESIAN("id-ID", "Indonesian", "Bahasa Indonesia", AuraLangRegion.GLOBAL),

    // Indian Languages (all 22 scheduled + Hinglish/Nepali)
    HINDI("hi-IN", "Hindi", "हिन्दी", AuraLangRegion.INDIA),
    GUJARATI("gu-IN", "Gujarati", "ગુજરાતી", AuraLangRegion.INDIA),
    MARATHI("mr-IN", "Marathi", "मराठी", AuraLangRegion.INDIA),
    BENGALI("bn-IN", "Bengali", "বাংলা", AuraLangRegion.INDIA),
    TAMIL("ta-IN", "Tamil", "தமிழ்", AuraLangRegion.INDIA),
    TELUGU("te-IN", "Telugu", "తెలుగు", AuraLangRegion.INDIA),
    KANNADA("kn-IN", "Kannada", "ಕನ್ನಡ", AuraLangRegion.INDIA),
    MALAYALAM("ml-IN", "Malayalam", "മലയാളം", AuraLangRegion.INDIA),
    PUNJABI("pa-IN", "Punjabi", "ਪੰਜਾਬੀ", AuraLangRegion.INDIA),
    ODIA("or-IN", "Odia", "ଓଡ଼ିଆ", AuraLangRegion.INDIA),
    ASSAMESE("as-IN", "Assamese", "অসমীয়া", AuraLangRegion.INDIA),
    URDU("ur-IN", "Urdu", "اردو", AuraLangRegion.INDIA, isRtl = true),
    SANSKRIT("sa-IN", "Sanskrit", "संस्कृतम्", AuraLangRegion.INDIA),
    NEPALI("ne-NP", "Nepali", "नेपाली", AuraLangRegion.INDIA),
    KONKANI("kok-IN", "Konkani", "कोंकणी", AuraLangRegion.INDIA),
    MAITHILI("mai-IN", "Maithili", "मैथिली", AuraLangRegion.INDIA),
    SINDHI("sd-IN", "Sindhi", "سنڌي", AuraLangRegion.INDIA, isRtl = true),
    KASHMIRI("ks-IN", "Kashmiri", "کٲشُر", AuraLangRegion.INDIA, isRtl = true),
    DOGRI("doi-IN", "Dogri", "डोगरी", AuraLangRegion.INDIA),
    MANIPURI("mni-IN", "Manipuri", "মৈতৈলোন্", AuraLangRegion.INDIA),
    BODO("brx-IN", "Bodo", "बड़ो", AuraLangRegion.INDIA),
    SANTALI("sat-IN", "Santali", "ᱥᱟᱱᱛᱟᱲᱤ", AuraLangRegion.INDIA);

    val baseCode: String get() = tag.substringBefore("-").lowercase(Locale.ROOT)

    companion object {
        const val SYSTEM_TAG = "system"

        fun fromTag(tag: String?): AuraAppLanguage {
            if (tag.isNullOrBlank() || tag.equals(SYSTEM_TAG, ignoreCase = true)) {
                return resolveDeviceLanguage()
            }
            return entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) }
                ?: entries.firstOrNull { it.baseCode.equals(tag.substringBefore("-"), ignoreCase = true) }
                ?: ENGLISH
        }

        fun resolveDeviceLanguage(): AuraAppLanguage {
            val sys = Locale.getDefault()
            val fullTag = sys.toLanguageTag()
            entries.firstOrNull { it.tag.equals(fullTag, ignoreCase = true) }?.let { return it }
            val code = sys.language.lowercase(Locale.ROOT)
            return entries.firstOrNull { it.baseCode == code } ?: ENGLISH
        }
    }
}

data class AuraStrings(
    val langTag: String,
    val listening: String,
    val thinking: String,
    val speaking: String,
    val ready: String,
    val askPlaceholder: String,
    val navHome: String,
    val navStudio: String,
    val navActivity: String,
    val navChat: String,
    val pillMusic: String,
    val pillStudy: String,
    val pillPersona: String,
    val cardSystem: String,
    val cardToday: String,
    val cardMood: String,
    val cardBattery: String,
    val greetMorning: String,
    val greetAfternoon: String,
    val greetEvening: String,
    val greetLateNight: String,
    val searchSettings: String,
    val secHome: String,
    val secProductivity: String,
    val secSystem: String,
    val secOther: String,
    val dHome: String,
    val dStudyMode: String,
    val dAuraHome: String,
    val dPersona: String,
    val dMarkets: String,
    val dMarketing: String,
    val dDocuments: String,
    val dMyPictures: String,
    val dCoding: String,
    val dTerminal: String,
    val dGames: String,
    val dBrowser: String,
    val dAccessibility: String,
    val dSettings: String,
    val dRules: String,
    val dPcPhone: String,
    val dPrivacy: String,
    val dAbout: String,
    val dUpgrade: String,
    val dNotifications: String,
    val personaTitle: String,
    val useLabel: String,
    val alreadyInUse: String,
    val mode3dLive: String,
    val mode2dArt: String,
    val loadCustomVrm: String,
    val resetDefaultVrm: String,
    val languageTitle: String,
    val languageSubtitle: String,
    val systemDefault: String,
    val speakWhileTyping: String,
    val liveCaptions: String,
    val writeWhileSpeaking: String,
    val welcomeMessage: String,
    val confirmAction: String,
    val yesProceed: String,
    val cancel: String
)

val LocalAuraStrings = compositionLocalOf { AuraLanguageManager.englishStrings() }

object AuraLanguageManager {

    private const val PREFS = "aura_hub_prefs_v1"
    private const val KEY_APP_LANG = "app_ui_lang_tag"
    private const val KEY_SPEAK_WHILE_TYPING = "speak_while_typing"
    private const val KEY_LIVE_CAPTIONS = "live_captions_while_speaking"
    private const val KEY_WRITE_WHILE_SPEAKING = "write_while_speaking"

    fun getSavedSelectionTag(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getString(KEY_APP_LANG, AuraAppLanguage.ENGLISH.tag)
            .orEmpty()
            .ifBlank { AuraAppLanguage.ENGLISH.tag }
    }

    fun getActiveLanguage(context: Context): AuraAppLanguage =
        AuraAppLanguage.fromTag(getSavedSelectionTag(context))

    fun setAppLanguageTag(context: Context, tag: String) {
        val clean = if (tag.equals(AuraAppLanguage.SYSTEM_TAG, ignoreCase = true)) {
            AuraAppLanguage.SYSTEM_TAG
        } else {
            AuraAppLanguage.fromTag(tag).tag
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_APP_LANG, clean)
            .putString("spoken_lang_tag", AuraAppLanguage.fromTag(clean).tag)
            .apply()
    }

    fun isSpeakWhileTyping(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SPEAK_WHILE_TYPING, false)

    fun setSpeakWhileTyping(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SPEAK_WHILE_TYPING, enabled).apply()
    }

    fun isLiveCaptionsEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_LIVE_CAPTIONS, true)

    fun setLiveCaptionsEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LIVE_CAPTIONS, enabled).apply()
    }

    fun isWriteWhileSpeakingEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_WRITE_WHILE_SPEAKING, true)

    fun setWriteWhileSpeakingEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_WRITE_WHILE_SPEAKING, enabled).apply()
    }

    fun wrapContext(base: Context): Context {
        val lang = getActiveLanguage(base)
        val locale = Locale.forLanguageTag(lang.tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun aiReplyLanguageRule(tag: String): String {
        val lang = AuraAppLanguage.fromTag(tag)
        return "Reply naturally in ${lang.label} (${lang.nativeLabel}, tag=${lang.tag}) unless the user explicitly asks for another language."
    }

    fun englishStrings(tag: String = "en-US"): AuraStrings = AuraStrings(
        langTag = tag,
        listening = "Listening...",
        thinking = "Thinking...",
        speaking = "Speaking...",
        ready = "Ready",
        askPlaceholder = "Ask %s anything...",
        navHome = "Home",
        navStudio = "Studio",
        navActivity = "Activity",
        navChat = "Chat",
        pillMusic = "Music",
        pillStudy = "Study",
        pillPersona = "Persona",
        cardSystem = "System",
        cardToday = "Today",
        cardMood = "Mood",
        cardBattery = "Battery",
        greetMorning = "Good morning,",
        greetAfternoon = "Good afternoon,",
        greetEvening = "Good evening,",
        greetLateNight = "Still up,",
        searchSettings = "Search settings",
        secHome = "HOME",
        secProductivity = "PRODUCTIVITY",
        secSystem = "SYSTEM",
        secOther = "OTHER",
        dHome = "Home",
        dStudyMode = "Study Mode",
        dAuraHome = "AURA Home",
        dPersona = "Persona",
        dMarkets = "Markets",
        dMarketing = "Marketing",
        dDocuments = "Documents",
        dMyPictures = "My pictures",
        dCoding = "Website / Coding",
        dTerminal = "Terminal",
        dGames = "Games with AURA",
        dBrowser = "Browser",
        dAccessibility = "Accessibility",
        dSettings = "Settings",
        dRules = "AURA Rules",
        dPcPhone = "PC ⇄ Phone",
        dPrivacy = "Privacy Policy",
        dAbout = "About",
        dUpgrade = "Upgrade",
        dNotifications = "Notifications",
        personaTitle = "Persona",
        useLabel = "Use %s",
        alreadyInUse = "Already in use",
        mode3dLive = "3D Live Avatar",
        mode2dArt = "2D Portrait",
        loadCustomVrm = "Load Custom .vrm",
        resetDefaultVrm = "Reset 3D Default",
        languageTitle = "Language & Speech Sync",
        languageSubtitle = "App UI language, voice STT/TTS & live read/write sync (35+ languages)",
        systemDefault = "System Language",
        speakWhileTyping = "Speak while typing",
        liveCaptions = "Write live captions while speaking",
        writeWhileSpeaking = "Write transcript live while listening",
        welcomeMessage = "Hello! I am %s (%d tools ready). Speak, type, or use the camera button for Visual AI.",
        confirmAction = "Confirm Action",
        yesProceed = "Yes, Proceed",
        cancel = "Cancel"
    )

    fun stringsFor(lang: AuraAppLanguage): AuraStrings {
        val en = englishStrings(lang.tag)
        return when (lang.baseCode) {
            "hi" -> en.copy(
                listening = "सुन रही हूँ...", thinking = "सोच रही हूँ...", speaking = "बोल रही हूँ...", ready = "तैयार",
                askPlaceholder = "%s से कुछ भी पूछें...", navHome = "होम", navStudio = "स्टूडियो", navActivity = "गतिविधि", navChat = "चैट",
                pillMusic = "म्यूज़िक", pillStudy = "स्टडी", pillPersona = "पर्सोना", cardSystem = "सिस्टम", cardToday = "आज", cardMood = "मूड", cardBattery = "बैटरी",
                greetMorning = "सुप्रभात,", greetAfternoon = "नमस्ते,", greetEvening = "शुभ संध्या,", greetLateNight = "अभी भी जागे हो,",
                searchSettings = "सेटिंग्स खोजें", secHome = "होम", secProductivity = "उत्पादकता", secSystem = "सिस्टम", secOther = "अन्य",
                dHome = "होम", dStudyMode = "स्टडी मोड", dAuraHome = "AURA होम", dPersona = "पर्सोना", dSettings = "सेटिंग्स",
                dCoding = "वेबसाइट / कोडिंग", dBrowser = "ब्राउज़र", dPrivacy = "गोपनीयता नीति", dAbout = "जानकारी", dUpgrade = "अपग्रेड", dNotifications = "नोटिफ़िकेशन",
                personaTitle = "पर्सोना", useLabel = "%s चुनें", alreadyInUse = "अभी उपयोग में", mode3dLive = "3D लाइव अवतार", mode2dArt = "2D पोर्ट्रेट",
                loadCustomVrm = "कस्टम .vrm लोड करें", resetDefaultVrm = "डिफ़ॉल्ट 3D", languageTitle = "भाषा और वॉइस सिंक",
                systemDefault = "सिस्टम भाषा", speakWhileTyping = "लिखते समय साथ बोलें", liveCaptions = "बोलते समय लाइव लिखें", writeWhileSpeaking = "सुनते समय इनपुट में लिखें",
                welcomeMessage = "नमस्ते! मैं %s हूँ (%d टूल्स तैयार)। बोलें, टाइप करें या कैमरा बटन से Visual AI चलाएँ।",
                confirmAction = "अनुमति कन्फर्म करें", yesProceed = "हाँ, करें", cancel = "रद्द करें"
            )
            "gu" -> en.copy(
                listening = "સાંભળી રહી છું...", thinking = "વિચારી રહી છું...", speaking = "બોલી રહી છું...", ready = "તૈયાર",
                askPlaceholder = "%s ને કંઈ પણ પૂછો...", navHome = "હોમ", navStudio = "સ્ટુડિયો", navActivity = "પ્રવૃત્તિ", navChat = "ચેટ",
                pillMusic = "સંગીત", pillStudy = "અભ્યાસ", pillPersona = "પર્સોના", cardSystem = "સિસ્ટમ", cardToday = "આજ", cardMood = "મૂડ", cardBattery = "બેટરી",
                greetMorning = "સુપ્રભાત,", greetAfternoon = "નમસ્તે,", greetEvening = "શુભ સાંજ,", greetLateNight = "હજી જાગો છો,",
                searchSettings = "સેટિંગ્સ શોધો", dHome = "હોમ", dStudyMode = "સ્ટડી મોડ", dPersona = "પર્સોના", dSettings = "સેટિંગ્સ",
                mode3dLive = "3D લાઇવ અવતાર", mode2dArt = "2D પોર્ટ્રેટ", systemDefault = "સિસ્ટમ ભાષા",
                speakWhileTyping = "લખતી વખતે સાથે બોલો", liveCaptions = "બોલતી વખતે લાઇવ લખો",
                welcomeMessage = "નમસ્તે! હું %s છું (%d ટૂલ્સ તૈયાર). બોલો, ટાઇપ કરો અથવા Visual AI વાપરો.",
                confirmAction = "પુષ્ટિ કરો", yesProceed = "હા, આગળ વધો", cancel = "રદ કરો"
            )
            "mr" -> en.copy(
                listening = "ऐकत आहे...", thinking = "विचार करत आहे...", speaking = "बोलत आहे...", ready = "तयार",
                askPlaceholder = "%s ला काहीही विचारा...", navHome = "होम", navStudio = "स्टुडिओ", navActivity = "कृती", navChat = "चॅट",
                pillMusic = "संगीत", pillStudy = "अभ्यास", pillPersona = "पर्सोना", dSettings = "सेटिंग्ज", dStudyMode = "स्टडी मोड",
                systemDefault = "सिस्टम भाषा", confirmAction = "खात्री करा", yesProceed = "होय", cancel = "रद्द करा"
            )
            "bn" -> en.copy(
                listening = "শুনছি...", thinking = "ভাবছি...", speaking = "বলছি...", ready = "প্রস্তুত",
                askPlaceholder = "%s কে যা খুশি জিজ্ঞাসা করুন...", navHome = "হোম", navStudio = "স্টুডিও", navActivity = "কার্যক্রম", navChat = "চ্যাট",
                pillMusic = "সঙ্গীত", pillStudy = "পড়াশোনা", pillPersona = "পার্সোনা", dSettings = "সেটিংস", systemDefault = "সিস্টেম ভাষা"
            )
            "ta" -> en.copy(
                listening = "கேட்கிறேன்...", thinking = "சிந்திக்கிறேன்...", speaking = "பேசுகிறேன்...", ready = "தயார்",
                askPlaceholder = "%s இடம் எதையும் கேளுங்கள்...", navHome = "முகப்பு", navStudio = "ஸ்டுடியோ", navActivity = "செயல்", navChat = "அரட்டை",
                pillMusic = "இசை", pillStudy = "படிப்பு", dSettings = "அமைப்புகள்", systemDefault = "கணினி மொழி"
            )
            "te" -> en.copy(
                listening = "వింటున్నాను...", thinking = "ఆలోచిస్తున్నాను...", speaking = "మాట్లాడుతున్నాను...", ready = "సిద్ధం",
                askPlaceholder = "%s ని ఏదైనా అడగండి...", navHome = "హోమ్", navStudio = "స్టూడియో", navActivity = "కార్యకలాపం", navChat = "చాట్",
                pillMusic = "సంగీతం", pillStudy = "చదువు", dSettings = "సెట్టింగ్‌లు", systemDefault = "సిస్టమ్ భాష"
            )
            "kn" -> en.copy(
                listening = "ಕೇಳುತ್ತಿದ್ದೇನೆ...", thinking = "ಯೋಚಿಸುತ್ತಿದ್ದೇನೆ...", speaking = "ಮಾತನಾಡುತ್ತಿದ್ದೇನೆ...", ready = "ಸಿದ್ಧ",
                askPlaceholder = "%s ಗೆ ಏನಾದರೂ ಕೇಳಿ...", navHome = "ಮುಖಪುಟ", navChat = "ಚಾಟ್", dSettings = "ಸೆಟ್ಟಿಂಗ್‌ಗಳು", systemDefault = "ಸಿಸ್ಟಮ್ ಭಾಷೆ"
            )
            "ml" -> en.copy(
                listening = "കേൾക്കുന്നു...", thinking = "ചിന്തിക്കുന്നു...", speaking = "സംസാരിക്കുന്നു...", ready = "തയ്യാർ",
                askPlaceholder = "%s നോട് എന്തും ചോദിക്കൂ...", navHome = "ഹോം", navChat = "ചാറ്റ്", dSettings = "ക്രമീകരണങ്ങൾ", systemDefault = "സിസ്റ്റം ഭാഷ"
            )
            "pa" -> en.copy(
                listening = "ਸੁਣ ਰਹੀ ਹਾਂ...", thinking = "ਸੋਚ ਰਹੀ ਹਾਂ...", speaking = "ਬੋਲ ਰਹੀ ਹਾਂ...", ready = "ਤਿਆਰ",
                askPlaceholder = "%s ਨੂੰ ਕੁਝ ਵੀ ਪੁੱਛੋ...", navHome = "ਹੋਮ", navChat = "ਚੈਟ", dSettings = "ਸੈਟਿੰਗਾਂ", systemDefault = "ਸਿਸਟਮ ਭਾਸ਼ਾ"
            )
            "ur" -> en.copy(
                listening = "سن رہی ہوں...", thinking = "سوچ رہی ہوں...", speaking = "بول رہی ہوں...", ready = "تیار",
                askPlaceholder = "%s سے کچھ بھی پوچھیں...", navHome = "ہوم", navStudio = "اسٹوڈیو", navActivity = "سرگرمی", navChat = "چیٹ",
                pillMusic = "موسیقی", pillStudy = "مطالعہ", dSettings = "ترتیبات", systemDefault = "سسٹم زبان"
            )
            "ar" -> en.copy(
                listening = "جارٍ الاستماع...", thinking = "أفكر...", speaking = "أتحدث...", ready = "جاهز",
                askPlaceholder = "اسأل %s أي شيء...", navHome = "الرئيسية", navStudio = "الاستوديو", navActivity = "النشاط", navChat = "الدردشة",
                pillMusic = "موسيقى", pillStudy = "دراسة", pillPersona = "الشخصية", cardSystem = "النظام", cardToday = "اليوم", cardMood = "المزاج", cardBattery = "البطارية",
                greetMorning = "صباح الخير،", greetAfternoon = "مساء الخير،", greetEvening = "مساء النور،", greetLateNight = "لا تزال مستيقظاً،",
                searchSettings = "ابحث في الإعدادات", dSettings = "الإعدادات", dStudyMode = "وضع الدراسة", dPersona = "الشخصية", systemDefault = "لغة النظام",
                speakWhileTyping = "التحدث أثناء الكتابة", liveCaptions = "الكتابة المباشرة أثناء التحدث", confirmAction = "تأكيد الإجراء", yesProceed = "نعم، متابعة", cancel = "إلغاء"
            )
            "es" -> en.copy(
                listening = "Escuchando...", thinking = "Pensando...", speaking = "Hablando...", ready = "Listo",
                askPlaceholder = "Pregunta a %s...", navHome = "Inicio", navStudio = "Estudio", navActivity = "Actividad", navChat = "Chat",
                pillMusic = "Música", pillStudy = "Estudio", pillPersona = "Persona", cardSystem = "Sistema", cardToday = "Hoy", cardMood = "Ánimo", cardBattery = "Batería",
                greetMorning = "Buenos días,", greetAfternoon = "Buenas tardes,", greetEvening = "Buenas noches,", greetLateNight = "¿Aún despierto?,",
                searchSettings = "Buscar ajustes", dSettings = "Ajustes", dStudyMode = "Modo Estudio", systemDefault = "Idioma del sistema"
            )
            "fr" -> en.copy(
                listening = "À l'écoute...", thinking = "Réflexion...", speaking = "Parole...", ready = "Prêt",
                askPlaceholder = "Demandez à %s...", navHome = "Accueil", navStudio = "Studio", navActivity = "Activité", navChat = "Chat",
                pillMusic = "Musique", pillStudy = "Étude", cardSystem = "Système", cardToday = "Aujourd'hui", cardBattery = "Batterie",
                searchSettings = "Rechercher", dSettings = "Paramètres", systemDefault = "Langue du système"
            )
            "de" -> en.copy(
                listening = "Hört zu...", thinking = "Denkt nach...", speaking = "Spricht...", ready = "Bereit",
                askPlaceholder = "Frag %s etwas...", navHome = "Start", navStudio = "Studio", navActivity = "Aktivität", navChat = "Chat",
                pillMusic = "Musik", pillStudy = "Lernen", cardSystem = "System", cardToday = "Heute", cardBattery = "Akku",
                searchSettings = "Einstellungen suchen", dSettings = "Einstellungen", systemDefault = "Systemsprache"
            )
            "zh" -> en.copy(
                listening = "正在聆听...", thinking = "正在思考...", speaking = "正在说话...", ready = "就绪",
                askPlaceholder = "向 %s 提问...", navHome = "首页", navStudio = "工作室", navActivity = "动态", navChat = "对话",
                pillMusic = "音乐", pillStudy = "学习", pillPersona = "形象", cardSystem = "系统", cardToday = "今天", cardBattery = "电量",
                searchSettings = "搜索设置", dSettings = "设置", systemDefault = "系统语言"
            )
            "ja" -> en.copy(
                listening = "聞いています...", thinking = "考えています...", speaking = "話しています...", ready = "準備完了",
                askPlaceholder = "%s に何でも聞いてください...", navHome = "ホーム", navStudio = "スタジオ", navActivity = "履歴", navChat = "チャット",
                pillMusic = "音楽", pillStudy = "学習", cardSystem = "システム", cardToday = "今日", cardBattery = "バッテリー",
                searchSettings = "設定を検索", dSettings = "設定", systemDefault = "システム言語"
            )
            "ko" -> en.copy(
                listening = "듣는 중...", thinking = "생각 중...", speaking = "말하는 중...", ready = "준비됨",
                askPlaceholder = "%s에게 무엇이든 물어보세요...", navHome = "홈", navStudio = "스튜디오", navActivity = "활동", navChat = "채팅",
                dSettings = "설정", systemDefault = "시스템 언어"
            )
            "ru" -> en.copy(
                listening = "Слушаю...", thinking = "Думаю...", speaking = "Говорю...", ready = "Готово",
                askPlaceholder = "Спросите %s...", navHome = "Главная", navStudio = "Студия", navActivity = "Активность", navChat = "Чат",
                dSettings = "Настройки", systemDefault = "Язык системы"
            )
            "pt" -> en.copy(
                listening = "Ouvindo...", thinking = "Pensando...", speaking = "Falando...", ready = "Pronto",
                askPlaceholder = "Pergunte ao %s...", navHome = "Início", navStudio = "Estúdio", navActivity = "Atividade", navChat = "Chat",
                dSettings = "Configurações", systemDefault = "Idioma do sistema"
            )
            "tr" -> en.copy(
                listening = "Dinliyorum...", thinking = "Düşünüyorum...", speaking = "Konuşuyorum...", ready = "Hazır",
                askPlaceholder = "%s'ya sor...", navHome = "Ana Sayfa", navChat = "Sohbet", dSettings = "Ayarlar", systemDefault = "Sistem dili"
            )
            "id" -> en.copy(
                listening = "Mendengarkan...", thinking = "Berpikir...", speaking = "Berbicara...", ready = "Siap",
                askPlaceholder = "Tanya %s apa saja...", navHome = "Beranda", navChat = "Obrolan", dSettings = "Pengaturan", systemDefault = "Bahasa sistem"
            )
            "it" -> en.copy(
                listening = "In ascolto...", thinking = "Sto pensando...", speaking = "Sto parlando...", ready = "Pronto",
                askPlaceholder = "Chiedi a %s...", navHome = "Home", navChat = "Chat", dSettings = "Impostazioni", systemDefault = "Lingua di sistema"
            )
            else -> en
        }
    }
}
