package lionstore.app.project.afm

/**
 * Парсери відповідей AFM.
 *
 * Реальна поведінка сайту (перевірено smoke-тестом 19.11.2026 на акаунті тесту):
 *  - сторінки кабінету віддаються змішаним кодуванням: оболонка сторінки кошика —
 *    windows-1251, фрагменти таблиць — UTF-8; сторінки замовлень — чисто UTF-8,
 *    хоча meta всюди обіцяє UTF-8. Тому тіло відповіді декодується розумно:
 *    спершу строгий UTF-8, при невдачі — cp1251, потім латання подвійно-кодованих фрагментів.
 *  - кошик: таблиця #basket-content, рядки tr.js-sum, вхід input.js-product з
 *    data-code / value(кількість) / data-price (USD×100); ціни UAH у td.js-sum[data-currency=uah].
 *  - замовлення: список div.order-table__body > div.row (datetime/usd/uah/comment);
 *    сторінка замовлення — таблиця #order-content: №, код, назва, к-сть, USD/шт, UAH/шт, USD/сума, UAH/сума.
 *  - шапка кабінету: «Кошик: <span id="basket-quantity">N</span> (X $ / Y ₴)»,
 *    «Ваш борг: <span>-Z $</span>», «Курс: <span>R</span>».
 *
 * Усі розбори толерантні: повертають стільки, скільки змогли витягнути, і не падають (ТЗ 6.10).
 */

// ---------- кодування ----------

private val CP1251_HIGH = intArrayOf(
    0x0402, 0x0403, 0x201A, 0x0453, 0x201E, 0x2026, 0x2020, 0x2021,
    0x20AC, 0x2030, 0x0409, 0x2039, 0x040A, 0x040C, 0x040B, 0x040F,
    0x0452, 0x2018, 0x2019, 0x201C, 0x201D, 0x2022, 0x2013, 0x2014,
    0xFFFD, 0x2122, 0x0459, 0x203A, 0x045A, 0x045C, 0x045B, 0x045F,
    0x00A0, 0x040E, 0x045E, 0x0408, 0x00A4, 0x0490, 0x00A6, 0x00A7,
    0x0401, 0x00A9, 0x0404, 0x00AB, 0x00AC, 0x00AD, 0x00AE, 0x0407,
    0x00B0, 0x00B1, 0x0406, 0x0456, 0x0491, 0x00B5, 0x00B6, 0x00B7,
    0x0451, 0x2116, 0x0454, 0x00BB, 0x0458, 0x0405, 0x0455, 0x0457,
)

/** Декодування windows-1251 у pure-Kotlin (без платформених Charsets). */
fun decodeCp1251(bytes: ByteArray): String = CharArray(bytes.size) { i ->
    val b = bytes[i].toInt() and 0xFF
    when {
        b < 0x80 -> b.toChar()
        b < 0xC0 -> CP1251_HIGH[b - 0x80].toChar()
        else -> (0x0410 + (b - 0xC0)).toChar() // А..Я, а..я лінійно
    }
}.concatToString()

private fun cp1251Byte(c: Char): Int? {
    val code = c.code
    return when {
        code < 0x80 -> code
        code in 0x0410..0x044F -> 0xC0 + (code - 0x0410)
        else -> when (code) {
            0x0402 -> 0x80; 0x0403 -> 0x81; 0x201A -> 0x82; 0x0453 -> 0x83
            0x201E -> 0x84; 0x2026 -> 0x85; 0x2020 -> 0x86; 0x2021 -> 0x87
            0x20AC -> 0x88; 0x2030 -> 0x89; 0x0409 -> 0x8A; 0x2039 -> 0x8B
            0x040A -> 0x8C; 0x040C -> 0x8D; 0x040B -> 0x8E; 0x040F -> 0x8F
            0x0452 -> 0x90; 0x2018 -> 0x91; 0x2019 -> 0x92; 0x201C -> 0x93
            0x201D -> 0x94; 0x2022 -> 0x95; 0x2013 -> 0x96; 0x2014 -> 0x97
            0x2122 -> 0x99; 0x0459 -> 0x9A; 0x203A -> 0x9B; 0x045A -> 0x9C
            0x045C -> 0x9D; 0x045B -> 0x9E; 0x045F -> 0x9F; 0x00A0 -> 0xA0; 0x040E -> 0xA1
            0x045E -> 0xA2; 0x0408 -> 0xA3; 0x00A4 -> 0xA4; 0x0490 -> 0xA5
            0x00A6 -> 0xA6; 0x00A7 -> 0xA7; 0x0401 -> 0xA8; 0x00A9 -> 0xA9
            0x0404 -> 0xAA; 0x00AB -> 0xAB; 0x00AC -> 0xAC; 0x00AD -> 0xAD
            0x00AE -> 0xAE; 0x0407 -> 0xAF; 0x00B0 -> 0xB0; 0x00B1 -> 0xB1
            0x0406 -> 0xB2; 0x0456 -> 0xB3; 0x0491 -> 0xB4; 0x00B5 -> 0xB5
            0x00B6 -> 0xB6; 0x00B7 -> 0xB7; 0x0451 -> 0xB8; 0x2116 -> 0xB9
            0x0454 -> 0xBA; 0x00BB -> 0xBB; 0x0458 -> 0xBC; 0x0405 -> 0xBD
            0x0455 -> 0xBE; 0x0457 -> 0xBF
            else -> null
        }
    }
}

