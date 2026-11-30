package lionstore.app.project.afm

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import lionstore.app.project.ui.nowStamp

/**
 * Каталог товарів магазину: Розділ → Категорія → Товар (ТЗ 29.11).
 *
 * Розділ має список ХАРАКТЕРИСТИК (бренд, метраж, тип зʼєднання…), які власник
 * створює сам у додатку; у товарі — значення цих характеристик. Панель фільтрів
 * розділу будується автоматично з характеристик, тож нова характеристика
 * одразу стає фільтром без змін у коді.
 *
 * Товар: назва, бренд, ціна, залишок, гарантія (внутрішня магазину / від бренду
 * + строк у місцях), послуга — без кількості й гарантії.
 * Дисплеї — не товар (це послуга), тому в стартових розділах їх немає.
 *
 * Персистентність: локальний shop_catalog.json + колекції сервера
 * cat_sections / cat_categories / cat_items (дельта-синк POST /store/apply).
 * Файл catalog.json зайнятий кешем прайсу AFM — тому інша назва.
 */

/** Розділ каталогу. icon — ключ іконки («smartphone», «cable»…) для картки в стилі каталогу. */
@Serializable
data class CatalogSection(
    val id: Int,
    val name: String,
    val attrs: List<String> = emptyList(),
    val icon: String = "",
)

@Serializable
data class CatalogCategory(val id: Int, val sectionId: Int, val name: String)

/** Товар/послуга каталогу. Гарантія: warrantyKind «internal» (магазину) або «brand» (від бренду). */
@Serializable
data class CatalogItem(
    val id: Int,
    val sectionId: Int,
    val categoryId: Int? = null,
    val name: String,
    val brand: String = "",
    val price: Int = 0,          // 0 — не вказано
    val qty: Int = 0,
    val isService: Boolean = false,
    val warrantyKind: String = "",
    val warrantyMonths: Int = 0,
    val attrs: Map<String, String> = emptyMap(),
    val note: String = "",
    val updated: String = "",
)

/** Знімок каталогу: локальний файл shop_catalog.json, тіло POST /catalog/sync (meta — лічильники id). */
@Serializable
data class CatalogSnapshot(
    val sections: List<CatalogSection> = emptyList(),
    val categories: List<CatalogCategory> = emptyList(),
    val items: List<CatalogItem> = emptyList(),
    val meta: CatalogMeta = CatalogMeta(),
)

@Serializable
data class CatalogMeta(
    val nextSectionId: Int = 1,
    val nextCategoryId: Int = 1,
    val nextItemId: Int = 1,
)

object CatalogState {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private const val FILE = "shop_catalog.json"
    private var initialized = false

    val sections = mutableStateListOf<CatalogSection>()
    val categories = mutableStateListOf<CatalogCategory>()
    val items = mutableStateListOf<CatalogItem>()
    private var nextSectionId = 1
    private var nextCategoryId = 1
    private var nextItemId = 1

    /** Лічильник мутацій даних — remember-ключ для списків/фільтрів, щоб
     *  перерахунок не виконувався на кожну рекомпозицію (швидкість фільтрів). */
    var dataVersion by mutableIntStateOf(0); private set

    /** Хук синку: ServerState ставить його в режимі сервера — після кожної зміни write-through. */
    var afterChange: (() -> Unit)? = null

    // --- брудні записи для по-записного синку (drainPendingOps → POST /store/apply) ---
    private val dirtySections = LinkedHashSet<Int>()
    private val dirtyCategories = LinkedHashSet<Int>()
    private val dirtyItems = LinkedHashSet<Int>()
    private val removedSections = LinkedHashSet<Int>()
    private val removedCategories = LinkedHashSet<Int>()
    private val removedItems = LinkedHashSet<Int>()
    private var metaDirty = false

    fun init() {
        if (initialized) return
        initialized = true
        val saved = AfmFiles.read(FILE)?.let {
            runCatching { json.decodeFromString<CatalogSnapshot>(it) }.getOrNull()
        }
        if (saved != null) {
            applySnapshot(saved)
            persist()
        } else {
            seedStarter()
            persist()
        }
        drainPendingOps() // сід не шлемо — сервераємо тільки реальні дії
    }

