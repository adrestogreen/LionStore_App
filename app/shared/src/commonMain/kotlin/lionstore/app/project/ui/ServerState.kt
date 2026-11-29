package lionstore.app.project.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import lionstore.app.project.afm.AfmFiles
import lionstore.app.project.afm.AfmState
import lionstore.app.project.afm.CatalogState
import lionstore.app.project.afm.InventoryState
import lionstore.app.project.afm.ReceiptState
import lionstore.app.project.afm.PartsState
import lionstore.app.project.afm.deltaDelete
import lionstore.app.project.afm.deltaInsert
import lionstore.app.project.afm.deltaUpsert
import lionstore.app.project.server.ServerClient
import lionstore.app.project.server.ServerClientDoc
import lionstore.app.project.server.ServerOrderDto
import lionstore.app.project.server.ServerOrderRequest
import lionstore.app.project.server.ServerOrderUpdate
import lionstore.app.project.server.ServerPartsMeta
import lionstore.app.project.server.ServerPartsSnapshot
import lionstore.app.project.server.ServerRepairDto
import lionstore.app.project.server.ServerRepairRequest
import lionstore.app.project.server.ServerRepairUpdate
import lionstore.app.project.server.TeamMember

/**
 * Стан даних CRM: або СЕРВЕР (жива база repair_service, спільна з ботом — ТЗ 2.3),
 * або ДЕМО (локальні seed-дані, без мережі).
 *
 * Формат бота мапиться в моделі UI:
 *  — дати бота «22.11.2026» + «16.43.56» → «22.11.26 16:43»;
 *  — статуси ремонтів співпадають 1:1 (Status.label = рядок бота);
 *  — статуси замовлень бота («Нове замовлення»…) ≠ мітки UI («Новий»…) — є карта;
 *  — receipt_status «Скасований» у застосунку = «видалений» (ТЗ 4.2) — не показуємо.
 *
 * Локальні шари (бот їх не має) — коментарі, історія змін, журнал заробітку —
 * зберігаються у файл lionstore_local.json (адитивні до даних сервера).
 */

// ---------- мапінг формату бота (чисті функції — покриті тестами) ----------

/** «22.11.2026» + «16.43.56» → «22.11.26 16:43» (UI-формат). */
fun botDateToUi(date: String, time: String): String {
    val d = date.split(".")
    if (d.size < 3) return date
    val yy = if (d[2].length >= 4) d[2].takeLast(2) else d[2]
    val t = time.split(".")
    val tt = if (t.size >= 2) "${t[0]}:${t[1]}" else time
    return "${d[0]}.${d[1]}.$yy $tt"
}

/** Статус ремонту з бота; «Скасований» → null (у застосунку не показуємо). */
fun repairStatusFromBot(receipt: String, repair: String): Status? = when {
    receipt == "Скасований" -> null
    repair == "На узгодженні" -> Status.AGREED
    repair == "В процесі" -> Status.IN_PROGRESS
    repair == "Чекає запчастин" -> Status.WAIT_PARTS
    repair == "Готовий до видачі" -> Status.READY
    repair == "Завершений" -> Status.DONE
    else -> Status.AGREED
}

fun orderStatusFromBot(receipt: String, order: String): Status? = when {
    receipt == "Скасований" -> null
    order == "Нове замовлення" -> Status.ORDER_NEW
    order == "Замовлення створене" -> Status.ORDERED
    order == "Готове до видачі" -> Status.ORDER_READY
    order == "Завершено" -> Status.ORDER_DONE
    else -> Status.ORDER_NEW
}

/** Мітки статусів замовлень UI («Новий») → рядки бота («Нове замовлення»). */
fun orderStatusToBot(s: Status): String = when (s) {
    Status.ORDER_NEW -> "Нове замовлення"
    Status.ORDERED -> "Замовлення створене"
    Status.ORDER_READY -> "Готове до видачі"
    Status.ORDER_DONE -> "Завершено"
    else -> "Нове замовлення"
}

/** «250-350» → 250 (для Tile-а орієнтовної ціни замовлення; текст лишається на сервері). */
fun botEstimatedToInt(text: String?): Int =
    text?.trim()?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0

// ---------- стан ----------

