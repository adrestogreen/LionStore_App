package lionstore.app.project.afm

import androidx.compose.runtime.mutableStateListOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import lionstore.app.project.ui.nowStamp
import lionstore.app.project.ui.phoneLast9

/**
 * Продажі магазину (ТЗ 30.11): кошик → чек → статистика → покупки в клієнті.
 *
 * Чек — знімок продажу: позиції з ціною на момент продажу (знижка/надбавка
 * на позицію в ₴ або %), гарантія кожного товару, продавець (один на чек або
 * по-товарному), тип оплати (готівка/картка/змішано з розділенням сум),
 * телефон клієнта — для прив'язки покупок до клієнтської бази.
 *
 * Залишки каталогу списуються при оформленні (CatalogState.subtractStock).
 * Друк чека — окремий фінальний етап (ТЗ 29.11), тут його немає.
 *
 * Персистентність: локальний receipts.json + колекція сервера receipts
 * (тільки insert — чеки не редагуються і не видаляються).
 */

@Serializable
data class ReceiptItem(
    val itemId: Int = 0,            // id товару каталогу (0 — товар видалено з каталогу)
    val name: String,
    val brand: String = "",
    val spec: String = "",          // знімок специфікацій «Тип зʼєднання: Type-C · Колір: чорний»
    val qty: Int = 1,
    val origPrice: Int = 0,         // ціна каталогу за штуку на момент продажу
    val unitPrice: Int = 0,         // ціна продажу за штуку (після знижки/надбавки)
    val adjustLabel: String = "",   // «знижка 50 ₴/шт» / «надбавка 10 %» — для показу
    val warrantyMonths: Int = 0,    // 0 — без гарантії; 1/3/12/24/60
    val seller: String = "",        // касир позиції (по-товарному; «» → продавець чека)
)

@Serializable
data class Receipt(
    val id: Int,
    val stamp: String,              // «30.11.26 14:05»
    val items: List<ReceiptItem> = emptyList(),
    val subtotal: Int = 0,          // сума позицій до коригування чека
    val adjustLabel: String = "",   // «знижка 30 ₴ на чек»
    val total: Int = 0,             // до сплати
    val payment: String = "cash",   // cash | card | mixed
    val cashAmount: Int = 0,
    val cardAmount: Int = 0,
    val seller: String = "",        // касир чека (якщо один на все)
    val phone: String = "",         // телефон клієнта (прив'язка покупок)
    val clientName: String = "",
)

object ReceiptState {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private const val FILE = "receipts.json"
    private var initialized = false

    val receipts = mutableStateListOf<Receipt>()

    /** Хук синку: ServerState ставить його в режимі сервера — після кожного продажу write-through. */
    var afterChange: (() -> Unit)? = null

    private val dirtyReceipts = LinkedHashSet<Int>()

    @Serializable
    data class ReceiptSnapshot(val receipts: List<Receipt> = emptyList())

    fun init() {
        if (initialized) return
        initialized = true
        val saved = AfmFiles.read(FILE)?.let {
            runCatching { json.decodeFromString<ReceiptSnapshot>(it) }.getOrNull()
        }
        if (saved != null) {
            applySnapshot(saved)
            persist()
        } else {
            persist()
        }
        drainPendingOps() // кеш не шлемо — сервераємо тільки реальні продажі
    }

    fun snapshot(): ReceiptSnapshot = ReceiptSnapshot(receipts.toList())

    /** Заміна всього стану знімком (з сервера). Пише локальний кеш без хуку синку. */
    fun loadFrom(s: ReceiptSnapshot) {
        applySnapshot(s)
        persist(afterChangeHook = false)
    }

    private fun applySnapshot(s: ReceiptSnapshot) {
        receipts.clear()
        receipts.addAll(s.receipts)
        clearPending()
    }

    private fun clearPending() {
        dirtyReceipts.clear()
    }

    /** Невідправлені продажі (викликає ServerState в хуку afterChange). */
    fun drainPendingOps(): List<JsonObject> {
        val ops = if (dirtyReceipts.isEmpty()) emptyList()
        else listOf(deltaInsert("receipts", receipts.filter { it.id in dirtyReceipts }.map { json.encodeToJsonElement(it) }))
        clearPending()
        return ops
    }

    fun persist(afterChangeHook: Boolean = true) {
        AfmFiles.write(FILE, runCatching { json.encodeToString(snapshot()) }.getOrDefault(""))
        if (afterChangeHook) afterChange?.invoke()
    }

