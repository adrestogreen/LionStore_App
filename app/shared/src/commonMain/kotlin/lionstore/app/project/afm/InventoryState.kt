package lionstore.app.project.afm

import androidx.compose.runtime.mutableStateListOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.encodeToJsonElement
import lionstore.app.project.ui.nowStamp

/**
 * Інвентаризація магазину: розділи → категорії → записи.
 *
 * Запис — товар (наявність + поставки) або послуга (без кількості й поставок —
 * Перенесення даних, Чистка вірусів тощо). Розділи/категорії/записи створюються
 * з додатку — власна інвентаризація. Персистентність локальна (inventory.json),
 * підключення до сервера — у майбутньому.
 */

@Serializable
data class InvSection(val id: Int, val name: String)

@Serializable
data class InvCategory(val id: Int, val sectionId: Int, val name: String)

/** Запис інвентаризації: товар (кількість, поставки) або послуга (без кількості). */
@Serializable
data class InvItem(
    val id: Int,
    val categoryId: Int,
    val name: String,
    val isService: Boolean = false,
    val qty: Int = 0,
    val price: String = "", // довільним текстом: «250», «від 300 ₴»
    val note: String = "",
)

/** Внесена поставка товару (журнал по запису). */
@Serializable
data class InvDelivery(
    val id: Int,
    val itemId: Int,
    val qty: Int,
    val stamp: String,
    val user: String = "",
    val comment: String = "",
)

/** Знімок інвентаризації: локальний файл, тіло POST /inventory/sync (meta — лічильники id). */
@Serializable
data class InventorySnapshot(
    val sections: List<InvSection> = emptyList(),
    val categories: List<InvCategory> = emptyList(),
    val items: List<InvItem> = emptyList(),
    val deliveries: List<InvDelivery> = emptyList(),
    val meta: InventoryMeta = InventoryMeta(),
)

@Serializable
data class InventoryMeta(
    val nextSectionId: Int = 1,
    val nextCategoryId: Int = 1,
    val nextItemId: Int = 1,
    val nextDeliveryId: Int = 1,
)

object InventoryState {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private var initialized = false

    val sections = mutableStateListOf<InvSection>()
    val categories = mutableStateListOf<InvCategory>()
    val items = mutableStateListOf<InvItem>()
    val deliveries = mutableStateListOf<InvDelivery>()
    private var nextSectionId = 1
    private var nextCategoryId = 1
    private var nextItemId = 1
    private var nextDeliveryId = 1

    /** Хук синку: ServerState ставляє його в режимі сервера — після кожної зміни write-through. */
    var afterChange: (() -> Unit)? = null

    // --- брудні записи для по-записного синку (drainPendingOps → POST /store/apply) ---
    private val dirtySections = LinkedHashSet<Int>()
    private val dirtyCategories = LinkedHashSet<Int>()
    private val dirtyItems = LinkedHashSet<Int>()
    private val dirtyDeliveries = LinkedHashSet<Int>()
    private val removedSections = LinkedHashSet<Int>()
    private val removedCategories = LinkedHashSet<Int>()
    private val removedItems = LinkedHashSet<Int>()
    private val removedDeliveries = LinkedHashSet<Int>()
    private var metaDirty = false

    fun init() {
        if (initialized) return
        initialized = true
        val saved = AfmFiles.read("inventory.json")?.let {
            runCatching { json.decodeFromString<InventorySnapshot>(it) }.getOrNull()
        }
        if (saved != null) {
            applySnapshot(saved)
            persist()
        } else {
            seedDemo()
            persist()
        }
        drainPendingOps() // лід-сід/кеш не шлемо — сервераємо тільки реальні дії
    }

    fun snapshot(): InventorySnapshot = InventorySnapshot(
        sections.toList(), categories.toList(), items.toList(), deliveries.toList(),
        InventoryMeta(nextSectionId, nextCategoryId, nextItemId, nextDeliveryId),
    )

    /** Заміна всього стану знімком (з сервера). Пише локальний кеш без хуку синку. */
    fun loadFrom(s: InventorySnapshot) {
        applySnapshot(s)
        persist(afterChangeHook = false)
    }