object ServerState {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> error = "Сервер: ${e.message ?: e::class.simpleName}" },
    )

    private const val CONFIG_FILE = "server.json"
    private const val LOCAL_FILE = "lionstore_local.json"
    private const val TICKETS_CACHE_FILE = "lionstore_cache.json"

    /**
     * Вбудований сервер і API-ключ: застосунок підключається до живої бази
     * одразу, без введення ключа. Проміжний захід — наприкінці замінимо
     * авторизацією через Telegram-коди (рішення 22.11.2026). Ключ в APK
     * витягнутий розбором APK — ризик усвідомлений і прийнятий.
     */
    private const val BUILTIN_BASE_URL = "http://92.5.161.19:8080"
    private const val BUILTIN_API_KEY = "dc3527cd9fb934444c37fd508cef6b699a7a60a5ca3250cc"

    /** Дані з сервера або демо-seed. Скасовані ботом — приховані (ТЗ 4.2: «видалено»). */
    val tickets = mutableStateListOf<Ticket>()
    val orders = mutableStateListOf<ShopOrder>()
    val earnings = mutableStateListOf<EarnEntry>()
    val clientDocs = mutableStateListOf<ServerClientDoc>()
    val team = mutableStateListOf<TeamMember>()

    var demoMode by mutableStateOf(true); private set
    var baseUrl by mutableStateOf(""); private set
    var apiKey by mutableStateOf(""); private set
    var syncing by mutableStateOf(false); private set
    var lastSync by mutableStateOf<String?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var connectionOk by mutableStateOf<Boolean?>(null); private set
    var workers by mutableStateOf<List<String>>(emptyList()); private set
    var clientsSynced by mutableStateOf<String?>(null); private set

    /** Сесія акаунта: true — акаунт підтверджений збігом телефону, вхід відкритий. */
    var loggedIn by mutableStateOf(false); private set
    private var session: AccountSession? = null
    private var clientsCache: List<ClientRecord>? = null
    private var clientsCacheKey: List<Any?>? = null

    private var server: ServerClient? = null
    private var initialized = false

    /** Локальний шар: коментарі/історія поверх даних (бот не має цих полів — ТЗ 2.3 адитивно). */
    @Serializable
    data class TicketOverlay(val comments: List<Comment> = emptyList(), val history: List<HistoryEntry> = emptyList())

    @Serializable
    private data class LocalFile(
        val earnings: List<EarnEntry> = emptyList(),
        val overlays: Map<String, TicketOverlay> = emptyMap(),
        val orderOverlays: Map<String, TicketOverlay> = emptyMap(),
        val team: List<TeamMember> = emptyList(),
        val session: AccountSession? = null,
    )

    /** Акаунт, підтверджений збігом телефону з колекцією team (тимчасовий вхід). */
    @Serializable
    private data class AccountSession(val name: String = "", val phone: String = "")

    /** Дисковий кеш останнього знімка талонів/замовлень — миттєвий старт списків. */
    @Serializable
    private data class TicketCache(
        val repairs: List<ServerRepairDto> = emptyList(),
        val orders: List<ServerOrderDto> = emptyList(),
    )

    @Serializable
    private data class ServerConfigFile(val url: String, val key: String)

    private val overlays = mutableStateMapOf<String, TicketOverlay>()       // ключ: «2418»
    private val orderOverlays = mutableStateMapOf<String, TicketOverlay>()  // ключ: «O1042»

    // ---------- ініціалізація / режим ----------

    fun init() {
        if (initialized) return
        initialized = true

        val local = AfmFiles.read(LOCAL_FILE)?.let {
            runCatching { json.decodeFromString<LocalFile>(it) }.getOrNull()
        }
        if (local != null) {
            earnings.addAll(local.earnings)
            local.overlays.forEach { (k, v) -> overlays[k] = v }
            local.orderOverlays.forEach { (k, v) -> orderOverlays[k] = v }
            team.addAll(local.team)
        }
        session = local?.session
        if (session != null) {
            // збережена сесія пристрою — входимо одразу без номера (ТЗ 30.11);
            // валідність перевіриться validateSession() при завантаженні team
            applySession()
            loggedIn = true
        }

        // веб-платформи (CORS) — одразу демо; Android/Desktop — вбудований сервер
        if (lionstore.app.project.afm.createAfmHttpClient() == null) {
            demoMode = true
            loadDemo()
            return
        }
        autoConnect()
    }

    /**
     * Підключення: saved-конфіг з Налаштувань, а без нього — вбудований сервер.
     * Демо лишається тільки для платформ без мережі.
     */
    private fun autoConnect() {
        val cfg = AfmFiles.read(CONFIG_FILE)?.let {
            runCatching { json.decodeFromString<ServerConfigFile>(it) }.getOrNull()
        }
        baseUrl = cfg?.url?.trim()?.ifBlank { null } ?: BUILTIN_BASE_URL
        apiKey = cfg?.key?.trim()?.ifBlank { null } ?: BUILTIN_API_KEY
        server = ServerClient(baseUrl, apiKey)
        demoMode = false
        armSyncHooks()
        loadTicketCache()
        refresh()
    }

    /**
     * Write-through для власних колекцій CRM: після кожної зміни інвентаризації
     * або ящика запчастин застосунок надсилає дельту (тільки змінені записи) —
     * одним маленьким запитом POST /store/apply.
     */
    private fun armSyncHooks() {
        InventoryState.afterChange = { pushInventoryDelta() }
        PartsState.afterChange = { pushPartsBoxDelta() }
        CatalogState.afterChange = { pushCatalogDelta() }
        ReceiptState.afterChange = { pushReceiptsDelta() }
    }

    private fun loadDemo() {
        tickets.clear()
        tickets.addAll(Demo.tickets.map { applyOverlay(it) })
        orders.clear()
        orders.addAll(Demo.orders.map { applyOrderOverlay(it) })
        workers = Demo.team.filter { it.active }.map { it.name.substringBefore(" ") }
        if (team.isEmpty()) team.addAll(Demo.team.map { TeamMember(it.name, it.role, it.phone, it.active) })
        validateSession()
    }

    /** Підключення до сервера (Налаштування → «Сервер LionStore»). */
    fun connect(url: String, key: String) {
        val u = url.trim().trimEnd('/')
        val k = key.trim()
        if (u.isBlank() || k.isBlank()) return
        baseUrl = u
        apiKey = k
        server = ServerClient(u, k)
        demoMode = false
        error = null
        AfmFiles.write(CONFIG_FILE, runCatching { json.encodeToString(ServerConfigFile(u, k)) }.getOrDefault(""))
        refresh()
    }

    /** Скидання Налаштувань → повернення до вбудованого сервера. */
    fun disconnect() {
        AfmFiles.delete(CONFIG_FILE)
        error = null
        lastSync = null
        connectionOk = null
        autoConnect()
    }

    fun clearError() { error = null }

    /** Помилка дії з екрана (кнопки збереження/видалення). */
    fun raiseError(msg: String) { error = msg }

    // ---------- синхронізація ----------

    fun refresh() {
        if (demoMode) return
        val c = server ?: return
        syncing = true
        error = null
        scope.launch {
            try {
                // повний список: усі талони й замовлення одним запитом (ліміт сервера 5000)
                val rl = c.repairs(limit = 5000)
                tickets.clear()
                rl.items.forEach { d ->
                    if (d.receiptStatus != "Скасований") tickets.add(applyOverlay(mapRepair(d)))
                }
                val ol = c.orders(limit = 5000)
                orders.clear()
                ol.items.forEach { d ->
                    if (d.receiptStatus != "Скасований") orders.add(applyOrderOverlay(mapOrder(d)))
                }
                workers = runCatching { c.workers() }.getOrDefault(workers)
                lastSync = nowStamp()
                connectionOk = true
                runCatching { AfmFiles.write(TICKETS_CACHE_FILE, json.encodeToString(TicketCache(rl.items, ol.items))) }
                loadAuxiliary(c)
            } catch (e: Exception) {
                error = "Сервер: ${e.message ?: e::class.simpleName}"
                connectionOk = false
            }
            syncing = false
        }
    }

    /**
     * Власні колекції CRM: клієнти, команда, заробіток, інвентаризація, ящик.
     * Кожен блок незалежний — помилка одного не ламає інші.
     * Перший запуск: порожні колекції на сервері заповнюються локальними даними.
     */
    private suspend fun loadAuxiliary(c: ServerClient) {
        // клієнти
        runCatching {
            val docs = c.clients().items
            clientDocs.clear()
            clientDocs.addAll(docs)
            clientsSynced = nowStamp()
        }
        // команда: порожня на сервері → заливаємо склад, далі завжди читаємо сервер
        runCatching {
            val t = c.team()
            if (t.isEmpty() && team.isEmpty()) {
                c.syncTeam(Demo.team.map { TeamMember(it.name, it.role, it.phone, it.active) })
                team.clear(); team.addAll(c.team())
            } else {
                team.clear(); team.addAll(t)
            }
            // разова правка бази: перший акаунт колись засіявся як «Юрій Ковальчук» — це Юрій Коломієць
            val wrong = team.indexOfFirst { it.name == "Юрій Ковальчук" }
            if (wrong >= 0) {
                team[wrong] = team[wrong].copy(name = "Юрій Коломієць")
                pushTeamUpsert(team[wrong])
            }
            validateSession()
        }
        // заробіток: порожній на сервері + є локальні записи → міграція
        runCatching {
            val e = c.earnings()
            if (e.isEmpty() && earnings.isNotEmpty()) {
                c.syncEarnings(earnings.toList())
                earnings.clear(); earnings.addAll(c.earnings())
            } else if (e.isNotEmpty()) {
                earnings.clear(); earnings.addAll(e)
            }
        }
        // інвентаризація: порожня на сервері + є локальні розділи → заливаємо
        runCatching {
            val snap = c.inventory()
            if (snap.sections.isEmpty() && snap.items.isEmpty()) {
                if (InventoryState.sections.isNotEmpty()) c.syncInventory(InventoryState.snapshot())
            } else {
                InventoryState.loadFrom(snap)
            }
        }
        // каталог товарів: порожній на сервері + є стартові розділи локально → заливаємо
        runCatching {
            val snap = c.catalog()
            if (snap.sections.isEmpty() && snap.items.isEmpty()) {
                if (CatalogState.sections.isNotEmpty()) c.syncCatalog(CatalogState.snapshot())
            } else {
                CatalogState.loadFrom(snap)
            }
        }
        // продажі (чеки): порожні на сервері + є локальні → міграція; далі сервер — джерело
        runCatching {
            val remote = c.receipts()
            if (remote.isEmpty() && ReceiptState.receipts.isNotEmpty()) {
                c.syncReceipts(ReceiptState.receipts.toList())
            } else if (remote.isNotEmpty()) {
                ReceiptState.loadFrom(ReceiptState.ReceiptSnapshot(remote))
            }
        }
        // ящик запчастин: те саме
        runCatching {
            val snap = c.partsBox()
            if (snap.stock.isEmpty() && snap.acts.isEmpty()) {
                if (PartsState.items.isNotEmpty()) c.syncPartsBox(partsSnapshot())
            } else {
                PartsState.loadFrom(PartsState.BoxSnapshot(
                    snap.stock, snap.defects, snap.returns, snap.acts, snap.usedLog,
                    snap.meta.nextDefectId, snap.meta.nextReturnId, snap.meta.nextActNum, snap.meta.nextUsedId,
                ))
            }
        }
    }

    // ---------- власні колекції CRM: клієнти ----------

    /**
     * Список клієнтів: сервер — колекція clients; демо — рахунок на льоту.
     * Рахується один раз і кешується за відбитком даних: раніше перебирався на
     * КОЖНІЙ рекомпозиції (клієнти × талони ≈ мільйон операцій), через що
     * «Клієнти», відкриття клієнта і Назад помітно гальмували.
     */
    fun clientRecords(): List<ClientRecord> {
        val key = listOf(
            demoMode, clientDocs.size,
            tickets.size, tickets.firstOrNull()?.num, tickets.lastOrNull()?.num,
            orders.size, orders.firstOrNull()?.num, orders.lastOrNull()?.num,
        )
        clientsCache?.takeIf { clientsCacheKey == key }?.let { return it }
        val computed = if (demoMode) {
            buildClients(tickets.toList(), orders.toList())
        } else {
            // індекс за номером талона/замовлення: O(N + T) замість N×T
            val tByNum = HashMap<Int, MutableList<Ticket>>()
            tickets.forEach { t -> t.num.toIntOrNull()?.let { n -> tByNum.getOrPut(n) { ArrayList() }.add(t) } }
            val oByNum = HashMap<Int, MutableList<ShopOrder>>()
            orders.forEach { o -> o.num.toIntOrNull()?.let { n -> oByNum.getOrPut(n) { ArrayList() }.add(o) } }
            clientDocs.map { d ->
                ClientRecord(
                    name = d.name,
                    phone = d.phone,
                    tickets = d.ticketNums.mapNotNull { tByNum[it] }.flatten(),
                    orders = d.orderNums.mapNotNull { oByNum[it] }.flatten(),
                )
            }
        }
        clientsCacheKey = key
        clientsCache = computed
        return computed
    }

    /** Дія «Оновити базу клієнтів»: сервер перебудовує колекцію з талонів і замовлень. */
    fun refreshClients(onFail: (String) -> Unit = {}) {
        if (demoMode) { onFail("демо-режим — клієнти рахуються на льоту"); return }
        val c = server ?: return
        scope.launch {
            try {
                c.syncClients()
                // спершу тягнемо, потім підмінюємо: список не «пропадає», якщо запит упав
                val docs = c.clients().items
                clientDocs.clear()
                clientDocs.addAll(docs)
                clientsSynced = nowStamp()
                AfmState.showToast("Клієнти оновлено: ${clientDocs.size}")
            } catch (e: Exception) {
                onFail(e.message ?: "помилка сервера")
            }
        }
    }

    /** Тихий авто-синк клієнтів після дій з талонами/замовленнями. */
    private fun scheduleClientsSync() {
        if (demoMode) return
        scope.launch {
            runCatching {
                server?.let { c ->
                    c.syncClients()
                    val docs = c.clients().items
                    clientDocs.clear()
                    clientDocs.addAll(docs)
                    clientsSynced = nowStamp()
                }
            }
        }
    }

    // ---------- власні колекції CRM: write-through інших доменів ----------

    private fun partsSnapshot(): ServerPartsSnapshot {
        val s = PartsState.snapshot()
        return ServerPartsSnapshot(
            stock = s.items, defects = s.defects, returns = s.returns,
            acts = s.acts, usedLog = s.usedLog,
            meta = ServerPartsMeta(s.nextDefectId, s.nextReturnId, s.nextActNum, s.nextUsedId),
        )
    }

    /**
     * Дельта-хуки: забираємо брудні записи на потоці мутації (без гонок) і
     * асинхронно шлемо одним запитом. Zнімкові sync-ендпоінти лишені для
     * першого заливу (loadAuxiliary).
     */
    private fun pushInventoryDelta() {
        if (demoMode) return
        val c = server ?: return
        val ops = InventoryState.drainPendingOps()
        if (ops.isEmpty()) return
        scope.launch { runCatching { c.applyStoreOps(ops) } }
    }

    private fun pushPartsBoxDelta() {
        if (demoMode) return
        val c = server ?: return
        val ops = PartsState.drainPendingOps()
        if (ops.isEmpty()) return
        scope.launch { runCatching { c.applyStoreOps(ops) } }
    }

    private fun pushCatalogDelta() {
        if (demoMode) return
        val c = server ?: return
        val ops = CatalogState.drainPendingOps()
        if (ops.isEmpty()) return
        scope.launch { runCatching { c.applyStoreOps(ops) } }
    }

    private fun pushReceiptsDelta() {
        if (demoMode) return
        val c = server ?: return
        val ops = ReceiptState.drainPendingOps()
        if (ops.isEmpty()) return
        scope.launch { runCatching { c.applyStoreOps(ops) } }
    }

    private fun pushStore(ops: () -> List<JsonObject>) {
        if (demoMode) return
        val c = server ?: return
        val list = ops()
        if (list.isEmpty()) return
        scope.launch { runCatching { c.applyStoreOps(list) } }
    }

    private fun pushEarnings(entry: EarnEntry) {
        pushStore { listOf(deltaInsert("earnings", listOf(json.encodeToJsonElement(entry)))) }
    }

    private fun pushTeamUpsert(member: TeamMember) {
        pushStore { listOf(deltaUpsert("team", "name", listOf(json.encodeToJsonElement(member)))) }
    }

    private fun pushTeamDelete(name: String) {
        pushStore { listOf(deltaDelete("team", "name", listOf(JsonPrimitive(name)))) }
    }

    // ---------- команда (колекція team) ----------

    fun addTeamMember(name: String, role: String, phone: String) {
        val m = TeamMember(name.trim(), role.trim(), phone.trim(), true)
        team.add(m)
        persistLocal()
        pushTeamUpsert(m)
    }

    fun toggleTeamActive(member: TeamMember) {
        val idx = team.indexOfFirst { it.name == member.name }
        if (idx >= 0) {
            val updated = team[idx].copy(active = !team[idx].active)
            team[idx] = updated
            persistLocal()
            pushTeamUpsert(updated)
        }
    }

    fun removeTeamMember(member: TeamMember) {
        team.removeAll { it.name == member.name }
        persistLocal()
        pushTeamDelete(member.name)
    }

    // ---------- мапінг ----------

    private fun mapRepair(d: lionstore.app.project.server.ServerRepairDto): Ticket = Ticket(
        num = d.repairId.toString(),
        dateTime = botDateToUi(d.dateCreation, d.timeCreation),
        model = d.modelName,
        client = d.clientName,
        phone = d.clientPhoneNumber,
        master = d.worker,
        status = repairStatusFromBot(d.receiptStatus, d.repairStatus) ?: Status.DONE,
        orderRef = d.sourceOrderId?.let { "#O$it" },
        orientCost = d.priceWork,
        finalPrice = d.finalPrice.toInt(),
        problem = d.repairDescription,
    )

    private fun mapOrder(d: lionstore.app.project.server.ServerOrderDto): ShopOrder = ShopOrder(
        num = d.orderId.toString(),
        dateTime = botDateToUi(d.dateCreation, d.timeCreation),
        title = d.orderName,
        client = d.clientName ?: "—",
        phone = d.clientPhone ?: "—",
        orient = botEstimatedToInt(d.estimatedPrice),
        status = orderStatusFromBot(d.receiptStatus, d.orderStatus) ?: Status.ORDER_DONE,
        desc = d.orderDescription,
        finalPrice = d.finalPrice?.toInt() ?: 0,
    )

    private fun applyOverlay(t: Ticket): Ticket {
        val o = overlays[t.num] ?: return t
        return t.copy(comments = t.comments + o.comments, history = t.history + o.history)
    }

    private fun applyOrderOverlay(o: ShopOrder): ShopOrder {
        val ov = orderOverlays["O${o.num}"] ?: return o
        return o.copy(comments = o.comments + ov.comments)
    }

    private fun persistLocal() {
        val f = LocalFile(
            earnings = earnings.toList(),
            overlays = overlays.toMap(),
            orderOverlays = orderOverlays.toMap(),
            session = session,
        )
        AfmFiles.write(LOCAL_FILE, runCatching { json.encodeToString(f) }.getOrDefault(""))
    }

    /** Дисковий кеш знімка: список талонів/замовлень малюється одразу при запуску,
     *  свіжі дані підтягуються з сервера у фоні (миттєвий старт — ТЗ 29.11). */
    private fun loadTicketCache() {
        val raw = AfmFiles.read(TICKETS_CACHE_FILE) ?: return
        val cache = runCatching { json.decodeFromString<TicketCache>(raw) }.getOrNull() ?: return
        tickets.clear()
        cache.repairs.forEach { d ->
            if (d.receiptStatus != "Скасований") tickets.add(applyOverlay(mapRepair(d)))
        }
        orders.clear()
        cache.orders.forEach { d ->
            if (d.receiptStatus != "Скасований") orders.add(applyOrderOverlay(mapOrder(d)))
        }
    }

    // ---------- вхід за телефоном акаунта (тимчасово, до власного способу входу) ----------

    /**
     * Вхід: номер телефону звіряється з активними акаунтами колекції team;
     * збіг відкриває саме цей акаунт. Сесія зберігається на пристрої —
     * наступні входи без підтвердження, поки не відбудеться вихід з акаунта
     * або адмін не вимкне акаунт у базі.
     */
    fun loginWithPhone(phone: String, onFail: (String) -> Unit) {
        val num = phoneLast9(phone)
        if (num.length < 9) { onFail("Введіть повний номер телефону"); return }
        if (team.isEmpty() && !demoMode) {
            onFail("Акаунти ще не завантажено — перевірте інтернет і спробуйте ще раз"); return
        }
        val m = team.firstOrNull { it.active && phoneLast9(it.phone) == num }
        if (m == null) {
            onFail("Акаунт з таким номером не знайдено · акаунти додає адмін у «Команда»"); return
        }
        session = AccountSession(m.name, m.phone)
        loggedIn = true
        applySession()
        persistLocal()
    }

    /** Вихід з акаунта: сесія пристрою стирається, наступний вхід — за номером телефону. */
    fun logout() {
        session = null
        loggedIn = false
        persistLocal()
    }

    private fun applySession() {
        val s = session ?: return
        AppState.currentUser = s.name
        AppState.currentPhone = s.phone
    }

    /** Перевірка сесії проти колекції team: акаунт вимкнено/видалили → сесія скидається. */
    private fun validateSession() {
        val s = session ?: return
        val m = team.firstOrNull { it.active && phoneLast9(it.phone) == phoneLast9(s.phone) }
        if (m == null) {
            session = null
            loggedIn = false
            persistLocal()
        } else {
            if (m.name != s.name || m.phone != s.phone) {
                session = AccountSession(m.name, m.phone)
                persistLocal()
            }
            applySession()
        }
    }

    private fun nextTicketNum(): Int =
        (tickets.maxOfOrNull { it.num.toIntOrNull() ?: 0 } ?: 2400) + 1

    private fun nextOrderNum(): Int =
        (orders.maxOfOrNull { it.num.toIntOrNull() ?: 0 } ?: 1000) + 1

    // ---------- мутації: талони ----------

    fun saveTicket(
        editing: Boolean, num: String?,
        model: String, problem: String, client: String, phone: String,
        master: String, status: Status, orientCost: String, finalPrice: Int,
        onDone: (Int) -> Unit, onFail: (String) -> Unit,
    ) {
        if (demoMode) {
            val hist = HistoryEntry(nowStamp(), if (editing) "Змінено ${AppState.userFirstName}" else "Створено ${AppState.userFirstName}")
            if (editing) {
                val idx = tickets.indexOfFirst { it.num == num }
                if (idx < 0) { onFail("Талон не знайдено"); return }
                val old = tickets[idx]
                val entry = if (old.status != status) HistoryEntry(nowStamp(), "Статус: ${old.status.label} → ${status.label}") else hist
                tickets[idx] = applyOverlay(
                    old.copy(
                        model = model.ifBlank { "Без моделі" }, client = client.ifBlank { "—" },
                        phone = phone.ifBlank { "—" }, master = master, status = status,
                        orientCost = orientCost, finalPrice = finalPrice, problem = problem,
                        history = old.history + entry,
                    ),
                )
                persistLocal()
                onDone(idx)
            } else {
                val t = Ticket(
                    num = nextTicketNum().toString(), dateTime = nowStamp(),
                    model = model.ifBlank { "Без моделі" }, client = client.ifBlank { "—" },
                    phone = phone.ifBlank { "—" }, master = master, status = status,
                    orientCost = orientCost, finalPrice = finalPrice, problem = problem,
                    history = listOf(hist),
                )
                tickets.add(t)
                persistLocal()
                onDone(tickets.lastIndex)
            }
            return
        }
        scope.launch {
            try {
                val c = server!!
                val dto = if (editing) {
                    c.updateRepair(
                        num!!.toInt(),
                        ServerRepairUpdate(
                            modelName = model.ifBlank { "Без моделі" },
                            repairDescription = problem,
                            clientName = client.ifBlank { "—" },
                            clientPhoneNumber = phone,
                            repairStatus = status.label,
                            worker = master,
                            priceWork = orientCost,
                            finalPrice = finalPrice.toDouble(),
                        ),
                    )
                } else {
                    c.createRepair(
                        ServerRepairRequest(
                            modelName = model.ifBlank { "Без моделі" },
                            repairDescription = problem,
                            clientName = client.ifBlank { "—" },
                            clientPhoneNumber = phone,
                            repairStatus = status.label,
                            worker = master,
                            priceWork = orientCost,
                            finalPrice = finalPrice.toDouble(),
                        ),
                    )
                }
                val idx = upsertRepair(mapRepair(dto))
                AfmState.showToast(if (editing) "Збережено на сервері" else "Талон #${dto.repairId} створено")
                scheduleClientsSync()
                onDone(idx)
            } catch (e: Exception) {
                onFail(e.message ?: "помилка сервера")
            }
        }
    }

    private fun upsertRepair(t: Ticket): Int {
        val idx = tickets.indexOfFirst { it.num == t.num }
        val withOv = applyOverlay(t)
        if (idx >= 0) tickets[idx] = withOv else tickets.add(0, withOv)
        return if (idx >= 0) idx else 0
    }

    /** «Видалення» талона (ТЗ 4.2): на сервері — receipt_status «Скасований» (бот сумісний). */
    fun deleteTicket(num: String, onDone: () -> Unit, onFail: (String) -> Unit) {
        if (demoMode) {
            tickets.removeAll { it.num == num }
            persistLocal()
            onDone()
            return
        }
        scope.launch {
            try {
                server!!.cancelRepair(num.toInt())
                tickets.removeAll { it.num == num }
                AfmState.showToast("Талон #$num видалено (скасовано у базі)")
                scheduleClientsSync()
                onDone()
            } catch (e: Exception) {
                onFail(e.message ?: "помилка сервера")
            }
        }
    }

    /** Коментар — локальний шар (в базу бота не пише; спільна лента — пізніше з сервером). */
    fun addTicketComment(num: String, text: String) {
        val prev = overlays[num] ?: TicketOverlay()
        overlays[num] = prev.copy(comments = prev.comments + Comment(text, AppState.currentUser, nowStamp()))
        val idx = tickets.indexOfFirst { it.num == num }
        if (idx >= 0) tickets[idx] = applyOverlay(tickets[idx].copy())
        persistLocal()
    }

    // ---------- мутації: замовлення ----------

    fun saveOrder(
        editing: Boolean, num: String?,
        title: String, desc: String, client: String, phone: String,
        status: Status, orient: Int, finalPrice: Int,
        onDone: (Int) -> Unit, onFail: (String) -> Unit,
    ) {
        if (demoMode) {
            if (editing) {
                val idx = orders.indexOfFirst { it.num == num }
                if (idx < 0) { onFail("Замовлення не знайдено"); return }
                orders[idx] = orders[idx].copy(
                    title = title.ifBlank { "Без назви" }, desc = desc,
                    client = client.ifBlank { "—" }, phone = phone.ifBlank { "—" },
                    status = status, orient = orient, finalPrice = finalPrice,
                )
                onDone(idx)
            } else {
                orders.add(
                    ShopOrder(
                        num = nextOrderNum().toString(), dateTime = nowStamp(),
                        title = title.ifBlank { "Без назви" }, client = client.ifBlank { "—" },
                        phone = phone.ifBlank { "—" }, orient = orient,
                        status = Status.ORDER_NEW, desc = desc, finalPrice = finalPrice,
                    ),
                )
                onDone(orders.lastIndex)
            }
            return
        }
        scope.launch {
            try {
                val c = server!!
                val dto = if (editing) {
                    c.updateOrder(
                        num!!.toInt(),
                        ServerOrderUpdate(
                            orderName = title.ifBlank { "Без назви" },
                            orderDescription = desc,
                            clientName = client.ifBlank { "—" },
                            clientPhone = phone,
                            orderStatus = orderStatusToBot(status),
                            estimatedPrice = orient.toString(),
                            finalPrice = finalPrice.toDouble(),
                        ),
                    )
                } else {
                    c.createOrder(
                        ServerOrderRequest(
                            orderType = "client",
                            orderName = title.ifBlank { "Без назви" },
                            orderDescription = desc,
                            clientName = client.ifBlank { "—" },
                            clientPhone = phone,
                            estimatedPrice = orient.toString(),
                            finalPrice = finalPrice.toDouble(),
                        ),
                    )
                }
                val idx = upsertOrder(mapOrder(dto))
                AfmState.showToast(if (editing) "Збережено на сервері" else "Замовлення #O${dto.orderId} створено")
                scheduleClientsSync()
                onDone(idx)
            } catch (e: Exception) {
                onFail(e.message ?: "помилка сервера")
            }
        }
    }

    private fun upsertOrder(o: ShopOrder): Int {
        val idx = orders.indexOfFirst { it.num == o.num }
        val withOv = applyOrderOverlay(o)
        if (idx >= 0) orders[idx] = withOv else orders.add(0, withOv)
        return if (idx >= 0) idx else 0
    }

    fun deleteOrder(num: String, onDone: () -> Unit, onFail: (String) -> Unit) {
        if (demoMode) {
            orders.removeAll { it.num == num }
            persistLocal()
            onDone()
            return
        }
        scope.launch {
            try {
                server!!.cancelOrder(num.toInt())
                orders.removeAll { it.num == num }
                AfmState.showToast("Замовлення #O$num видалено (скасовано у базі)")
                scheduleClientsSync()
                onDone()
            } catch (e: Exception) {
                onFail(e.message ?: "помилка сервера")
            }
        }
    }

    /** Конвертація замовлення в талон — логіка бота: новий талон + закриття замовлення. */
    fun convertOrder(orderNum: String, worker: String, onDone: (Int) -> Unit, onFail: (String) -> Unit) {
        if (demoMode) {
            val idx = orders.indexOfFirst { it.num == orderNum }
            if (idx < 0) { onFail("Замовлення не знайдено"); return }
            val o = orders[idx]
            val t = Ticket(
                num = nextTicketNum().toString(), dateTime = nowStamp(),
                model = o.title, client = o.client, phone = o.phone,
                master = worker, status = Status.AGREED, orderRef = "#O${o.num}",
                orientCost = o.orient.takeIf { it > 0 }?.toString() ?: "",
                finalPrice = o.finalPrice, problem = o.desc,
                history = listOf(HistoryEntry(nowStamp(), "Створено ${AppState.userFirstName} з замовлення #O${o.num}")),
            )
            tickets.add(t)
            orders[idx] = o.copy(status = Status.ORDER_DONE)
            onDone(tickets.lastIndex)
            return
        }
        scope.launch {
            try {
                val res = server!!.convertOrder(orderNum.toInt(), worker, null)
                val rIdx = upsertRepair(mapRepair(res.repair))
                val oIdx = upsertOrder(mapOrder(res.order))
                AfmState.showToast("Талон #${res.repair.repairId} створено, замовлення закрито")
                scheduleClientsSync()
                onDone(rIdx)
            } catch (e: Exception) {
                onFail(e.message ?: "помилка сервера")
            }
        }
    }

    fun addOrderComment(num: String, text: String) {
        val key = "O$num"
        val prev = orderOverlays[key] ?: TicketOverlay()
        orderOverlays[key] = prev.copy(comments = prev.comments + Comment(text, AppState.currentUser, nowStamp()))
        val idx = orders.indexOfFirst { it.num == num }
        if (idx >= 0) orders[idx] = applyOrderOverlay(orders[idx].copy())
        persistLocal()
    }

    // ---------- заробіток (колекція earnings; демо — локальний журнал) ----------

    fun addEarnings(entry: EarnEntry) {
        earnings.add(0, entry)
        persistLocal()
        pushEarnings(entry)
    }
}
