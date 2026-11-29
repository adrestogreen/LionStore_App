package lionstore.app.project.afm

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put
import lionstore.app.project.ui.nowStamp
import lionstore.app.project.ui.today

/**
 * «Ящик запчастин» — локальний кількісний облік (ТЗ 6.1–6.8).
 *
 * Лічильники по позиції: залишок у ящику (stock), взято кимось (taken),
 * використано в ремонтах (usedCount), брак (список defects).
 * Брак лежить в окремому місці до місячного акта повернення постачальнику.
 */

@Serializable
data class TakenEntry(val user: String, val qty: Int)

/**
 * Використана позиція (списана з резерву майстра на ремонт).
 * ticket — номер талона, для якого використано (може бути порожнім).
 */
@Serializable
data class UsedEntry(
    val id: Int,
    val code: String,
    val name: String,
    val qty: Int,
    val user: String,
    val ticket: String = "",
    val stamp: String = "",
)

@Serializable
data class PartStock(
    val code: String,
    val name: String,
    val category: String = "",
    val rootCategory: String = "",
    val priceUah: Double = 0.0,
    val stock: Int = 0,
    val taken: List<TakenEntry> = emptyList(),
    val usedCount: Int = 0,
    val note: String = "",
    val addedStamp: String = "",
) {
    val takenTotal: Int get() = taken.sumOf { it.qty }

    /** Усього фізично в ящику (вільні + зарезервовані). */
    val inBox: Int get() = stock + takenTotal
}

@Serializable
data class PartDefect(
    val id: Int,
    val code: String,
    val name: String,
    val priceUah: Double = 0.0,
    val qty: Int = 1,
    val reason: String = "",
    val comment: String = "",
    val who: String = "",
    val stamp: String = "",
    val actNum: Int? = null,
) {
    val isOpen: Boolean get() = actNum == null
}

/**
 * Позиція на повернення постачальнику без браку — просто не використано / зайва.
 * Окремий список, щоб у місячному акті повертання ділитися на «брак» і «не використано».
 */
@Serializable
data class PartReturn(
    val id: Int,
    val code: String,
    val name: String,
    val priceUah: Double = 0.0,
    val qty: Int = 1,
    val who: String = "",
    val stamp: String = "",
    val actNum: Int? = null,
) {
    val isOpen: Boolean get() = actNum == null
}

@Serializable
data class ReturnActItem(
    val code: String,
    val name: String,
    val qty: Int,
    val sumUah: Double,
    val kind: String = "брак", // «брак» або «не використано»
)

@Serializable
data class ReturnAct(
    val num: Int,
    val stamp: String,
    val month: String = "",
    val items: List<ReturnActItem>,
    val totalUah: Double,
    val by: String = "",
    val comment: String = "",
)

object PartsState {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    val items = mutableStateListOf<PartStock>()
    val defects = mutableStateListOf<PartDefect>()
    val returns = mutableStateListOf<PartReturn>()
    val acts = mutableStateListOf<ReturnAct>()
    val usedLog = mutableStateListOf<UsedEntry>()

    private var nextDefectId = 1
    private var nextReturnId = 1
    private var nextActNum = 1
    private var nextUsedId = 1
    private var initialized = false

    /** Довідник причин браку (стартовий, Додаток А ТЗ). */
    val defectReasons = listOf(
        "DOA — не працює з коробки",
        "Битий сенсор",
        "Не підсвічується",
        "Плями/засвіти на екрані",
        "Погана якість збірки",
        "Брак акумулятора (ємність/цикли)",
        "Не оригінал / пересорт",
        "Інше (опис в коментарі)",
    )

    // ---------- ініціалізація / персистентність ----------

    /** Знімок ящика: локальний файл parts.json + тіло синку POST /partsbox/sync. */
    @Serializable
    data class BoxSnapshot(
        val items: List<PartStock> = emptyList(),
        val defects: List<PartDefect> = emptyList(),
        val returns: List<PartReturn> = emptyList(),
        val acts: List<ReturnAct> = emptyList(),
        val usedLog: List<UsedEntry> = emptyList(),
        val nextDefectId: Int = 1,
        val nextReturnId: Int = 1,
        val nextActNum: Int = 1,
        val nextUsedId: Int = 1,
    )

