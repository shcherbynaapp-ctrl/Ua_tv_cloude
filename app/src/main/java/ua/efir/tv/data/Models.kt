package ua.efir.tv.data

/** Один потік (посилання) каналу. У каналу може бути кілька резервних потоків. */
data class Stream(
    val url: String,
    val quality: String? = null,
    val labels: List<String> = emptyList(),
    val userAgent: String? = null,
    val referrer: String? = null,
)

data class Channel(
    /** Стабільний ідентифікатор: tvg-id з плейлиста або нормалізована назва. */
    val id: String,
    val tvgId: String?,
    val name: String,
    val logo: String?,
    val categories: List<String>,
    val streams: List<Stream>,
    /** Код країни з tvg-id (наприклад "ua"), якщо є. */
    val country: String?,
    /** Назва з плейлиста (зазвичай латиницею). */
    val latinName: String = name,
    /** Області мовлення ("UA-56"). Порожньо для загальнонаціональних. */
    val regions: Set<String> = emptySet(),
) {
    val isUkrainian: Boolean get() = country == "ua"
    val geoBlocked: Boolean get() = streams.all { "Geo-blocked" in it.labels }
    /** Суспільне мовлення та державні канали (Перший, Рада, FREEДОМ, Дім). */
    val isPublic: Boolean
        get() = id.contains("suspilne") || id == "pershyi.ua" || id == "radatv.ua" || id == "freedom.ua" || id == "dim.ua" ||
            name.contains("Суспільне", ignoreCase = true) || latinName.contains("Suspilne", ignoreCase = true)
    val isRegional: Boolean get() = regions.isNotEmpty() && !id.startsWith("suspilnenews")
    val bestQuality: Int get() = streams.maxOfOrNull { it.quality?.dropLast(1)?.toIntOrNull() ?: 0 } ?: 0
}

enum class StreamStatus { UNKNOWN, CHECKING, ONLINE, OFFLINE }

data class Programme(
    val start: Long,
    val stop: Long,
    val title: String,
    val description: String?,
    val category: String?,
) {
    fun isLive(now: Long) = now in start until stop
    fun progress(now: Long): Float =
        if (stop <= start) 0f else ((now - start).toFloat() / (stop - start)).coerceIn(0f, 1f)
}

/** Джерело каналів: країна, мова або категорія з iptv-org. */
data class Source(val id: String, val title: String, val url: String)

object Sources {
    private const val BASE = "https://iptv-org.github.io/iptv"

    fun country(code: String, title: String) =
        Source("country:$code", title, "$BASE/countries/${code.lowercase()}.m3u")

    val ukraine = country("ua", "Україна")
    val ukrainianLanguage = Source("lang:ukr", "Українською мовою", "$BASE/languages/ukr.m3u")

    /** Додаткові країни, які можна ввімкнути в налаштуваннях. */
    val optional: List<Source> = listOf(
        country("pl", "Польща"),
        country("md", "Молдова"),
        country("ro", "Румунія"),
        country("de", "Німеччина"),
        country("uk", "Велика Британія"),
        country("us", "США"),
        country("fr", "Франція"),
        country("it", "Італія"),
        country("es", "Іспанія"),
        country("cz", "Чехія"),
        country("sk", "Словаччина"),
        country("hu", "Угорщина"),
        country("ge", "Грузія"),
        country("lt", "Литва"),
        country("lv", "Латвія"),
        country("ee", "Естонія"),
        Source("country:int", "Міжнародні", "$BASE/countries/int.m3u"),
    )

    val defaults = listOf(ukraine, ukrainianLanguage)
    val all = defaults + optional

    /**
     * Додаткові і резервні потоки українських каналів (оновлюються щоночі).
     * Завжди ввімкнені і не залежать від налаштувань.
     */
    val extra = Source(
        "extra:ua",
        "Додаткові потоки",
        "https://raw.githubusercontent.com/shcherbynaapp-ctrl/ua_tv_cloude/main/playlists/ua-extra.m3u",
    )

    /** Джерела, які завантажує додаток: вибрані користувачем плюс додаткові. */
    fun active(selected: Set<String>): List<Source> =
        all.filter { it.id in selected }.ifEmpty { defaults } + extra
}

object Categories {
    private val names = mapOf(
        "animation" to "Мультфільми",
        "auto" to "Авто",
        "business" to "Бізнес",
        "classic" to "Класика",
        "comedy" to "Комедії",
        "cooking" to "Кулінарія",
        "culture" to "Культура",
        "documentary" to "Документальні",
        "education" to "Освіта",
        "entertainment" to "Розважальні",
        "family" to "Сімейні",
        "general" to "Загальні",
        "kids" to "Дитячі",
        "legislative" to "Парламентські",
        "lifestyle" to "Стиль життя",
        "movies" to "Кіно",
        "music" to "Музика",
        "news" to "Новини",
        "outdoor" to "Природа і відпочинок",
        "relax" to "Релакс",
        "religious" to "Релігійні",
        "science" to "Наука",
        "series" to "Серіали",
        "shop" to "Магазини",
        "sports" to "Спорт",
        "travel" to "Подорожі",
        "weather" to "Погода",
        "public" to "Суспільні",
        "interactive" to "Інтерактивні",
        "undefined" to "Інше",
    )

    /** Порядок рядів на головному екрані. */
    val homeOrder = listOf(
        "news", "general", "entertainment", "movies", "series", "sports", "kids",
        "animation", "music", "documentary", "science", "education", "culture",
        "lifestyle", "cooking", "travel", "religious", "business", "undefined",
    )

    fun title(id: String): String = names[id.lowercase()] ?: id.replaceFirstChar { it.uppercase() }

    fun normalize(raw: String): String = raw.trim().lowercase().ifEmpty { "undefined" }

    val hidden = setOf("xxx")
}