    fun snapshot(): CatalogSnapshot = CatalogSnapshot(
        sections.toList(), categories.toList(), items.toList(),
        CatalogMeta(nextSectionId, nextCategoryId, nextItemId),
    )

    /** Заміна всього стану знімком (з сервера). Пише локальний кеш без хуку синку. */
    fun loadFrom(s: CatalogSnapshot) {
        applySnapshot(s)
        persist(afterChangeHook = false)
    }

    private fun applySnapshot(s: CatalogSnapshot) {
        sections.clear(); sections.addAll(s.sections)
        categories.clear(); categories.addAll(s.categories)
        items.clear(); items.addAll(s.items)
        nextSectionId = s.meta.nextSectionId
        nextCategoryId = s.meta.nextCategoryId
        nextItemId = s.meta.nextItemId
        clearPending()
    }

    private fun clearPending() {
        dirtySections.clear(); dirtyCategories.clear(); dirtyItems.clear()
        removedSections.clear(); removedCategories.clear(); removedItems.clear()
        metaDirty = false
    }

    /** Забрати й повернути всі невідправлені дельти (викликає ServerState в хуку afterChange). */
    fun drainPendingOps(): List<JsonObject> {
        val ops = buildList {
            // спершу видалення — щоб видалений запис не воскрес з пізнішого upsert
            if (removedSections.isNotEmpty()) add(deltaDelete("cat_sections", "id", deltaInts(removedSections)))
            if (removedCategories.isNotEmpty()) add(deltaDelete("cat_categories", "id", deltaInts(removedCategories)))
            if (removedItems.isNotEmpty()) add(deltaDelete("cat_items", "id", deltaInts(removedItems)))
            if (dirtySections.isNotEmpty()) add(deltaUpsert("cat_sections", "id", sections.filter { it.id in dirtySections }.map { json.encodeToJsonElement(it) }))
            if (dirtyCategories.isNotEmpty()) add(deltaUpsert("cat_categories", "id", categories.filter { it.id in dirtyCategories }.map { json.encodeToJsonElement(it) }))
            if (dirtyItems.isNotEmpty()) add(deltaUpsert("cat_items", "id", items.filter { it.id in dirtyItems }.map { json.encodeToJsonElement(it) }))
            if (metaDirty) add(deltaMeta("catalog", json.encodeToJsonElement(CatalogMeta(nextSectionId, nextCategoryId, nextItemId))))
        }
        clearPending()
        return ops
    }

    fun persist(afterChangeHook: Boolean = true) {
        dataVersion++
        AfmFiles.write(FILE, runCatching { json.encodeToString(snapshot()) }.getOrDefault(""))
        if (afterChangeHook) afterChange?.invoke()
    }

    /** Стартові розділи (ТЗ 29.11) з категоріями — товари власник додає сам. */
    private fun seedStarter() {
        phones()
        laptops()
        tablets()
        chargers()
        cables()
        routers()
        glass()
        cases()
        speakers()
        headphones()
        light()
        auto()
        pc()
        servicesSection()
    }

    private fun phones() {
        val s = addSection(
            "Телефони",
            listOf("Бренд", "Лінійка", "Памʼять", "Блок", "Регіон", "Стан"),
        )
        addCategory(s.id, "Смартфони нові")
        addCategory(s.id, "Броньовані")
        addCategory(s.id, "Вживані")
        addCategory(s.id, "Кнопкові")
    }

    private fun laptops() {
        val s = addSection("Ноутбуки", listOf("Бренд", "Діагональ", "Процесор", "Памʼять"))
        addCategory(s.id, "Нові")
        addCategory(s.id, "Вживані")
    }

    private fun tablets() {
        addSection("Планшети", listOf("Бренд", "Памʼять"))
    }

    private fun chargers() {
        val s = addSection("Зарядні пристрої", listOf("Бренд", "Потужність", "Порти"))
        addCategory(s.id, "МЗП · мережеві")
        addCategory(s.id, "АЗП · автомобільні")
        addCategory(s.id, "Зарядні станції")
        addCategory(s.id, "Блоки живлення")
    }