    /** Хук синку: ServerState ставляє його в режимі сервера — після кожної зміни write-through. */
    var afterChange: (() -> Unit)? = null

    // --- брудні записи для по-записного синку (drainPendingOps → POST /store/apply) ---
    private val dirtyStock = LinkedHashSet<String>()
    private val dirtyDefects = LinkedHashSet<Int>()
    private val dirtyReturns = LinkedHashSet<Int>()
    private val dirtyActs = LinkedHashSet<Int>()
    private val dirtyUsedLog = LinkedHashSet<Int>()
    private var metaDirty = false

    fun init() {
        if (initialized) return
        initialized = true
        val saved = AfmFiles.read("parts.json")?.let {
            runCatching { json.decodeFromString<BoxSnapshot>(it) }.getOrNull()
        }
        if (saved != null) {
            applySnapshot(saved)
            persist()
        } else {
            seedDemo()
            persist()
        }
        drainPendingOps() // лід-сід/кеш не шлемо — синимо тільки реальні дії
    }

    fun snapshot(): BoxSnapshot = BoxSnapshot(
        items.toList(), defects.toList(), returns.toList(), acts.toList(), usedLog.toList(),
        nextDefectId, nextReturnId, nextActNum, nextUsedId,
    )

    /** Заміна всього стану знімком (з сервера). Пише локальний кеш без хуку синку. */
    fun loadFrom(s: BoxSnapshot) {
        applySnapshot(s)
        persist(afterChangeHook = false)
    }

    private fun applySnapshot(s: BoxSnapshot) {
        items.clear(); items.addAll(s.items)
        defects.clear(); defects.addAll(s.defects)
        returns.clear(); returns.addAll(s.returns)
        acts.clear(); acts.addAll(s.acts)
        usedLog.clear(); usedLog.addAll(s.usedLog)
        nextDefectId = s.nextDefectId
        nextReturnId = s.nextReturnId
        nextActNum = s.nextActNum
        nextUsedId = s.nextUsedId
        // стан тепер = правда сервера: невідправлені дельти скидаємо
        clearPending()
    }

    private fun clearPending() {
        dirtyStock.clear(); dirtyDefects.clear(); dirtyReturns.clear()
        dirtyActs.clear(); dirtyUsedLog.clear()
        metaDirty = false
    }

    /** Забрати й повернути невідправлені дельти (викликає ServerState в хуку afterChange). */
    fun drainPendingOps(): List<JsonObject> {
        val ops = buildList {
            if (dirtyStock.isNotEmpty()) add(deltaUpsert("parts_stock", "code", items.filter { it.code in dirtyStock }.map { json.encodeToJsonElement(it) }))
            if (dirtyDefects.isNotEmpty()) add(deltaUpsert("parts_defects", "id", defects.filter { it.id in dirtyDefects }.map { json.encodeToJsonElement(it) }))
            if (dirtyReturns.isNotEmpty()) add(deltaUpsert("parts_returns", "id", returns.filter { it.id in dirtyReturns }.map { json.encodeToJsonElement(it) }))
            if (dirtyActs.isNotEmpty()) add(deltaUpsert("parts_acts", "num", acts.filter { it.num in dirtyActs }.map { json.encodeToJsonElement(it) }))
            if (dirtyUsedLog.isNotEmpty()) add(deltaUpsert("parts_usedlog", "id", usedLog.filter { it.id in dirtyUsedLog }.map { json.encodeToJsonElement(it) }))
            if (metaDirty) add(deltaMeta("partsbox", buildJsonObject {
                put("next_defect_id", nextDefectId)
                put("next_return_id", nextReturnId)
                put("next_act_num", nextActNum)
                put("next_used_id", nextUsedId)
            }))
        }
        clearPending()
        return ops
    }

    fun persist(afterChangeHook: Boolean = true) {
        AfmFiles.write("parts.json", runCatching { json.encodeToString(snapshot()) }.getOrDefault(""))
        if (afterChangeHook) afterChange?.invoke()
    }

    // ---------- прийом товару (ТЗ 6.6) ----------

