package lionstore.app.project.afm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AfmParseTest {

    // ---------- YML прайс ----------

    private val ymlFixture = """
        <?xml version="1.0" encoding="utf-8"?>
        <yml_catalog date="2026-11-18 16:13">
          <shop>
            <currencies><currency id="UAH" rate="1"/></currencies>
            <categories>
              <category id="00000986">Запчастини до мобільних телефонів та планшетів</category>
              <category parentId="00000986" id="00001024">Дисплеї</category>
              <category parentId="00001024" id="88775967">Apple</category>
              <category id="00000001">Аксесуари до мобільних телефонів</category>
            </categories>
            <offers>
              <offer available="true" id="89814266">
                <price>367.28</price>
                <currencyId>UAH</currencyId>
                <categoryId>88775967</categoryId>
                <name><![CDATA[Дисплей Tecno Spark GO 1 (KL4) чорний]]></name>
              </offer>
              <offer available="false" id="89802841">
                <price>1 099,50</price>
                <currencyId>UAH</currencyId>
                <categoryId>00001024</categoryId>
                <name><![CDATA[Дисплей iPhone 12 Pro &quot;оригінал&quot;]]></name>
              </offer>
            </offers>
          </shop>
        </yml_catalog>
    """.trimIndent()

    @Test
    fun ymlFixture_parsesOffersAndCategories() {
        val cat = parseYmlCatalog(ymlFixture, fetchedStamp = "19.11.26 10:00")
        assertEquals("2026-11-18 16:13", cat.generated)
        assertEquals(2, cat.products.size)
        assertEquals(4, cat.categories.size)

        val o1 = cat.products[0]
        assertEquals("89814266", o1.code)
        assertEquals(367.28, o1.priceUah, 0.001)
        assertTrue(o1.available)
        assertTrue(o1.name.contains("Tecno Spark GO 1"))

        val o2 = cat.products[1]
        assertEquals(1099.50, o2.priceUah, 0.01)
        assertTrue(!o2.available)
        assertTrue(o2.name.contains("\"оригінал\""))
    }

    @Test
    fun ymlFixture_categoryChainResolvesRoot() {
        val cat = parseYmlCatalog(ymlFixture, fetchedStamp = "19.11.26 10:00")
        val chain = cat.chainOf("88775967")
        assertEquals(3, chain.size)
        assertEquals("Запчастини до мобільних телефонів та планшетів", chain.first().name)
        assertEquals("Дисплеї", chain[1].name)
        assertEquals("Apple", chain.last().name)
        assertEquals("Запчастини до мобільних телефонів та планшетів", cat.rootOf("00001024")?.name)
    }

    /** Реальний прайс AFM (завантажений 2026-11-18, 3.1 МБ) — головний шлях даних. */
    @Test
    fun realPriceFile_parses() {
        val stream = AfmParseTest::class.java.getResourceAsStream("/afm/price-instock.yml")
            ?: error("тестовий ресурс /afm/price-instock.yml відсутній")
        val xml = stream.readBytes().toString(Charsets.UTF_8)
        val cat = parseYmlCatalog(xml, fetchedStamp = "19.11.26 10:00")

        assertTrue(cat.products.size > 12_000, "очікували 12k+ позицій, маємо ${cat.products.size}")
        assertTrue(cat.categories.size > 300, "очікували 300+ категорій, маємо ${cat.categories.size}")
        assertTrue(cat.generated.startsWith("2026-11"), "дата генерації: ${cat.generated}")

        val roots = cat.categories.filter { it.parentId == null }
        assertTrue(roots.any { it.name.contains("Запчастини") }, "кореневі: ${roots.map { it.name }}")
        assertTrue(roots.any { it.name.contains("Аксесуари") })

        // пошук реальної позиції (Infinix Hot 50 з голосового ТЗ)
        val hot50 = cat.products.filter { it.name.lowercase().contains("infinix hot 50") }
        assertTrue(hot50.isNotEmpty(), "має бути хоча б одна позиція Infinix Hot 50")

        // усі ціни > 0, назви непорожні
        assertTrue(cat.products.all { it.priceUah > 0.0 })
        assertTrue(cat.products.all { it.name.isNotBlank() })
    }

    // ---------- HTML-фрагмент пошуку ----------

    @Test
    fun searchFragment_parsesCards() {
        val html = """
            <div class="catalog__card" data-code="89814266">
              <meta itemprop="name" content="Дисплей Tecno Spark GO 1">
              <meta itemprop="price" content="367.28">
              <span>в наявності</span>
            </div>
            <div class="catalog__card" data-code="89802841">
              <div itemprop="name">Дисплей iPhone 12 Pro</div>
              <div class="price">1 099.50</div>
            </div>
        """.trimIndent()
        val cards = parseSearchFragment(html)
        assertEquals(2, cards.size)
        assertEquals("89814266", cards[0].code)
        assertEquals("Дисплей Tecno Spark GO 1", cards[0].name)
        assertEquals(367.28, cards[0].priceUah, 0.001)
        assertEquals("Дисплей iPhone 12 Pro", cards[1].name)
        assertEquals(1099.50, cards[1].priceUah, 0.01)
    }

    // ---------- кошик (реальна розмітка #basket-content, smoke 19.11.2026) ----------

    @Test
    fun basketHtml_parsesRealRows() {
        val html = """
            <table id="basket-content" class="pure-table">
            <tbody>
            <tr class="js-sum" data-sum="220">
              <td>89813993</td>
              <td><a href="/catalog/c00000986-zapchastini/c88779051-xiaomi/p89813993-zadnia-krishka-xiaomi-redmi-13">Задня кришка Xiaomi Redmi 13 чорна + Скло камери</a></td>
              <td class="min"> <input class="form-control w4rem js-product" data-price="220" data-code="89813993" data-iv="1" type="number" min="1" max="999" value="1"> </td>
              <td class="min js-unit-price">2.20</td>
              <td class="min js-unit-price br">101.86</td>
              <td class="min js-sum" data-currency="usd">2.20</td>
              <td class="min js-sum" data-currency="uah">101.86</td>
              <td class="min"><input data-code="89813993" type="checkbox"></td>
            </tr>
            <tr class="js-sum" data-sum="772">
              <td>89810927</td>
              <td><a href="/catalog/c00000987-shleifi/c00000988-samsung/p89810927-shleif-samsung-a155">Шлейф Samsung A155 Galaxy A15/ A156/ M156 з роз'ємом зарядки,  з мікрофоном ОРИГІНАЛ</a></td>
              <td class="min"> <input class="form-control w4rem js-product" data-price="386" data-code="89810927" data-iv="1" type="number" min="1" max="999" value="2"> </td>
              <td class="min js-unit-price">3.86</td>
              <td class="min js-unit-price br">178.71</td>
              <td class="min js-sum" data-currency="usd">7.72</td>
              <td class="min js-sum" data-currency="uah">357.42</td>
              <td class="min"><input data-code="89810927" type="checkbox"></td>
            </tr>
            </tbody></table>
        """.trimIndent()
        val items = parseBasketHtml(html)
        assertEquals(2, items.size)
        assertEquals("89813993", items[0].code)
        assertEquals(1, items[0].quantity)
        assertEquals(2.20, items[0].priceUsd ?: 0.0, 0.01)
        assertEquals(101.86, items[0].priceUah, 0.01)
        assertTrue(items[0].name.contains("Задня кришка Xiaomi Redmi 13"))
        assertEquals(2, items[1].quantity)
        assertEquals(178.71, items[1].priceUah, 0.01)
        assertTrue(items[1].name.contains("роз'ємом"))
    }

    // ---------- список замовлень (реальна розмітка order-table) ----------

    @Test
    fun ordersHtml_parsesRealRows() {
        val html = """
            <div class="order-table__body">
            <div class="row">
            <div class="datetime"><a href="/customer/orders/e46fae54e028bb2ffe0e413806fc25f0dd42380340d3b3b4f514cbed6f3bbcac">16.11.2026 14:50:41</a></div>
            <div class="usd">42.47</div>
            <div class="uah">1979.10</div>
            <div class="comment">Дозамовлення відправити</div>
            </div>
            <div class="row">
            <div class="datetime"><a href="/customer/orders/781db7a870dfd983f4458685f4b7eada2154df1e44ea45f0238b7fa2f6bc0bd3">16.11.2026 14:20:52</a></div>
            <div class="usd">305.38</div>
            <div class="uah">14230.70</div>
            <div class="comment">Резерв до 15:45</div>
            </div>
            </div>
        """.trimIndent()
        val orders = parseOrdersHtml(html)
        assertEquals(2, orders.size)
        assertEquals("e46fae54e028bb2ffe0e413806fc25f0dd42380340d3b3b4f514cbed6f3bbcac", orders[0].hash)
        assertEquals("16.11.2026 14:50:41", orders[0].date)
        assertEquals(42.47, orders[0].sumUsd ?: 0.0, 0.01)
        assertEquals(1979.10, orders[0].sumUah ?: 0.0, 0.01)
        assertEquals("781db7a870dfd983f4458685f4b7eada2154df1e44ea45f0238b7fa2f6bc0bd3", orders[1].hash)
        assertEquals(14230.70, orders[1].sumUah ?: 0.0, 0.01)
    }

    // ---------- сторінка замовлення (#order-content, реальна розмітка) ----------

    @Test
    fun orderPage_parsesRealRows() {
        val html = """
            <h1>Замовлення 16.11.2026 14:20:52</h1>
            <table id="order-content" class="pure-table">
            <tbody>
            <tr>
            <td class="min">1</td>
            <td>89797074</td>
            <td><a href="/catalog/c00000986/c00000987/c88779550-xiaomi/p89797074-shleif-xiaomi-redmi-note-10-pro-4g">Шлейф Xiaomi Redmi Note 10 Pro 4G/ Note 10 Pro Max з Touch ID блакитний Glacier Blue</a></td>
            <td class="min">1</td>
            <td class="min">2.88</td>
            <td class="min">134.20</td>
            <td class="min">2.88</td>
            <td class="min">134.20</td>
            </tr>
            <tr>
            <td class="min">3</td>
            <td>89810789</td>
            <td><a href="/catalog/c00001024-displeyi/c89802723-infinix/p89810789-displei-infinix-smart-9-x6532-chornii">Дисплей Infinix Smart 9 (X6532) чорний</a></td>
            <td class="min">2</td>
            <td class="min">7.46</td>
            <td class="min">347.63</td>
            <td class="min">14.92</td>
            <td class="min">695.26</td>
            </tr>
            </tbody>
            </table>
            <span id="total-sum-uah">2832.92</span>
        """.trimIndent()
        val order = parseOrderPageHtml(html)
        assertEquals(2, order.items.size)
        assertEquals("89797074", order.items[0].code)
        assertEquals(1, order.items[0].quantity)
        assertTrue(order.items[0].name.contains("Шлейф Xiaomi Redmi Note 10 Pro"))
        assertEquals(134.20, order.items[0].priceUah, 0.01)
        assertEquals(2.88, order.items[0].priceUsd ?: 0.0, 0.01)
        assertEquals(2, order.items[1].quantity)
        assertEquals(347.63, order.items[1].priceUah, 0.01)
        assertTrue(order.items[1].name.contains("Infinix Smart 9"))
        assertEquals(2832.92, order.sumUah ?: 0.0, 0.01)
    }

    // ---------- шапка кабінету (реальна розмітка fininfo) ----------

    @Test
    fun sessionHeader_parsesRealMarkup() {
        val html = """
            <div class="rate-balance">
            <a class="bsk" href="/customer/basket">Кошик: &nbsp;<span id="basket-quantity">2</span>&nbsp;(6.06 $ / 280.57 ₴) <span class="pw-count msg-count--hidden"></span> </a>
            <div class="info__balance-rate">
            <a class="info--balance danger" href="/customer/accounting">Ваш борг: <span>-2911.7 $</span> </a>
            <div class="info--rate">Курс: <span>46.30</span></div>
            </div>
            </div>
            <input type="hidden" name="rate" value="4630">
        """.trimIndent()
        val info = parseSessionHeader(html)
        assertEquals(46.30, info.rateUsd, 0.01)
        assertEquals(-2911.7, info.balanceUsd ?: 0.0, 0.01)
        assertEquals(2, info.cartCount)
        assertEquals(6.06, info.cartSumUsd ?: 0.0, 0.01)
        assertEquals(280.57, info.cartSumUah ?: 0.0, 0.01)
    }

    // ---------- кодування: cp1251 + латання змішаних фрагментів ----------

    @Test
    fun cp1251_decodes() {
        // «Курс» у windows-1251
        val bytes = byteArrayOf(0xCA.toByte(), 0xF3.toByte(), 0xF0.toByte(), 0xF1.toByte())
        assertEquals("Курс", decodeCp1251(bytes))
    }

    @Test
    fun mojibake_fixesUtf8ReadAsCp1251() {
        // мокібаці генеруємо з реальних байтів: UTF-8 тіло, розібране як cp1251
        fun moji(s: String): String = decodeCp1251(s.encodeToByteArray())
        assertEquals("Шлейф", fixUtf8Mojibake(moji("Шлейф")))
        assertEquals("Код", fixUtf8Mojibake(moji("Код")))
        assertEquals("Дисплей Infinix Smart 9 (X6532) чорний", fixUtf8Mojibake(moji("Дисплей Infinix Smart 9 (X6532) чорний")))
        // справжній кириличний текст не змінюється
        assertEquals("Курс", fixUtf8Mojibake("Курс"))
        assertEquals("Шлейф Samsung A155", fixUtf8Mojibake("Шлейф Samsung A155"))
        assertEquals("Задня кришка Xiaomi Redmi 13 чорна + Скло камери", fixUtf8Mojibake("Задня кришка Xiaomi Redmi 13 чорна + Скло камери"))
    }

    @Test
    fun decodeAfmBody_handlesMixedPage() {
        // оболонка сторінки кошика — windows-1251, таблиця — UTF-8 (реальний випадок,
        // фрагменти розділені ASCII-тегами, як на сайті)
        val shell = "Курс: <span>46.30</span> Кошик"
        val table = "<td>Шлейф Samsung</td>"
        val bytes = cp1251(shell) + "<table>".encodeToByteArray() + table.encodeToByteArray() + "</table>".encodeToByteArray()
        val decoded = decodeAfmBody(bytes)
        assertTrue(decoded.contains("Курс: <span>46.30</span>"), decoded)
        assertTrue(decoded.contains("<td>Шлейф Samsung</td>"), decoded)
    }

    private fun cp1251(s: String): ByteArray = ByteArray(s.length) { i ->
        cp1251ByteOf(s[i]).toByte()
    }

    private fun cp1251ByteOf(c: Char): Int = when {
        c.code < 0x80 -> c.code // ASCII-частина cp1251 тотожна ASCII (цифри, латиниця, розділові)
        else -> when (c) {
            'А' -> 0xC0; 'Б' -> 0xC1; 'В' -> 0xC2; 'Г' -> 0xC3; 'Д' -> 0xC4; 'Е' -> 0xC5
            'Ж' -> 0xC6; 'З' -> 0xC7; 'И' -> 0xC8; 'Й' -> 0xC9; 'К' -> 0xCA; 'Л' -> 0xCB
            'М' -> 0xCC; 'Н' -> 0xCD; 'О' -> 0xCE; 'П' -> 0xCF; 'Р' -> 0xD0; 'С' -> 0xD1
            'Т' -> 0xD2; 'У' -> 0xD3; 'Ф' -> 0xD4; 'Х' -> 0xD5; 'Ц' -> 0xD6; 'Ч' -> 0xD7
            'Ш' -> 0xD8; 'Щ' -> 0xD9; 'Ъ' -> 0xDA; 'Ы' -> 0xDB; 'Ь' -> 0xDC; 'Э' -> 0xDD
            'Ю' -> 0xDE; 'Я' -> 0xDF
            'а' -> 0xE0; 'б' -> 0xE1; 'в' -> 0xE2; 'г' -> 0xE3; 'д' -> 0xE4; 'е' -> 0xE5
            'ж' -> 0xE6; 'з' -> 0xE7; 'и' -> 0xE8; 'й' -> 0xE9; 'к' -> 0xEA; 'л' -> 0xEB
            'м' -> 0xEC; 'н' -> 0xED; 'о' -> 0xEE; 'п' -> 0xEF; 'р' -> 0xF0; 'с' -> 0xF1
            'т' -> 0xF2; 'у' -> 0xF3; 'ф' -> 0xF4; 'х' -> 0xF5; 'ц' -> 0xF6; 'ч' -> 0xF7
            'ш' -> 0xF8; 'щ' -> 0xF9; 'ъ' -> 0xFA; 'ы' -> 0xFB; 'ь' -> 0xFC; 'э' -> 0xFD
            'ю' -> 0xFE; 'я' -> 0xFF
            else -> 0x20
        }
    }

    // ---------- класифікація запчастини/аксесуари ----------

    @Test
    fun accessoryClassification() {
        assertTrue(isAccessoryLike("Чохол MagSafe Samsung S24", "Аксесуари до мобільних телефонів"))
        assertTrue(isAccessoryLike("Захисне скло iPhone 12 Pro", "Запчастини до мобільних телефонів та планшетів"))
        assertTrue(isAccessoryLike("USB-C кабель Baseus 1м", null))
        assertTrue(!isAccessoryLike("Дисплей iPhone 12 Pro (оригінал)", "Запчастини до мобільних телефонів та планшетів"))
        assertTrue(!isAccessoryLike("Шлейф Samsung A54 з роз'ємом зарядки", null))
    }

    // ---------- форматування ----------

    @Test
    fun moneyFormatting() {
        assertEquals("2 611 ₴", fmtUah(2611.0))
        assertEquals("$62.40", fmtUsd(62.4))
        assertEquals("$62.43 · 2 611 ₴", priceLabel(2611.0, 41.82))
        assertEquals("2 611 ₴", priceLabel(2611.0, 0.0))
        assertEquals(null, usdFromUah(2611.0, 0.0))
    }
}