    private fun applySnapshot(s: InventorySnapshot) {
        sections.clear(); sections.addAll(s.sections)
        categories.clear(); categories.addAll(s.categories)
        items.clear(); items.addAll(s.items)
        deliveries.clear(); deliveries.addAll(s.deliveries)
        nextSectionId = s.meta.nextSectionId
        nextCategoryId = s.meta.nextCategoryId
        nextItemId = s.meta.nextItemId
        nextDeliveryId = s.meta.nextDeliveryId
        // стан тепер = правда сервера: невідправлені дельти скидаємо
        clearPending()
    }

    private fun clearPending() {
        dirtySections.clear(); dirtyCategories.clear(); dirtyItems.clear(); dirtyDeliveries.clear()
        removedSections.clear(); removedCategories.clear(); removedItems.clear(); removedDeliveries.clear()
        metaDirty = false
    }

    /** Забрати й повернути всі невідправлені дельти (викликає ServerState в хуку afterChange). */
    fun drainPendingOps(): List<JsonObject> {
        val ops = buildList {
            // спершу видалення — щоб видалений запис не воскрес з пізнішого upsert
            if (removedSections.isNotEmpty()) add(deltaDelete("inv_sections", "id", deltaInts(removedSections)))
            if (removedCategories.isNotEmpty()) add(deltaDelete("inv_categories", "id", deltaInts(removedCategories)))
            if (removedItems.isNotEmpty()) add(deltaDelete("inv_items", "id", deltaInts(removedItems)))
            if (removedDeliveries.isNotEmpty()) add(deltaDelete("inv_deliveries", "id", deltaInts(removedDeliveries)))
            if (dirtySections.isNotEmpty()) add(deltaUpsert("inv_sections", "id", sections.filter { it.id in dirtySections }.map { json.encodeToJsonElement(it) }))
            if (dirtyCategories.isNotEmpty()) add(deltaUpsert("inv_categories", "id", categories.filter { it.id in dirtyCategories }.map { json.encodeToJsonElement(it) }))
            if (dirtyItems.isNotEmpty()) add(deltaUpsert("inv_items", "id", items.filter { it.id in dirtyItems }.map { json.encodeToJsonElement(it) }))
            if (dirtyDeliveries.isNotEmpty()) add(deltaUpsert("inv_deliveries", "id", deliveries.filter { it.id in dirtyDeliveries }.map { json.encodeToJsonElement(it) }))
            if (metaDirty) add(deltaMeta("inventory", json.encodeToJsonElement(InventoryMeta(nextSectionId, nextCategoryId, nextItemId, nextDeliveryId))))
        }
        clearPending()
        return ops
    }

    fun persist(afterChangeHook: Boolean = true) {
        AfmFiles.write("inventory.json", runCatching { json.encodeToString(snapshot()) }.getOrDefault(""))
        if (afterChangeHook) afterChange?.invoke()
    }

    /** Стартові дані: розділ «Послуги» з категоріями й послугами майстерні. */
    private fun seedDemo() {
        val services = addSection("Послуги")
        val soft = addCategory(services.id, "Обслуговування")
        val rep = addCategory(services.id, "Ремонт")
        addItem(soft.id, "Перенесення даних", isService = true)
        addItem(soft.id, "Налаштування додатків", isService = true)
        addItem(soft.id, "Чистка вірусів", isService = true)
        addItem(rep.id, "Ремонт дисплейного модуля", isService = true)
    }

    // ---------- довідники для екранів ----------

    fun sectionById(id: Int): InvSection? = sections.firstOrNull { it.id == id }
    fun categoryById(id: Int): InvCategory? = categories.firstOrNull { it.id == id }
    fun itemById(id: Int): InvItem? = items.firstOrNull { it.id == id }

    fun categoriesOf(sectionId: Int): List<InvCategory> = categories.filter { it.sectionId == sectionId }
    fun itemsOf(categoryId: Int): List<InvItem> = items.filter { it.categoryId == categoryId }
    fun deliveriesOf(itemId: Int): List<InvDelivery> = deliveries.filter { it.itemId == itemId }