private fun isHighByteChar(c: Char): Boolean {
    val b = cp1251Byte(c) ?: return false
    return b >= 0x80
}

/**
 * Латає фрагменти, які сервер віддав у UTF-8, а клієнт розібрав як cp1251
 * («РЁР»µ№С„» → «Шлейф»). Ран = всі не-ASCII символи з cp1251-маппінгом — так
 * рани не ламаються на «л/й/ф» (їхні UTF-8-байти в cp1251 — це «»/№/„»).
 * Заміна відбувається лише коли ВЕСЬ ран конвертується у валідний UTF-8 з
 * кирилицею — справжній cp1251-текст (байти C0-FF всередині) так не конвертується.
 */
fun fixUtf8Mojibake(s: String): String {
    val sb = StringBuilder(s.length)
    var runStart = -1
    for (i in s.indices) {
        val c = s[i]
        if (isHighByteChar(c)) {
            if (runStart < 0) runStart = i
        } else {
            if (runStart >= 0) {
                sb.append(fixRun(s.substring(runStart, i)))
                runStart = -1
            }
            sb.append(c)
        }
    }
    if (runStart >= 0) sb.append(fixRun(s.substring(runStart)))
    return sb.toString()
}

private fun fixRun(run: String): String {
    if (run.length < 3) return run
    val bytes = ByteArray(run.length)
    for (i in run.indices) {
        bytes[i] = (cp1251Byte(run[i]) ?: return run).toByte()
    }
    val fixed = runCatching { bytes.decodeToString(0, bytes.size, throwOnInvalidSequence = true) }
        .getOrNull() ?: return run
    return if (fixed.any { isCyrillic(it) }) fixed else run
}

private fun isCyrillic(c: Char): Boolean =
    c.code in 0x0410..0x044F || c.code == 0x0401 || c.code == 0x0451 ||
        c.code == 0x0404 || c.code == 0x0454 || c.code == 0x0406 || c.code == 0x0456 ||
        c.code == 0x0407 || c.code == 0x0457 || c.code == 0x0490 || c.code == 0x0491

/**
 * Розумне декодування тіла відповіді AFM: спершу строгий UTF-8 (сторінки замовлень),
 * при невдачі — windows-1251 (оболонка кошика), потім латання змішаних фрагментів.
 */
fun decodeAfmBody(bytes: ByteArray): String {
    val utf8 = runCatching { bytes.decodeToString(0, bytes.size, throwOnInvalidSequence = true) }.getOrNull()
    val s = utf8 ?: decodeCp1251(bytes)
    return fixUtf8Mojibake(s)
}

// ---------- HTML-утиліти ----------

internal fun parseJsonElement(text: String): kotlinx.serialization.json.JsonElement =
    kotlinx.serialization.json.Json.parseToJsonElement(text)

private fun decodeEntities(s: String): String {
    var out = s
    if (out.contains('&')) {
        out = out.replace("&nbsp;", " ")
        out = Regex("&#(\\d+);").replace(out) { m ->
            m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
        }
        out = out.replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
        out = out.replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&")
    }
    return out
}