    /** Прийнята запчастина стає наявністю ящика (об'єднання по коду AFM). */
    fun receive(code: String, name: String, category: String, rootCategory: String, priceUah: Double, qty: Int) {
        if (qty <= 0) return
        val idx = items.indexOfFirst { it.code == code }
        if (idx >= 0) {
            val p = items[idx]
            items[idx] = p.copy(
                stock = p.stock + qty,
                priceUah = if (priceUah > 0) priceUah else p.priceUah,
            )
        } else {
            items.add(
                PartStock(
                    code = code, name = name, category = category, rootCategory = rootCategory,
                    priceUah = priceUah, stock = qty, addedStamp = nowStamp(),
                )
            )
        }
        dirtyStock += code
        persist()
    }

    // ---------- взяти / використано / брак / повернув (ТЗ 6.2–6.3) ----------

    /** Резервування N шт за користувачем: стають «взято X (ім'я)». */
    fun take(code: String, user: String, qty: Int): Boolean {
        if (qty <= 0) return false
        val idx = items.indexOfFirst { it.code == code }
        if (idx < 0) return false
        val p = items[idx]
        if (p.stock < qty) return false
        val newTaken = ArrayList(p.taken)
        val uIdx = newTaken.indexOfFirst { it.user == user }
        if (uIdx >= 0) newTaken[uIdx] = newTaken[uIdx].copy(qty = newTaken[uIdx].qty + qty)
        else newTaken.add(TakenEntry(user, qty))
        items[idx] = p.copy(stock = p.stock - qty, taken = newTaken)
        dirtyStock += code
        persist()
        return true
    }

    /** Використано в ремонті — списання з резерву користувача + запис у журнал використаних. */
    fun markUsed(code: String, user: String, qty: Int, ticket: String = ""): Boolean {
        val idx = items.indexOfFirst { it.code == code }
        if (idx < 0) return false
        val p = items[idx]
        val available = p.taken.firstOrNull { it.user == user }?.qty ?: return false
        val n = minOf(qty, available)
        if (n <= 0) return false
        val newTaken = ArrayList(p.taken)
        val uIdx = newTaken.indexOfFirst { it.user == user }
        if (newTaken[uIdx].qty - n <= 0) newTaken.removeAt(uIdx)
        else newTaken[uIdx] = newTaken[uIdx].copy(qty = newTaken[uIdx].qty - n)
        items[idx] = p.copy(taken = newTaken, usedCount = p.usedCount + n)
        usedLog.add(
            0,
            UsedEntry(id = nextUsedId++, code = code, name = p.name, qty = n, user = user, ticket = ticket, stamp = nowStamp()),
        )
        dirtyStock += code
        dirtyUsedLog += nextUsedId - 1
        metaDirty = true
        persist()
        return true
    }

    /**
     * Повернення раніше використаної позиції (напр. зняли дисплей з апарата по гарантії):
     * «в ящик» — повертається в залишок; «брак» — йде в список браку.
     */
    fun returnUsedToBox(code: String, qty: Int): Boolean {
        val idx = items.indexOfFirst { it.code == code }
        if (idx < 0) return false
        val p = items[idx]
        val n = minOf(qty, p.usedCount)
        if (n <= 0) return false
        items[idx] = p.copy(stock = p.stock + n, usedCount = p.usedCount - n)
        dirtyStock += code
        persist()
        return true
    }

    fun returnUsedAsDefect(code: String, qty: Int, reason: String, comment: String, by: String): Boolean {
        val idx = items.indexOfFirst { it.code == code }
        if (idx < 0) return false
        val p = items[idx]
        val n = minOf(qty, p.usedCount)
        if (n <= 0) return false
        items[idx] = p.copy(usedCount = p.usedCount - n)
        defects.add(
            0,
            PartDefect(
                id = nextDefectId++, code = code, name = p.name, priceUah = p.priceUah,
                qty = n, reason = reason, comment = comment, who = by, stamp = nowStamp(),
            ),
        )
        dirtyStock += code
        dirtyDefects += nextDefectId - 1
        metaDirty = true
        persist()
        return true
    }

    /** Повернув у спільний ящик (резерв знімається). */
    fun returnToBox(code: String, user: String, qty: Int): Boolean {
        val idx = items.indexOfFirst { it.code == code }
        if (idx < 0) return false
        val p = items[idx]
        val available = p.taken.firstOrNull { it.user == user }?.qty ?: return false
        val n = minOf(qty, available)
        if (n <= 0) return false
        val newTaken = ArrayList(p.taken)
        val uIdx = newTaken.indexOfFirst { it.user == user }
        if (newTaken[uIdx].qty - n <= 0) newTaken.removeAt(uIdx)
        else newTaken[uIdx] = newTaken[uIdx].copy(qty = newTaken[uIdx].qty - n)
        items[idx] = p.copy(taken = newTaken, stock = p.stock + n)
        dirtyStock += code
        persist()
        return true
    }