    fun recordsCount(sectionId: Int): Int {
        val catIds = categoriesOf(sectionId).map { it.id }.toSet()
        return items.count { it.categoryId in catIds }
    }

    // ---------- розділи ----------

    fun addSection(name: String): InvSection {
        val s = InvSection(nextSectionId++, name.trim())
        sections.add(s)
        dirtySections += s.id
        metaDirty = true
        persist()
        return s
    }

    fun renameSection(id: Int, name: String) {
        val i = sections.indexOfFirst { it.id == id }
        if (i >= 0 && name.isNotBlank()) {
            sections[i] = sections[i].copy(name = name.trim())
            dirtySections += id
            persist()
        }
    }

    /** Видалення розділу разом з категоріями, записами й журналом поставок. */
    fun removeSection(id: Int) {
        val catIds = categoriesOf(id).map { it.id }.toSet()
        val itemIds = items.filter { it.categoryId in catIds }.map { it.id }.toSet()
        removedDeliveries += deliveries.filter { it.itemId in itemIds }.map { it.id }
        removedItems += itemIds
        removedCategories += catIds
        removedSections += id
        deliveries.removeAll { it.itemId in itemIds }
        items.removeAll { it.categoryId in catIds }
        categories.removeAll { it.sectionId == id }
        sections.removeAll { it.id == id }
        persist()
    }

    // ---------- категорії ----------

    fun addCategory(sectionId: Int, name: String): InvCategory {
        val c = InvCategory(nextCategoryId++, sectionId, name.trim())
        categories.add(c)
        dirtyCategories += c.id
        metaDirty = true
        persist()
        return c
    }

    fun renameCategory(id: Int, name: String) {
        val i = categories.indexOfFirst { it.id == id }
        if (i >= 0 && name.isNotBlank()) {
            categories[i] = categories[i].copy(name = name.trim())
            dirtyCategories += id
            persist()
        }
    }

    fun removeCategory(id: Int) {
        val itemIds = items.filter { it.categoryId == id }.map { it.id }.toSet()
        removedDeliveries += deliveries.filter { it.itemId in itemIds }.map { it.id }
        removedItems += itemIds
        removedCategories += id
        deliveries.removeAll { it.itemId in itemIds }
        items.removeAll { it.categoryId == id }
        categories.removeAll { it.id == id }
        persist()
    }

    // ---------- записи (товар / послуга) ----------

    fun addItem(
        categoryId: Int, name: String,
        isService: Boolean, price: String = "", qty: Int = 0, note: String = "",
    ): InvItem {
        val it = InvItem(
            id = nextItemId++, categoryId = categoryId, name = name.trim(),
            isService = isService, price = price.trim(), note = note.trim(),
            qty = if (isService) 0 else qty,
        )
        items.add(it)
        dirtyItems += it.id
        metaDirty = true
        persist()
        return it
    }

    fun editItem(id: Int, name: String, price: String, note: String) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0 && name.isNotBlank()) {
            items[i] = items[i].copy(name = name.trim(), price = price.trim(), note = note.trim())
            dirtyItems += id
            persist()
        }
    }

    fun removeItem(id: Int) {
        removedDeliveries += deliveries.filter { it.itemId == id }.map { it.id }
        removedItems += id
        deliveries.removeAll { it.itemId == id }
        items.removeAll { it.id == id }
        persist()
    }

    /** Внесення поставки: наявність товару зростає, запис додається в журнал. */
    fun receiveDelivery(itemId: Int, qty: Int, comment: String = "", user: String = "") {
        if (qty <= 0) return
        val i = items.indexOfFirst { it.id == itemId }
        if (i < 0 || items[i].isService) return
        items[i] = items[i].copy(qty = items[i].qty + qty)
        val d = InvDelivery(
            id = nextDeliveryId++, itemId = itemId, qty = qty,
            stamp = nowStamp(), user = user, comment = comment.trim(),
        )
        deliveries.add(d)
        dirtyItems += itemId
        dirtyDeliveries += d.id
        metaDirty = true
        persist()
    }
}