private fun tagAttr(tag: String, name: String): String? =
    Regex("$name\\s*=\\s*\"([^\"]*)\"").find(tag)?.groupValues?.get(1)

private fun stripTags(s: String): String = Regex("<[^>]*>").replace(s, " ").replace(Regex("\\s+"), " ").trim()

private fun toDouble(s: String?): Double? =
    s?.replace("&nbsp;", "")?.replace(" ", "")?.replace(',', '.')?.toDoubleOrNull()

// ---------- YML/XML прайс (публічний, /price-files/afm.com.ua-*.yml) ----------

/**
 * Ручний сканер YML-каталогу (Yandex Market формат): 12k+ позицій, ~10 МБ тексту.
 * Витягує дату генерації, категорії (з ієрархією) та позиції (id, price, categoryId, name).
 */
fun parseYmlCatalog(xml: String, fetchedStamp: String, etag: String? = null, lastModified: String? = null): AfmPriceCatalog {
    val generated = Regex("<yml_catalog[^>]*date=\"([^\"]+)\"").find(xml)?.groupValues?.get(1) ?: ""

    val categories = ArrayList<AfmCategory>(512)
    var idx = 0
    while (true) {
        val start = nextTagStart(xml, "category", idx)
        if (start < 0) break
        val tagEnd = xml.indexOf('>', start)
        if (tagEnd < 0) break
        val close = xml.indexOf("</category>", tagEnd)
        if (close < 0) break
        val openTag = xml.substring(start, tagEnd + 1)
        val name = decodeXml(xml.substring(tagEnd + 1, close).trim())
        val id = tagAttr(openTag, "id")
        val parentId = tagAttr(openTag, "parentId")
        if (id != null) categories.add(AfmCategory(id, name, parentId))
        idx = close + 11
    }

    val products = ArrayList<AfmProduct>(14000)
    idx = 0
    while (true) {
        val start = nextTagStart(xml, "offer", idx)
        if (start < 0) break
        val tagEnd = xml.indexOf('>', start)
        if (tagEnd < 0) break
        val close = xml.indexOf("</offer>", tagEnd)
        if (close < 0) break
        val openTag = xml.substring(start, tagEnd + 1)
        val body = xml.substring(tagEnd + 1, close)
        val code = tagAttr(openTag, "id")
        if (code != null) {
            val price = innerTag(body, "price")?.replace(" ", "")?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
            val categoryId = innerTag(body, "categoryId") ?: ""
            val name = innerTag(body, "name")?.trim().orEmpty()
            val available = tagAttr(openTag, "available")?.equals("true", ignoreCase = true) ?: true
            products.add(AfmProduct(code, decodeXml(name), price, categoryId, available))
        }
        idx = close + 8
    }

    return AfmPriceCatalog(generated, fetchedStamp, etag, lastModified, categories, products)
}

/**
 * Пошук відкриваючого тега з точним збігом меж: «<offer» не має ловити «<offers»,
 * «<category» — не ловити «<categories» / «<categoryId».
 */
private fun nextTagStart(xml: String, tag: String, from: Int): Int {
    var i = from
    while (true) {
        val p = xml.indexOf("<$tag", i)
        if (p < 0) return -1
        val next = xml.getOrNull(p + 1 + tag.length)
        if (next == null || next.isWhitespace() || next == '>' || next == '/') return p
        i = p + 1
    }
}

private fun innerTag(body: String, tag: String): String? {
    val open = "<$tag>"
    val s = body.indexOf(open)
    if (s < 0) return null
    val closeTag = "</$tag>"
    val e = body.indexOf(closeTag, s)
    if (e < 0) return null
    val raw = body.substring(s + open.length, e)
    val cdta = "<![CDATA["
    if (raw.startsWith(cdta)) {
        val end = raw.indexOf("]]>", cdta.length)
        return if (end >= 0) raw.substring(cdta.length, end) else raw.removePrefix(cdta)
    }
    return raw
}

private fun decodeXml(s: String): String = s
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")

// ---------- шапка кабінету (курс, борг/баланс, кошик) ----------

/**
 * Реальна розмітка шапки:
 * `Кошик: <span id="basket-quantity">2</span> (6.06 $ / 280.57 ₴)`
 * `Ваш борг: <span>-2911.7 $</span>` · `Курс: <span>46.30</span>`
 */