    private fun cables() {
        addSection("Кабелі", listOf("Тип зʼєднання", "Бренд", "Метраж", "Пропускна здатність"))
    }

    private fun routers() {
        addSection("Роутери", listOf("Бренд", "Стандарт Wi-Fi", "Швидкість"))
    }

    private fun glass() {
        addSection("Захисне скло", listOf("Бренд", "Модель", "Тип скла", "Регіон", "Міцність", "Дружить з"))
    }

    private fun cases() {
        val s = addSection("Чохли", listOf("Модель телефона", "Колір"))
        addCategory(s.id, "Чохол")
        addCategory(s.id, "Бампер")
        addCategory(s.id, "Книжка")
    }

    private fun speakers() {
        addSection("Колонки", listOf("Бренд", "Потужність"))
    }

    private fun headphones() {
        val s = addSection("Навушники", listOf("Бренд", "Тип"))
        addCategory(s.id, "TWS")
        addCategory(s.id, "Повнорозмірні")
        addCategory(s.id, "Ігрові")
    }

    private fun light() {
        val s = addSection("Освітлення", listOf("Тип", "Живлення"))
        addCategory(s.id, "Лампи")
        addCategory(s.id, "LED")
        addCategory(s.id, "Сонячні")
    }

    private fun auto() {
        val s = addSection("Авто", listOf("Бренд", "Модель авто"))
        addCategory(s.id, "Магнітоли")
        addCategory(s.id, "Тримачі")
    }

    private fun pc() {
        val s = addSection("ПК та периферія", listOf("Бренд", "Обʼєм"))
        addCategory(s.id, "Периферія")
        addCategory(s.id, "Збірка ПК")
        addCategory(s.id, "SSD")
        addCategory(s.id, "Жорсткі диски")
    }

    private fun servicesSection() {
        addSection("Послуги", listOf("Тип"))
    }

    // ---------- довідники для екранів ----------

    fun sectionById(id: Int): CatalogSection? = sections.firstOrNull { it.id == id }
    fun categoryById(id: Int?): CatalogCategory? = id?.let { categories.firstOrNull { c -> c.id == it } }
    fun itemById(id: Int): CatalogItem? = items.firstOrNull { it.id == id }

    fun categoriesOf(sectionId: Int): List<CatalogCategory> = categories.filter { it.sectionId == sectionId }
    fun itemsOf(sectionId: Int): List<CatalogItem> = items.filter { it.sectionId == sectionId }
    fun itemCount(sectionId: Int): Int = itemsOf(sectionId).size
    fun services(): List<CatalogItem> = items.filter { it.isService }

    /** Глобальний пошук товарів: назва, бренд, значення характеристик, примітка. */
    fun searchItems(q: String): List<CatalogItem> {
        val query = q.trim().lowercase()
        if (query.isEmpty()) return emptyList()
        return items.filter { item ->
            val haystack = buildString {
                append(item.name.lowercase())
                append(' '); append(item.brand.lowercase())
                append(' '); append(item.note.lowercase())
                item.attrs.values.forEach { append(' '); append(it.lowercase()) }
            }
            haystack.contains(query)
        }
    }

    /** Значення характеристики по всіх товарах розділу (для авто-фільтрів). */
    fun attributeValues(sectionId: Int, attr: String): List<String> =
        itemsOf(sectionId).mapNotNull { it.attrs[attr]?.takeIf { v -> v.isNotBlank() } }.distinct().sorted()

    /** Спільний фільтр розділу: категорія + значення характеристик + ціна від/до. */
    fun filteredItems(
        sectionId: Int,
        categoryId: Int?,
        attrFilters: Map<String, Set<String>>,
        priceMin: Int?,
        priceMax: Int?,
    ): List<CatalogItem> = itemsOf(sectionId).filter { item ->
        val catOk = categoryId == null || item.categoryId == categoryId
        val attrOk = attrFilters.all { (attr, values) -> values.contains(item.attrs[attr]) }
        val priceOk = (priceMin == null || item.price >= priceMin) && (priceMax == null || item.price <= priceMax)
        catOk && attrOk && priceOk
    }

    // ---------- розділи ----------