    /** Брак: резерв знімається, позиція йде в список браку (до акта повернення). */
    fun markDefect(code: String, user: String, qty: Int, reason: String, comment: String): Boolean {
        val idx = items.indexOfFirst { it.code == code }
        if (idx < 0) return false
        val p = items[idx]
        val available = p.taken.firstOrNull { it.user == user }?.qty ?: return false
        val n = minOf(qty, available)
        if (n <= 0) return false
        val newTaken = ArrayList(p.taken)
        val uIdx = newTaken.indexOfFirst { it.user == user }
        if (newTaken[uIdx].qty - n <= 0) newTaken.removeAt(uIdx)
        else newTaken[uIdx] = newTaken[uIdx].copy(qty = newTaken[uIdx].qty - n)
        items[idx] = p.copy(taken = newTaken)
        defects.add(
            0,
            PartDefect(
                id = nextDefectId++, code = code, name = p.name, priceUah = p.priceUah,
                qty = n, reason = reason, comment = comment, who = user, stamp = nowStamp(),
            ),
        )
        dirtyStock += code
        dirtyDefects += nextDefectId - 1
        metaDirty = true
        persist()
        return true
    }

    // ---------- повернення без браку («не використано») ----------

    /** Відмічити N шт з ящика на повернення постачальнику (не брак). */
    fun markReturn(code: String, qty: Int, who: String): Boolean {
        if (qty <= 0) return false
        val idx = items.indexOfFirst { it.code == code }
        if (idx < 0) return false
        val p = items[idx]
        val n = minOf(qty, p.stock)
        if (n <= 0) return false
        items[idx] = p.copy(stock = p.stock - n)
        returns.add(
            0,
            PartReturn(
                id = nextReturnId++, code = code, name = p.name, priceUah = p.priceUah,
                qty = n, who = who, stamp = nowStamp(),
            ),
        )
        dirtyStock += code
        dirtyReturns += nextReturnId - 1
        metaDirty = true
        persist()
        return true
    }

    // ---------- брак: акт повернення (внутрішній документ, ТЗ 6.7) ----------

    val openDefects: List<PartDefect> get() = defects.filter { it.isOpen }
    val openReturns: List<PartReturn> get() = returns.filter { it.isOpen }

    /**
     * Створює внутрішній акт повернення з відмічених позицій — окремо «брак»
     * і окремо «не використано». Позиції переходять в історію (actNum);
     * фізично їх відправляють постачальнику, сам факт повернення
     * на сайті AFM адмін підтверджує вручну.
     */
    fun createReturnAct(
        defectRows: List<Pair<PartDefect, Int>>,
        returnRows: List<Pair<PartReturn, Int>>,
        comment: String,
        by: String,
    ): ReturnAct? {
        val dRows = defectRows.filter { it.second > 0 }
        val rRows = returnRows.filter { it.second > 0 }
        if (dRows.isEmpty() && rRows.isEmpty()) return null
        val actItems = buildList {
            dRows.forEach { (d, qty) -> add(ReturnActItem(d.code, d.name, qty, d.priceUah * qty, kind = "брак")) }
            rRows.forEach { (r, qty) -> add(ReturnActItem(r.code, r.name, qty, r.priceUah * qty, kind = "не використано")) }
        }
        val act = ReturnAct(
            num = nextActNum++,
            stamp = nowStamp(),
            month = currentMonthLabel(),
            items = actItems,
            totalUah = actItems.sumOf { it.sumUah },
            by = by,
            comment = comment,
        )
        acts.add(0, act)
        dRows.forEach { (d, _) ->
            val idx = defects.indexOfFirst { it.id == d.id }
            if (idx >= 0) {
                defects[idx] = defects[idx].copy(actNum = act.num)
                dirtyDefects += d.id
            }
        }
        rRows.forEach { (r, _) ->
            val idx = returns.indexOfFirst { it.id == r.id }
            if (idx >= 0) {
                returns[idx] = returns[idx].copy(actNum = act.num)
                dirtyReturns += r.id
            }
        }
        dirtyActs += act.num
        metaDirty = true
        persist()
        return act
    }