fun parseSessionHeader(html: String): AfmSessionInfo {
    val flat = html.replace("&nbsp;", " ")

    val rate = Regex("Курс\\s*:\\s*<span[^>]*>\\s*([\\d.,]+)").find(flat)?.groupValues?.get(1)?.let { toDouble(it) }
        ?: Regex("name=\"rate\"\\s+value=\"(\\d+)\"").find(flat)?.groupValues?.get(1)
            ?.toIntOrNull()?.let { if (it > 0) it / 100.0 else null }

    val balance = Regex("(?:Ваш борг|Ваш баланс|Баланс)\\s*:\\s*<span[^>]*>\\s*(-?[\\d\\s.,]+)\\s*\\$").find(flat)
        ?.groupValues?.get(1)?.let { toDouble(it) }

    val cartCount = Regex("basket-quantity\\s*\">\\s*(\\d+)").find(flat)?.groupValues?.get(1)?.toIntOrNull()

    val cartSums = Regex("\\(\\s*(-?[\\d.]+)\\s*\\$\\s*/\\s*(-?[\\d\\s.,]+)").find(flat)?.groupValues

    return AfmSessionInfo(
        rateUsd = rate ?: 0.0,
        balanceUsd = balance,
        cartCount = cartCount ?: 0,
        online = 0,
        cartSumUsd = cartSums?.get(1)?.toDoubleOrNull(),
        cartSumUah = cartSums?.get(2)?.let { toDouble(it) },
    )
}

/** Відповідь /notifications — ознака живої сесії. */
fun parseNotificationsText(text: String): AfmSessionInfo? = try {
    val el = parseJsonElement(text)
    AfmSessionInfo(
        online = el.getInt("online") ?: 0,
        cartCount = el.getInt("product_count") ?: 0,
    )
} catch (_: Exception) {
    null
}

// ---------- кошик (таблиця #basket-content) ----------

/**
 * Реальний рядок кошика:
 * `<tr class="js-sum" data-sum="220"> … <td>89813993</td>
 *  <td><a href="/catalog/...">Назва</a></td>
 *  <input class="form-control w4rem js-product" data-price="220" data-code="89813993" … value="1">
 *  <td class="min js-unit-price">2.20</td> <td class="min js-unit-price br">101.86</td>
 *  <td class="min js-sum" data-currency="usd">2.20</td> <td class="min js-sum" data-currency="uah">101.86</td>`
 */
fun parseBasketHtml(html: String): List<AfmCartItem> {
    val items = ArrayList<AfmCartItem>(32)
    var idx = 0
    while (true) {
        val start = html.indexOf("<tr", idx)
        if (start < 0) break
        val end = html.indexOf("</tr>", start)
        if (end < 0) break
        val row = html.substring(start, end)
        idx = end + 5
        if (!row.contains("js-product")) continue

        val inputRe = Regex("<input[^>]*class=\"[^\"]*js-product[^\"]*\"[^>]*>")
        val input = inputRe.find(row)?.value ?: continue
        val code = tagAttr(input, "data-code") ?: continue
        val qty = tagAttr(input, "value")?.toIntOrNull() ?: 1
        val usd = (tagAttr(input, "data-price")?.toDoubleOrNull() ?: 0.0) / 100.0

        val name = Regex("<a[^>]*href=\"[^\"]*p$code[^\"]*\"[^>]*>([^<]+)</a>").find(row)?.groupValues?.get(1)
            ?: Regex("<a[^>]*href=\"/catalog/[^\"]*\"[^>]*>([^<]{10,})</a>").find(row)?.groupValues?.get(1)
            ?: ""

        val uah = Regex("js-unit-price[^>]*br\"?[^>]*>\\s*([\\d.,]+)").find(row)?.groupValues?.get(1)?.let { toDouble(it) }
            ?: usd * 100.0 * 4.63 // fallback за старим курсом, буде перераховано за курсом шапки

        items.add(AfmCartItem(code, decodeEntities(fixUtf8Mojibake(name)).trim(), qty, uah, usd))
    }
    return items
}

// ---------- список замовлень ----------

