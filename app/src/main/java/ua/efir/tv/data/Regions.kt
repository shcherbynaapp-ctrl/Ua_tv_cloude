package ua.efir.tv.data

/** Області України (коди ISO 3166-2:UA, як у iptv-org: "s/UA-56"). */
data class Region(val code: String, val name: String, val keywords: List<String>)

object Regions {
    val all = listOf(
        Region("UA-30", "Київ", listOf("київ", "kyiv", "kiev")),
        Region("UA-05", "Вінницька", listOf("вінниц", "vinnyts", "vinnits")),
        Region("UA-07", "Волинська", listOf("волин", "volyn", "луцьк", "lutsk")),
        Region("UA-12", "Дніпропетровська", listOf("дніпр", "dnipr", "кривий ріг", "kryvyi")),
        Region("UA-14", "Донецька", listOf("донеч", "донецьк", "donets", "краматорськ", "kramatorsk")),
        Region("UA-18", "Житомирська", listOf("житомир", "zhytomyr")),
        Region("UA-21", "Закарпатська", listOf("закарпат", "zakarpat", "ужгород", "uzhhorod")),
        Region("UA-23", "Запорізька", listOf("запоріж", "zaporizh")),
        Region("UA-26", "Івано-Франківська", listOf("франків", "frankivsk")),
        Region("UA-32", "Київська", listOf("київщин", "kyivshchyna", "біла церква")),
        Region("UA-35", "Кіровоградська", listOf("кропивниц", "kropyvnyts", "кіровоград")),
        Region("UA-09", "Луганська", listOf("луган", "luhansk")),
        Region("UA-46", "Львівська", listOf("львів", "lviv")),
        Region("UA-48", "Миколаївська", listOf("миколаїв", "mykolaiv")),
        Region("UA-51", "Одеська", listOf("одес", "odes", "чорноморськ", "chornomorsk")),
        Region("UA-53", "Полтавська", listOf("полтав", "poltav", "кременчу")),
        Region("UA-56", "Рівненська", listOf("рівне", "rivne")),
        Region("UA-59", "Сумська", listOf("сум", "sumy")),
        Region("UA-61", "Тернопільська", listOf("тернопіл", "ternopil")),
        Region("UA-63", "Харківська", listOf("харків", "kharkiv")),
        Region("UA-65", "Херсонська", listOf("херсон", "kherson")),
        Region("UA-68", "Хмельницька", listOf("хмельниц", "khmelnyts", "поділля", "podillia")),
        Region("UA-71", "Черкаська", listOf("черкас", "cherkas")),
        Region("UA-73", "Чернівецька", listOf("чернівц", "chernivts", "буковин", "bukovyn")),
        Region("UA-74", "Чернігівська", listOf("чернігів", "chernihiv")),
        Region("UA-43", "Крим", listOf("крим", "crimea", "krym")),
    )

    fun byCode(code: String?): Region? = all.firstOrNull { it.code == code }

    /** Запасний варіант, якщо в каталозі немає даних про регіон: шукаємо назву міста в назві каналу. */
    fun guess(name: String): Set<String> {
        val n = name.lowercase()
        // "Сум" занадто коротке: перевіряємо як окреме слово.
        return all.filter { r ->
            r.keywords.any { k -> if (k.length <= 3) Regex("""(?U)\b${Regex.escape(k)}\b""").containsMatchIn(n) else n.contains(k) }
        }.map { it.code }.toSet()
    }
}