    // ---------- підсумки ----------

    val totalPositions: Int get() = items.size
    val totalInBox: Int get() = items.sumOf { it.stock }
    val totalTaken: Int get() = items.sumOf { it.takenTotal }
    val totalUsed: Int get() = items.sumOf { it.usedCount }
    val openDefectsCount: Int get() = openDefects.sumOf { it.qty }
    val openDefectsSumUah: Double get() = openDefects.sumOf { it.priceUah * it.qty }
    val openReturnsCount: Int get() = openReturns.sumOf { it.qty }
    val openReturnsSumUah: Double get() = openReturns.sumOf { it.priceUah * it.qty }

    fun byCode(code: String): PartStock? = items.firstOrNull { it.code == code }

    /** Журнал використаних записів по позиції. */
    fun usedLogFor(code: String): List<UsedEntry> = usedLog.filter { it.code == code }

    // ---------- демо-сід (порожній ящик на першому запуску не показує UI) ----------

    private fun seedDemo() {
        items.addAll(
            listOf(
                PartStock(
                    "89810001", "Дисплей iPhone 12 Pro (оригінал)", "Apple",
                    "Запчастини до мобільних телефонів та планшетів", 2611.0,
                    stock = 2, taken = listOf(TakenEntry("Андрій Кравець", 1)), usedCount = 1,
                    addedStamp = "10.11.26",
                ),
                PartStock(
                    "89810002", "Дисплей Samsung A54", "Samsung",
                    "Запчастини до мобільних телефонів та планшетів", 3517.0,
                    stock = 1, addedStamp = "12.11.26",
                ),
                PartStock(
                    "89810003", "Дисплей iPhone 13 (TFT)", "Apple",
                    "Запчастини до мобільних телефонів та планшетів", 1900.0,
                    stock = 3, addedStamp = "12.11.26",
                ),
                PartStock(
                    "89810004", "АКБ iPhone 12", "Apple",
                    "Запчастини до мобільних телефонів та планшетів", 778.0,
                    stock = 2, taken = listOf(TakenEntry("Оля Мороз", 1)), usedCount = 1,
                    addedStamp = "05.11.26",
                ),
                PartStock(
                    "89810005", "Клей B-7000 50 мл", "Витратники",
                    "Аксесуари до мобільних телефонів", 100.0,
                    stock = 0, usedCount = 3, addedStamp = "05.11.26",
                ),
            )
        )
        usedLog.addAll(
            listOf(
                UsedEntry(
                    id = nextUsedId++, code = "89810001", name = "Дисплей iPhone 12 Pro (оригінал)",
                    qty = 1, user = "Андрій Кравець", ticket = "2418", stamp = "13.11.26 09:41",
                ),
                UsedEntry(
                    id = nextUsedId++, code = "89810004", name = "АКБ iPhone 12",
                    qty = 1, user = "Оля Мороз", ticket = "2417", stamp = "12.11.26 15:02",
                ),
                UsedEntry(
                    id = nextUsedId++, code = "89810005", name = "Клей B-7000 50 мл",
                    qty = 2, user = "Максим Ткачук", ticket = "2413", stamp = "07.11.26 12:20",
                ),
                UsedEntry(
                    id = nextUsedId++, code = "89810005", name = "Клей B-7000 50 мл",
                    qty = 1, user = "Оля Мороз", ticket = "2416", stamp = "10.11.26 14:35",
                ),
            )
        )
        defects.add(
            PartDefect(
                id = nextDefectId++, code = "89820001", name = "Дисплей Samsung A21s",
                priceUah = 850.0, qty = 1, reason = "DOA — не працює з коробки",
                comment = "", who = "Андрій Кравець", stamp = "12.11 09:14",
            )
        )
    }
}

/** «Листопад 2026» для акта повернення. */
fun currentMonthLabel(): String {
    val months = listOf(
        "січень", "лютий", "березень", "квітень", "травень", "червень",
        "липень", "серпень", "вересень", "жовтень", "листопад", "грудень",
    )
    val d = today()
    return "${months[d.monthNumber - 1]} ${d.year}"
}