/**
 * Реальний рядок: `<div class="row">
 *  <div class="datetime"><a href="/customer/orders/{hash}">16.11.2026 14:50:41</a></div>
 *  <div class="usd">42.47</div><div class="uah">1979.10</div><div class="comment">…</div></div>`
 */
fun parseOrdersHtml(html: String): List<AfmOrderSummary> {
    val out = LinkedHashMap<String, AfmOrderSummary>()
    val rowRe = Regex(
        "href\\s*=\\s*\"/customer/orders/([0-9a-fA-F]+)\\b\"?[^>]*>([^<]+)</a>\\s*</div>\\s*" +
            "<div[^>]*class=\"[^\"]*usd[^\"]*\"[^>]*>\\s*(-?[\\d.,]+)\\s*</div>\\s*" +
            "<div[^>]*class=\"[^\"]*uah[^\"]*\"[^>]*>\\s*(-?[\\d.,]+)\\s*</div>\\s*" +
            "(?:<div[^>]*class=\"[^\"]*comment[^\"]*\"[^>]*>\\s*([^<]*)\\s*</div>)?"
    )
    var idx = 0
    while (true) {
        val m = rowRe.find(html, idx) ?: break
        idx = m.range.last + 1
        val (hash, date, usd, uah, comment) = m.destructured
        out.putIfAbsent(
            hash,
            AfmOrderSummary(
                hash = hash, date = date.trim(),
                sumUah = toDouble(uah), sumUsd = toDouble(usd),
            ),
        )
        comment // коментар у списку поки не показуємо
    }
    // fallback: хоча б хеші, якщо розмітка змінилась
    if (out.isEmpty()) {
        val re = Regex("href\\s*=\\s*\"/customer/orders/([0-9a-fA-F]+)\"")
        var i = 0
        while (true) {
            val m = re.find(html, i) ?: break
            i = m.range.last + 1
            out.putIfAbsent(m.groupValues[1], AfmOrderSummary(hash = m.groupValues[1]))
        }
    }
    return out.values.toList()
}

// ---------- сторінка замовлення (#order-content) ----------

/**
 * Реальний рядок: `<tr><td class="min">1</td><td>89797074</td>
 *  <td><a href="/catalog/...">Назва</a></td><td class="min">1</td>
 *  <td class="min">2.88</td><td class="min">134.20</td>
 *  <td class="min">2.88</td><td class="min">134.20</td></tr>`
 */
fun parseOrderPageHtml(html: String): AfmOrder {
    val blockStart = html.indexOf("order-content")
    val block = if (blockStart >= 0) {
        val end = html.indexOf("</table>", blockStart).let { if (it < 0) html.length else it + 8 }
        html.substring(blockStart, end)
    } else html

    val items = ArrayList<AfmOrderItem>(16)
    var idx = 0
    while (true) {
        val start = block.indexOf("<tr", idx)
        if (start < 0) break
        val end = block.indexOf("</tr>", start)
        if (end < 0) break
        val row = block.substring(start, end)
        idx = end + 5

        val cells = Regex("<td[^>]*>(.*?)</td>", RegexOption.DOT_MATCHES_ALL).findAll(row).map { it.groupValues[1] }.toList()
        // [№, код, назва, к-сть, USD/шт, UAH/шт, USD/сума, UAH/сума]
        if (cells.size >= 6) {
            val code = stripTags(cells.getOrNull(1) ?: "")
            if (code.matches(Regex("\\d{6,}"))) {
                val name = stripTags(cells.getOrNull(2) ?: "")
                val qty = stripTags(cells.getOrNull(3) ?: "").toIntOrNull() ?: 1
                val usdUnit = toDouble(stripTags(cells.getOrNull(4) ?: "")) ?: 0.0
                val uahUnit = toDouble(stripTags(cells.getOrNull(5) ?: "")) ?: 0.0
                if (name.isNotBlank()) {
                    items.add(AfmOrderItem(code, decodeEntities(name), qty, uahUnit, usdUnit))
                }
            }
        }
    }

    val date = Regex("(\\d{2}\\.\\d{2}\\.\\d{4})\\s*(\\d{2}:\\d{2}(?::\\d{2})?)?").find(html)?.let {
        it.groupValues[1] + (it.groupValues[2].takeIf { t -> t.isNotEmpty() }?.let { t -> " $t" } ?: "")
    } ?: ""
    val sumUah = Regex("id=\"total-sum-uah\"\\s*>\\s*(-?[\\d.,]+)").find(html)?.groupValues?.get(1)?.let { toDouble(it) }
        ?: Regex("(-?[\\d\\s]{1,12}[.,]\\d{2})\\s*(?:₴|грн|UAH)").find(html)?.groupValues?.get(1)?.let { toDouble(it) }
    val hash = Regex("/customer/orders/([0-9a-fA-F]+)").find(html)?.groupValues?.get(1) ?: ""
    return AfmOrder(hash = hash, date = date, sumUah = sumUah, items = items)
}

