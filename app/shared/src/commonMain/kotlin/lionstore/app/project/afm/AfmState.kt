package lionstore.app.project.afm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.datetime.toInstant
import lionstore.app.project.ui.nowStamp

/**
 * Стан AFM-оболонки: сесія, кошик-дзеркало, замовлення, прайс.
 *
 * Два режими:
 *  - РОБОЧИЙ: реальний акаунт afm.com.ua; замовлення/повернення — реальні дії.
 *  - ДЕМО: публічний прайс AFM завантажується по-справжньому, а сесія/кошик/
 *    замовлення — локальні, акаунт не чіпається (безпечний тест усіх функцій).
 */
object AfmState {
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Будь-який збій AFM (нема мережі, змінилась сторінка, нема дозволу) не має
     * вбивати застосунок — ТЗ 6.10: деградація до кешу + повідомлення користувачу.
     */
    private val guard = CoroutineExceptionHandler { _, e ->
        error = "AFM: ${e.message ?: e::class.simpleName}"
        priceLoading = false
        busy = null
    }

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + guard)

    // ---------- сесія ----------
    var demo by mutableStateOf(false); private set
    var loggedIn by mutableStateOf(false); private set
    var loginName by mutableStateOf(""); private set
    var rateUsd by mutableStateOf(0.0); private set
    var balanceUsd by mutableStateOf<Double?>(null); private set
    var online by mutableStateOf(0); private set
    var busy by mutableStateOf<String?>(null); private set
    var toast by mutableStateOf<String?>(null); private set
    var error by mutableStateOf<String?>(null); private set

    val networkAvailable: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { createAfmHttpClient() != null }

    // ---------- кошик ----------
    val cart = mutableStateListOf<AfmCartItem>()
    var cartServerCount by mutableStateOf(0); private set
    var cartServerSumUsd by mutableStateOf<Double?>(null); private set
    var cartServerSumUah by mutableStateOf<Double?>(null); private set
    var lastCartSync by mutableStateOf<String?>(null); private set

    // ---------- замовлення ----------
    val orderSummaries = mutableStateListOf<AfmOrderSummary>()
    val ordersCache = mutableStateMapOf<String, AfmOrder>()
    var lastOrdersSync by mutableStateOf<String?>(null); private set

    // ---------- прайс ----------
    var catalog by mutableStateOf<AfmPriceCatalog?>(null); private set
    var priceLoading by mutableStateOf(false); private set
    var lastPriceSync by mutableStateOf<String?>(null); private set

    private var client: AfmClient? = null
    private var savedLogin: String? = null
    private var savedPassword: String? = null
    private var initialized = false

    // ---------- персистентність ----------

    @Serializable
    private data class SessionFile(
        val demo: Boolean = false,
        val login: String? = null,
        val password: String? = null,
        val cookies: String? = null,
        val savedStamp: String = "",
    )

    @Serializable
    private data class CartFile(val items: List<AfmCartItem>)

    @Serializable
    private data class OrdersFile(val summaries: List<AfmOrderSummary>, val details: List<AfmOrder> = emptyList())

    fun persistSession() {
        val f = if (demo) SessionFile(demo = true, savedStamp = nowStamp())
        else SessionFile(login = savedLogin, password = savedPassword, cookies = client?.savedCookies(), savedStamp = nowStamp())
        AfmFiles.write("session.json", runCatching { json.encodeToString(f) }.getOrDefault(""))
    }

    private fun persistCart() {
        AfmFiles.write("cart.json", runCatching { json.encodeToString(CartFile(cart.toList())) }.getOrDefault(""))
    }

    private fun persistOrders() {
        val f = OrdersFile(orderSummaries.toList(), ordersCache.values.toList())
        AfmFiles.write("orders.json", runCatching { json.encodeToString(f) }.getOrDefault(""))
    }

    private fun persistCatalog(c: AfmPriceCatalog) {
        AfmFiles.write("catalog.json", runCatching { json.encodeToString(c) }.getOrDefault(""))
    }

    // ---------- ініціалізація ----------

    fun init() {
        if (initialized) return
        initialized = true
        PartsState.init()
        InventoryState.init()
        CatalogState.init()
        ReceiptState.init()

        // відновити прайс (кеш може бути великий — у фоні)
        scope.launch {
            val cached = AfmFiles.read("catalog.json")?.let {
                runCatching { json.decodeFromString<AfmPriceCatalog>(it) }.getOrNull()
            }
            if (cached != null && catalog == null) {
                catalog = cached
                lastPriceSync = cached.fetchedStamp
            } else {
                loadPrice()
            }
            if (cached != null && catalog != null && isPriceStale()) loadPrice()
        }

        val sess = AfmFiles.read("session.json")?.let {
            runCatching { json.decodeFromString<SessionFile>(it) }.getOrNull()
        }
        // кошик/замовлення з минулої сесії — видно одразу, оновляться після синку
        scope.launch {
            AfmFiles.read("cart.json")?.let {
                runCatching { json.decodeFromString<CartFile>(it) }.getOrNull()
            }?.let { if (cart.isEmpty() && it.items.isNotEmpty()) cart.addAll(it.items) }
            AfmFiles.read("orders.json")?.let {
                runCatching { json.decodeFromString<OrdersFile>(it) }.getOrNull()
            }?.let {
                if (orderSummaries.isEmpty()) orderSummaries.addAll(it.summaries)
                it.details.forEach { o -> ordersCache[o.hash] = o }
            }
        }

        when {
            sess == null -> Unit
            sess.demo -> enterDemo(persist = false)
            sess.login != null && sess.password != null -> {
                savedLogin = sess.login
                savedPassword = sess.password
                ensureClient()
                sess.cookies?.let { client?.restoreCookies(it) }
                // прозорий re-login при старті (ТЗ 6.10)
                doLogin(sess.login, sess.password, remember = true)
            }
        }
    }

    private fun isPriceStale(): Boolean {
        val c = catalog ?: return true
        val fetched = parseStampMillis(c.fetchedStamp) ?: return true
        return fetched < ClockNow() - 60 * 60 * 1000L // година (ТЗ 6.5)
    }

    private fun ClockNow(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()

    private fun parseStampMillis(stamp: String): Long? {
        // «19.11.26 14:32» → millis
        val parts = stamp.trim().split(" ")
        val d = parts.getOrNull(0)?.split(".") ?: return null
        if (d.size != 3) return null
        val day = d[0].toIntOrNull() ?: return null
        val month = d[1].toIntOrNull() ?: return null
        val year = 2000 + (d[2].toIntOrNull() ?: return null)
        val hm = parts.getOrNull(1)?.split(":")
        val hour = hm?.getOrNull(0)?.toIntOrNull() ?: 0
        val min = hm?.getOrNull(1)?.toIntOrNull() ?: 0
        return runCatching {
            kotlinx.datetime.LocalDateTime(
                kotlinx.datetime.LocalDate(year, month, day),
                kotlinx.datetime.LocalTime(hour, min),
            ).toInstant(kotlinx.datetime.TimeZone.currentSystemDefault()).toEpochMilliseconds()
        }.getOrNull()
    }

    private fun ensureClient(): Boolean {
        if (client != null) return true
        val http: HttpClient = createAfmHttpClient() ?: run {
            error = "AFM недоступний на цій платформі (веб-версія обмежена CORS)"
            return false
        }
        client = AfmClient(http)
        return true
    }

    // ---------- вхід / демо / вихід ----------

    fun login(user: String, pass: String) = scope.launch {
        doLogin(user, pass, remember = true)
    }

    private fun doLogin(user: String, pass: String, remember: Boolean) = scope.launch {
        if (!ensureClient()) return@launch
        busy = "login"; error = null
        val r = client!!.login(user, pass)
        when (r) {
            is AfmResult.Ok -> {
                demo = false; loggedIn = true
                loginName = user
                if (remember) {
                    savedLogin = user; savedPassword = pass
                }
                persistSession()
                syncAll()
            }
            is AfmResult.Err -> error = r.message
        }
        busy = null
    }

    /** Демо-режим: реальний прайс + локальні кошик/замовлення. Акаунт AFM не чіпається. */
    fun enterDemo(persist: Boolean = true) {
        demo = true
        loggedIn = true
        loginName = "демо-акаунт"
        rateUsd = 41.82
        balanceUsd = 12450.0
        online = 42
        error = null
        seedDemoCart()
        seedDemoOrders()
        if (persist) persistSession()
        if (catalog == null) loadPrice()
        toast = "Демо-режим: прайс реальний, замовлення — локальні"
    }

    fun logout() {
        demo = false
        loggedIn = false
        loginName = ""
        savedLogin = null
        savedPassword = null
        rateUsd = 0.0
        balanceUsd = null
        cart.clear()
        orderSummaries.clear()
        ordersCache.clear()
        client = null
        AfmFiles.delete("session.json")
        AfmFiles.delete("cart.json")
        AfmFiles.delete("orders.json")
    }

    // ---------- синхронізація ----------

    fun syncAll() {
        refreshSession()
        refreshCart()
        refreshOrders()
        loadPrice()
    }

    fun refreshSession() = scope.launch {
        if (demo) return@launch
        if (!ensureClient()) return@launch
        val r = client!!.notifications()
        if (r is AfmResult.Err && r.authFailed) {
            transparentRelogin()
            return@launch
        }
        val h = client!!.sessionHeader()
        if (h is AfmResult.Ok) {
            if (h.value.rateUsd > 0) rateUsd = h.value.rateUsd
            balanceUsd = h.value.balanceUsd
            cartServerCount = h.value.cartCount
            cartServerSumUsd = h.value.cartSumUsd
            cartServerSumUah = h.value.cartSumUah
        }
        (r as? AfmResult.Ok)?.let { online = it.value.online }
    }

    /** Кошик — дзеркало спільного акаунта: що додали через сайт, з'явиться тут (ТЗ 6.4). */
    fun refreshCart() = scope.launch {
        if (demo) {
            lastCartSync = nowStamp()
            return@launch
        }
        if (!ensureClient()) return@launch
        busy = "cart"
        val r = client!!.basketItems()
        when (r) {
            is AfmResult.Ok -> {
                if (r.value.isNotEmpty()) {
                    cart.clear()
                    cart.addAll(r.value)
                }
                lastCartSync = nowStamp()
            }
            is AfmResult.Err -> {
                if (r.authFailed) transparentRelogin() else error = "Кошик: ${r.message}"
            }
        }
        busy = null
    }

    fun refreshOrders() = scope.launch {
        if (demo) {
            lastOrdersSync = nowStamp()
            return@launch
        }
        if (!ensureClient()) return@launch
        busy = "orders"
        val r = client!!.orders()
        when (r) {
            is AfmResult.Ok -> {
                orderSummaries.clear()
                orderSummaries.addAll(r.value)
                lastOrdersSync = nowStamp()
                persistOrders()
            }
            is AfmResult.Err -> {
                if (r.authFailed) transparentRelogin() else error = "Замовлення: ${r.message}"
            }
        }
        busy = null
    }

    /** Завантаження деталей замовлення (для прийому поставки). */
    fun loadOrder(hash: String, onReady: (AfmOrder?) -> Unit = {}) = scope.launch {
        ordersCache[hash]?.let { onReady(it); return@launch }
        if (demo) { onReady(null); return@launch }
        if (!ensureClient()) { onReady(null); return@launch }
        val r = client!!.order(hash)
        when (r) {
            is AfmResult.Ok -> {
                ordersCache[r.value.hash] = r.value
                persistOrders()
                onReady(r.value)
            }
            is AfmResult.Err -> {
                error = "Замовлення $hash: ${r.message}"
                onReady(null)
            }
        }
    }

    private var reloginBusy = false

    private fun transparentRelogin() {
        if (reloginBusy) return
        val l = savedLogin ?: return
        val p = savedPassword ?: return
        reloginBusy = true
        scope.launch {
            try {
                val r = client?.login(l, p)
                if (r is AfmResult.Ok) {
                    persistSession()
                    toast = "Сесію AFM відновлено"
                    syncAll()
                } else {
                    loggedIn = false
                    error = "Сесія завершилась — увійдіть знову"
                }
            } finally {
                reloginBusy = false
            }
        }
    }

    // ---------- прайс ----------

    fun loadPrice(force: Boolean = false) {
        if (!force && catalog != null && !isPriceStale()) return
        if (priceLoading) return
        scope.launch {
            priceLoading = true
            if (!ensureClient()) {
                priceLoading = false
                return@launch
            }
            val cat = catalog
            val r = client!!.priceFile(AfmClient.PriceKind.INSTOCK, cat?.etag, cat?.lastModified)
            when (r) {
                is AfmResult.Ok -> {
                    if (r.value == null) {
                        // 304 — кеш ще валідний
                        lastPriceSync = nowStamp()
                        persistCatalog(catalog!!)
                    } else {
                        val parsed = runCatching {
                            parseYmlCatalog(
                                r.value.body,
                                fetchedStamp = nowStamp(),
                                etag = r.value.etag,
                                lastModified = r.value.lastModified,
                            )
                        }.getOrNull()
                        if (parsed != null && parsed.products.isNotEmpty()) {
                            catalog = parsed
                            lastPriceSync = nowStamp()
                            persistCatalog(parsed)
                        } else {
                            error = "Прайс AFM не розібрано — працюємо з кешем"
                        }
                    }
                }
                is AfmResult.Err -> error = "Прайс недоступний (${r.message}) — працюємо з кешем"
            }
            priceLoading = false
        }
    }

    // ---------- кошик: дії ----------

    fun priceOf(code: String): Double? = catalog?.products?.firstOrNull { it.code == code }?.priceUah

    /** Коренева категорія позиції прайса за кодом («Запчастини…» / «Аксесуари…»). */
    fun rootNameOf(code: String): String? {
        val cat = catalog ?: return null
        val p = cat.products.firstOrNull { it.code == code } ?: return null
        return cat.rootOf(p.categoryId)?.name
    }

    /** Шлях категорії позиції за кодом («Запчастини → Дисплеї → Apple»). */
    fun categoryPathOf(code: String): String? {
        val cat = catalog ?: return null
        val p = cat.products.firstOrNull { it.code == code } ?: return null
        return cat.categoryPath(p.categoryId)
    }

    val cartSumUah: Double
        get() = cart.sumOf {
            val price = if (it.priceUah > 0) it.priceUah else (priceOf(it.code) ?: 0.0)
            price * it.quantity
        }

    val cartSumUsd: Double? get() = usdFromUah(cartSumUah, rateUsd)

    /** До безкоштовної доставки (поріг $100) — null якщо вже безкоштовна. */
    val freeDeliveryLeftUsd: Double?
        get() {
            val usd = cartSumUsd ?: return null
            return if (usd >= AFM_FREE_DELIVERY_USD) null else AFM_FREE_DELIVERY_USD - usd
        }

    fun addToCart(p: AfmProduct, qty: Int = 1) {
        if (qty <= 0) return
        if (demo) {
            mergeCart(p.code, p.name, qty, p.priceUah)
            persistCart()
            lastCartSync = nowStamp()
            toast = "Додано в кошик (демо)"
            return
        }
        scope.launch {
            if (!ensureClient()) return@launch
            busy = "cart"
            val r = client!!.addToBasket(p.code, qty)
            when (r) {
                is AfmResult.Ok -> {
                    mergeCart(p.code, p.name, qty, p.priceUah)
                    cartServerCount = r.value
                    lastCartSync = nowStamp()
                    persistCart()
                    toast = "Додано в кошик AFM"
                }
                is AfmResult.Err -> if (r.authFailed) transparentRelogin() else error = "Кошик: ${r.message}"
            }
            busy = null
        }
    }

    private fun mergeCart(code: String, name: String, qty: Int, priceUah: Double) {
        val idx = cart.indexOfFirst { it.code == code }
        if (idx >= 0) {
            val item = cart[idx]
            val price = if (priceUah > 0) priceUah else item.priceUah
            cart[idx] = item.copy(quantity = item.quantity + qty, priceUah = price)
        } else {
            cart.add(AfmCartItem(code, name, qty, priceUah))
        }
    }

    /** Зміна кількості в кошику (stepper). */
    fun setCartQty(code: String, qty: Int) {
        val idx = cart.indexOfFirst { it.code == code }
        if (idx < 0) return
        if (qty <= 0) {
            removeFromCart(code)
            return
        }
        val item = cart[idx]
        cart[idx] = item.copy(quantity = qty)
        persistCart()
        if (demo) {
            lastCartSync = nowStamp()
            return
        }
        scope.launch {
            if (!ensureClient()) return@launch
            val r = client!!.saveBasket(listOf(AfmCartItem(code, item.name, qty)))
            if (r is AfmResult.Err) {
                if (r.authFailed) transparentRelogin() else error = "Кошик: ${r.message}"
            } else lastCartSync = nowStamp()
        }
    }

    fun removeFromCart(code: String) {
        cart.removeAll { it.code == code }
        persistCart()
        if (demo) {
            lastCartSync = nowStamp()
            return
        }
        scope.launch {
            if (!ensureClient()) return@launch
            val r = client!!.deleteBasket(listOf(code))
            if (r is AfmResult.Err && !r.authFailed) error = "Кошик: ${r.message}"
            else lastCartSync = nowStamp()
        }
    }

    /**
     * Підтвердити кошик і відправити замовлення (ТЗ 6.4).
     * У робочому режимі — РЕАЛЬНЕ замовлення з акаунта AFM.
     */
    fun placeOrder(comment: String) {
        if (cart.isEmpty()) return
        if (demo) {
            val num = 100500 + orderSummaries.size + 1
            val items = cart.map { AfmOrderItem(it.code, it.name, it.quantity, it.priceUah) }
            val order = AfmOrder(
                hash = "demo$num", num = "№$num", date = nowStamp(),
                comment = comment, sumUah = cartSumUah,
                items = items,
            )
            orderSummaries.add(0, AfmOrderSummary(order.hash, order.num, order.date, order.sumUah))
            ordersCache[order.hash] = order
            cart.clear()
            persistCart(); persistOrders()
            lastCartSync = nowStamp()
            toast = "Замовлення сформовано (демо) — $num"
            return
        }
        scope.launch {
            if (!ensureClient()) return@launch
            busy = "order"
            val r = client!!.placeOrder(comment, cart.toList())
            when (r) {
                is AfmResult.Ok -> {
                    cart.clear()
                    persistCart()
                    lastCartSync = nowStamp()
                    toast = "Замовлення відправлено на AFM"
                    refreshOrders()
                    refreshCart()
                }
                is AfmResult.Err -> if (r.authFailed) transparentRelogin() else error = "Замовлення: ${r.message}"
            }
            busy = null
        }
    }

    // ---------- пошук ----------

    /**
     * Живий пошук по сайту AFM — головний шлях: прайси AFM не містять частини товарів
     * (напр. Apple-позицій немає в YML-вивантаженні), а пошук сайту знаходить усе.
     * Працює до 10 сторінок (~350 позицій); офлайн/демо — автоматичний фолбек на кеш прайса.
     */
    val liveResults = mutableStateListOf<AfmProduct>()
    var liveSearchBusy by mutableStateOf(false); private set
    var liveSearchFailed by mutableStateOf(false); private set
    var liveSearchQuery by mutableStateOf(""); private set

    /** Запустити живий пошук; результат у [liveResults], збій → [liveSearchFailed] (UI покаже кеш). */
    fun searchLive(query: String) {
        val q = query.trim()
        liveResults.clear()
        liveSearchFailed = false
        if (q.isEmpty()) return
        if (demo || !loggedIn || !networkAvailable) {
            liveSearchQuery = ""
            return
        }
        liveSearchQuery = q
        liveSearchBusy = true
        scope.launch {
            val acc = ArrayList<AfmProduct>(64)
            try {
                for (page in 1..10) {
                    val r = client!!.search(q, page)
                    when (r) {
                        is AfmResult.Err -> {
                            if (r.authFailed) transparentRelogin() else error = "Пошук AFM: ${r.message}"
                            break
                        }
                        is AfmResult.Ok -> {
                            acc.addAll(r.value.cards.map { AfmProduct(it.code, it.name, it.priceUah, available = it.available) })
                            if (!r.value.haveMore || r.value.cards.isEmpty()) break
                        }
                    }
                }
            } finally {
                if (liveSearchQuery == q) {
                    liveResults.addAll(acc)
                    liveSearchFailed = acc.isEmpty()
                    liveSearchBusy = false
                }
            }
        }
    }

    /** Скинути живий пошук (порожній запит, зміна категорії). */
    fun clearLiveSearch() {
        liveSearchQuery = ""
        liveSearchBusy = false
        liveSearchFailed = false
        liveResults.clear()
    }

    /** Локальний пошук по кешованому прайсу (фолбек офлайн/демо): усі слова запиту мають бути в назві. */
    fun searchCatalog(query: String, categoryId: String? = null): List<AfmProduct> {
        val cat = catalog ?: return emptyList()
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() && categoryId == null) return emptyList()
        val seq = cat.products.asSequence()
            .filter { p ->
                if (categoryId != null) cat.inCategory(categoryId, p.categoryId) else true
            }
            .filter { p ->
                val name = p.name.lowercase()
                words.all { name.contains(it) }
            }
        return seq.toList()
    }

    /** Кореневі категорії прайса (Запчастини / Аксесуари / …). */
    fun rootCategories(): List<AfmCategory> =
        catalog?.categories?.filter { it.parentId == null }.orEmpty()

    /** Розділи другого рівня (Дисплеї, АКБ, …) під коренем. */
    fun subCategories(rootId: String?): List<AfmCategory> {
        if (rootId == null) return emptyList()
        val cat = catalog ?: return emptyList()
        return cat.categories.filter { it.parentId == rootId }
            .sortedBy { it.name }
    }

    // ---------- toast ----------

    fun clearToast() { toast = null }

    fun clearError() { error = null }

    fun showToast(msg: String) {
        toast = msg
        scope.launch {
            delay(4000)
            if (toast == msg) toast = null
        }
    }

    // ---------- демо-сід ----------

    private fun seedDemoCart() {
        cart.clear()
        cart.add(AfmCartItem("89810001", "Дисплей iPhone 12 Pro (оригінал)", 2, 2611.0))
        cart.add(AfmCartItem("89810110", "Дисплей Infinix Hot 50 4G (TFT)", 1, 890.0))
        cart.add(AfmCartItem("89810111", "Захисне скло iPhone 12 Pro", 2, 172.0))
    }

    private fun seedDemoOrders() {
        orderSummaries.clear()
        ordersCache.clear()
        val o1 = AfmOrder(
            hash = "demo100502", num = "№100502", date = "18.11.2026 14:55",
            comment = "Нова Пошта, склад №3",
            sumUah = 2611.0 * 2 + 778.0 + 172.0 * 2 + 210.0,
            items = listOf(
                AfmOrderItem("89810001", "Дисплей iPhone 12 Pro (оригінал)", 2, 2611.0),
                AfmOrderItem("89810004", "АКБ iPhone 12", 1, 778.0),
                AfmOrderItem("89810111", "Захисне скло iPhone 12 Pro", 2, 172.0),
                AfmOrderItem("89810112", "Чохол iPhone 12 Pro MagSafe", 1, 210.0),
            ),
        )
        val o2 = AfmOrder(
            hash = "demo100501", num = "№100501", date = "17.11.2026 14:58",
            comment = "",
            sumUah = 1250.0 * 2 + 430.0 + 120.0 * 2,
            items = listOf(
                AfmOrderItem("89810113", "Шлейф Samsung A54 з роз'ємом зарядки", 2, 1250.0),
                AfmOrderItem("89810114", "Роз'єм зарядки Redmi Note 13", 1, 430.0),
                AfmOrderItem("89810115", "Плівка гідрогель Samsung A54", 2, 120.0),
            ),
        )
        val o3 = AfmOrder(
            hash = "demo100500", num = "№100500", date = "15.11.2026 15:01",
            comment = "терміново, клієнт чекає",
            sumUah = 3517.0,
            items = listOf(AfmOrderItem("89810002", "Дисплей Samsung A54", 1, 3517.0)),
        )
        listOf(o1, o2, o3).forEach {
            orderSummaries.add(AfmOrderSummary(it.hash, it.num, it.date, it.sumUah))
            ordersCache[it.hash] = it
        }
        lastOrdersSync = nowStamp()
        lastCartSync = nowStamp()
    }
}