    fun addSection(name: String, attrs: List<String> = emptyList(), icon: String = ""): CatalogSection {
        val s = CatalogSection(nextSectionId++, name.trim(), attrs, icon)
        sections.add(s)
        dirtySections += s.id
        metaDirty = true
        persist()
        return s
    }

    /** Назва + іконка + характеристики розділу (нова характеристика одразу стає фільтром). */
    fun updateSection(id: Int, name: String, attrs: List<String>, icon: String) {
        val i = sections.indexOfFirst { it.id == id }
        if (i >= 0 && name.isNotBlank()) {
            sections[i] = sections[i].copy(
                name = name.trim(),
                attrs = attrs.map { it.trim() }.filter { it.isNotBlank() },
                icon = icon,
            )
            dirtySections += id
            persist()
        }
    }

    /** Видалення розділу разом з категоріями й товарами. */
    fun removeSection(id: Int) {
        val catIds = categoriesOf(id).map { it.id }.toSet()
        removedItems += items.filter { it.sectionId == id || it.categoryId in catIds }.map { it.id }
        removedCategories += catIds
        removedSections += id
        items.removeAll { it.sectionId == id || it.categoryId in catIds }
        categories.removeAll { it.sectionId == id }
        sections.removeAll { it.id == id }
        persist()
    }

    // ---------- категорії ----------

    fun addCategory(sectionId: Int, name: String): CatalogCategory {
        val c = CatalogCategory(nextCategoryId++, sectionId, name.trim())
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

    /** Видалення категорії: товари лишаються в розділі, втрачаючи категорію. */
    fun removeCategory(id: Int) {
        removedCategories += id
        val affected = items.filter { it.categoryId == id }
        affected.forEach { item ->
            val i = items.indexOf(item)
            items[i] = item.copy(categoryId = null)
            dirtyItems += item.id
        }
        categories.removeAll { it.id == id }
        persist()
    }

    // ---------- товари ----------

    fun addItem(
        sectionId: Int, categoryId: Int?, name: String, brand: String = "",
        price: Int = 0, qty: Int = 0, isService: Boolean = false,
        warrantyKind: String = "", warrantyMonths: Int = 0,
        attrs: Map<String, String> = emptyMap(), note: String = "",
    ): CatalogItem {
        val it = CatalogItem(
            id = nextItemId++, sectionId = sectionId, categoryId = categoryId,
            name = name.trim(), brand = brand.trim(), price = price,
            qty = if (isService) 0 else qty, isService = isService,
            warrantyKind = if (isService) "" else warrantyKind,
            warrantyMonths = if (isService) 0 else warrantyMonths,
            attrs = attrs.filterValues { it.isNotBlank() }, note = note.trim(),
            updated = nowStamp(),
        )
        items.add(it)
        dirtyItems += it.id
        metaDirty = true
        persist()
        return it
    }

    fun editItem(
        id: Int, categoryId: Int?, name: String, brand: String,
        price: Int, qty: Int, isService: Boolean,
        warrantyKind: String, warrantyMonths: Int,
        attrs: Map<String, String>, note: String,
    ) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0 && name.isNotBlank()) {
            items[i] = items[i].copy(
                categoryId = categoryId, name = name.trim(), brand = brand.trim(), price = price,
                qty = if (isService) 0 else qty, isService = isService,
                warrantyKind = if (isService) "" else warrantyKind,
                warrantyMonths = if (isService) 0 else warrantyMonths,
                attrs = attrs.filterValues { it.isNotBlank() }, note = note.trim(),
                updated = nowStamp(),
            )
            dirtyItems += id
            persist()
        }
    }

    fun removeItem(id: Int) {
        removedItems += id
        items.removeAll { it.id == id }
        persist()
    }

    /** Списання залишку при продажу (ТЗ 30.11); може стати відʼємним — видно янтарним. */
    fun subtractStock(itemId: Int, qty: Int) {
        if (qty <= 0) return
        val i = items.indexOfFirst { it.id == itemId }
        if (i >= 0 && !items[i].isService) {
            items[i] = items[i].copy(qty = items[i].qty - qty)
            dirtyItems += itemId
            persist()
        }
    }
}