    fun nextReceiptId(): Int = (receipts.maxOfOrNull { it.id } ?: 1000) + 1

    fun addReceipt(r: Receipt) {
        receipts.add(0, r)
        dirtyReceipts += r.id
        persist()
    }

    fun receiptById(id: Int): Receipt? = receipts.firstOrNull { it.id == id }

    /** Чеки клієнта за телефоном — прив'язка покупок до клієнтської бази (ТЗ 30.11). */
    fun receiptsOfPhone(phone: String): List<Receipt> {
        val key = phoneLast9(phone)
        if (key.length < 9) return emptyList()
        return receipts.filter { phoneLast9(it.phone) == key }
    }
}

// ---------- кошик (тимчасовий: живе в сесії, «якщо вийти — зникає», кнопка «Очистити») ----------

/**
 * Лінія кошика: знімок товару каталогу + кількість + коригування ціни
 * (знижка/надбавка в ₴ або % — на штуку, тільки для цього кошика,
 * не для каталогу) + гарантія + продавець позиції.
 */
data class CartLine(
    val lineId: Int,
    val itemId: Int,
    val name: String,
    val brand: String = "",
    val spec: String = "",
    val listPrice: Int = 0,       // ціна каталогу за штуку
    val qty: Int = 1,
    val adjustKind: Int = 0,      // 0 — немає · 1 — знижка · 2 — надбавка
    val adjustType: Int = 0,      // 0 — ₴ · 1 — %
    val adjustValue: Int = 0,
    val warrantyMonths: Int = 0,
    val seller: String = "",      // касир позиції (режим «по-товарному»); «» → касир чека
) {
    /** Ціна продажу за штуку — після знижки/надбавки. */
    val unitPrice: Int
        get() = when {
            adjustKind == 0 -> listPrice
            adjustType == 1 -> (listPrice + listPrice * (if (adjustKind == 1) -adjustValue else adjustValue) / 100).coerceAtLeast(0)
            else -> (listPrice + if (adjustKind == 1) -adjustValue else adjustValue).coerceAtLeast(0)
        }

    /** «знижка 50 ₴/шт» / «надбавка 10 %» — для показу в кошику і чеку. */
    val adjustLabel: String
        get() = when {
            adjustKind == 0 -> ""
            adjustType == 1 -> "${if (adjustKind == 1) "знижка" else "надбавка"} $adjustValue %"
            else -> "${if (adjustKind == 1) "знижка" else "надбавка"} $adjustValue ₴/шт"
        }

    val lineTotal: Int get() = unitPrice * qty
}

object CartState {
    private var nextLineId = 1
    val lines = mutableStateListOf<CartLine>()

    val positions: Int get() = lines.size
    val itemsCount: Int get() = lines.sumOf { it.qty }
    val subtotal: Int get() = lines.sumOf { it.lineTotal }

    /** +1 штуки товару в кошик (лінія того ж товару росте, ціна лишається скоригованою). */
    fun add(item: CatalogItem) {
        val idx = lines.indexOfFirst { it.itemId == item.id }
        if (idx >= 0) {
            lines[idx] = lines[idx].copy(qty = lines[idx].qty + 1)
        } else {
            lines.add(
                CartLine(
                    lineId = nextLineId++, itemId = item.id,
                    name = item.name, brand = item.brand,
                    spec = item.attrs.entries.filter { it.value.isNotBlank() }
                        .joinToString(" · ") { "${it.key}: ${it.value}" },
                    listPrice = item.price, qty = 1,
                    warrantyMonths = item.warrantyMonths,
                ),
            )
        }
    }

    /** −1 штуки; остання — лінія зникає. */
    fun minus(itemId: Int) {
        val idx = lines.indexOfFirst { it.itemId == itemId }
        if (idx >= 0) {
            val l = lines[idx]
            if (l.qty <= 1) lines.removeAt(idx) else lines[idx] = l.copy(qty = l.qty - 1)
        }
    }

    fun update(lineId: Int, transform: (CartLine) -> CartLine) {
        val idx = lines.indexOfFirst { it.lineId == lineId }
        if (idx >= 0) lines[idx] = transform(lines[idx])
    }

    fun qtyOf(itemId: Int): Int = lines.firstOrNull { it.itemId == itemId }?.qty ?: 0

    fun remove(lineId: Int) {
        lines.removeAll { it.lineId == lineId }
    }

    fun clear() {
        lines.clear()
    }
}