// ---------- HTML-фрагмент живого пошуку ----------

data class SearchCard(val code: String, val name: String, val priceUah: Double, val available: Boolean)

/**
 * Картки каталогу з фрагмента: `itemprop="sku"`, `itemprop="price"`, `itemprop="name"`,
 * `data-code`. Толерантно до зміни розмітки — без коду картка пропускається.
 */
fun parseSearchFragment(html: String): List<SearchCard> {
    val cards = ArrayList<SearchCard>()
    var idx = 0
    while (true) {
        val start = html.indexOf("data-code=", idx)
        if (start < 0) break
        val code = Regex("data-code\\s*=\\s*\"([^\"]+)\"").find(html, start)?.groupValues?.get(1)
        val next = html.indexOf("data-code=", start + 10).let { if (it < 0) html.length else it }
        if (code != null) {
            val chunk = html.substring(start, next)
            val name = Regex("itemprop\\s*=\\s*\"name\"[^>]*content\\s*=\\s*\"([^\"]*)\"").find(chunk)?.groupValues?.get(1)
                ?: Regex("itemprop\\s*=\\s*\"name\"[^>]*>\\s*([^<]+)").find(chunk)?.groupValues?.get(1)
            val price = Regex("itemprop\\s*=\\s*\"price\"[^>]*content\\s*=\\s*\"?([\\d.,]+)").find(chunk)?.groupValues?.get(1)
                ?: Regex("class\\s*=\\s*\"[^\"]*price[^\"]*\"[^>]*>\\s*([\\d.,\\s]+)").find(chunk)?.groupValues?.get(1)
            val available = !chunk.contains("немає в наявності", ignoreCase = true) &&
                !chunk.contains("нет в наличии", ignoreCase = true) &&
                !chunk.contains("out-of-stock", ignoreCase = true)
            if (name != null) {
                cards.add(
                    SearchCard(
                        code, decodeEntities(name.trim()),
                        price?.replace(" ", "")?.replace(',', '.')?.toDoubleOrNull() ?: 0.0,
                        available,
                    )
                )
            }
        }
        idx = next
    }
    return cards
}

// ---------- модуль браку (резерв, ТЗ 6.7 — не використовується в UI) ----------

data class DefectiveRow(val code: String, val name: String, val quantity: Int, val priceUsd: Double? = null)

fun parseDefectiveLatest(html: String): List<DefectiveRow> {
    val rows = ArrayList<DefectiveRow>()
    var idx = 0
    while (true) {
        val start = html.indexOf("data-code=", idx)
        if (start < 0) break
        val code = Regex("data-code\\s*=\\s*\"([^\"]+)\"").find(html, start)?.groupValues?.get(1)
        val next = html.indexOf("data-code=", start + 10).let { if (it < 0) html.length else it }
        if (code != null) {
            val chunk = html.substring(start, next)
            val name = chunk.jsClassText("js-title")
                ?: Regex("class\\s*=\\s*\"[^\"]*title[^\"]*\"[^>]*>\\s*([^<]{10,})").find(chunk)?.groupValues?.get(1)?.trim()
            val qty = Regex("data-quantity\\s*=\\s*\"?(\\d+)").find(chunk)?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val price = chunk.jsClassText("js-price")?.let { toDouble(it) }
            if (name != null) rows.add(DefectiveRow(code, decodeEntities(name), qty, price))
        }
        idx = next
    }
    return rows
}

private fun String.jsClassText(cls: String): String? =
    Regex("class\\s*=\\s*\"[^\"]*\\b$cls\\b[^\"]*\"[^>]*>\\s*([^<]+)").find(this)?.groupValues?.get(1)?.trim()
