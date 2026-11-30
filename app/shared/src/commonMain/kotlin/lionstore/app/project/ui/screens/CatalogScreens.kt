package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cable
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Tablet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lionstore.app.project.NavState
import lionstore.app.project.afm.CartState
import lionstore.app.project.afm.CatalogCategory
import lionstore.app.project.afm.CatalogItem
import lionstore.app.project.afm.CatalogSection
import lionstore.app.project.afm.CatalogState
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Chip
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.DropdownField
import lionstore.app.project.ui.IconGhostBtn
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.Pill2Button
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.RoundIconBtn
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.Segmented
import lionstore.app.project.ui.Selected
import lionstore.app.project.ui.StepQty
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nunitoFamily
import lionstore.app.project.ui.plural
import lionstore.app.project.ui.uah

// ---------- допоміжне ----------

/** «12 міс · внутрішня» / «12 міс · від бренду» або null — гарантії немає. */
private fun warrantyLabel(item: CatalogItem): String? = when (item.warrantyKind) {
    "internal" -> if (item.warrantyMonths > 0) "${item.warrantyMonths} міс · внутрішня" else "внутрішня"
    "brand" -> if (item.warrantyMonths > 0) "${item.warrantyMonths} міс · від бренду" else "від бренду"
    else -> null
}

/** Іконки розділів каталогу (ключ → вектор): вибираються вручну або підбираються за назвою. */
internal val catalogIcons: List<Pair<String, ImageVector>> = listOf(
    "smartphone" to Icons.Rounded.Smartphone,
    "laptop" to Icons.Rounded.Laptop,
    "tablet" to Icons.Rounded.Tablet,
    "battery" to Icons.Rounded.BatteryChargingFull,
    "cable" to Icons.Rounded.Cable,
    "router" to Icons.Rounded.Router,
    "shield" to Icons.Rounded.Security,
    "speaker" to Icons.Rounded.Speaker,
    "headphones" to Icons.Rounded.Headphones,
    "lightbulb" to Icons.Rounded.Lightbulb,
    "car" to Icons.Rounded.DirectionsCar,
    "computer" to Icons.Rounded.Computer,
    "memory" to Icons.Rounded.Memory,
    "build" to Icons.Rounded.Build,
    "store" to Icons.Rounded.Storefront,
)

/** Іконка розділу: вибрана вручну → за назвою розділу → універсальна. */
internal fun catalogIcon(section: CatalogSection): ImageVector {
    catalogIcons.firstOrNull { it.first == section.icon }?.let { return it.second }
    val n = section.name.lowercase()
    return when {
        "телефон" in n -> Icons.Rounded.Smartphone
        "ноутбук" in n -> Icons.Rounded.Laptop
        "планшет" in n -> Icons.Rounded.Tablet
        "заряд" in n -> Icons.Rounded.BatteryChargingFull
        "кабел" in n -> Icons.Rounded.Cable
        "роутер" in n -> Icons.Rounded.Router
        "скл" in n -> Icons.Rounded.Security
        "колонк" in n -> Icons.Rounded.Speaker
        "навушник" in n -> Icons.Rounded.Headphones
        "освітл" in n || "ламп" in n -> Icons.Rounded.Lightbulb
        "авто" in n || "магнітол" in n -> Icons.Rounded.DirectionsCar
        "пк" in n || "перифер" in n || "комп" in n -> Icons.Rounded.Computer
        "пам" in n || "ssd" in n || "диск" in n -> Icons.Rounded.Memory
        "послуг" in n -> Icons.Rounded.Build
        else -> Icons.Rounded.Storefront
    }
}

/** Рядок товару у списках: назва · бренд, ціна · гарантія, значення характеристик, залишок/послуга.
 *  cart = true → праворуч ± в кошик замість шеврона (вибір товарів на продаж — ТЗ 30.11). */
@Composable
fun CatalogItemRow(item: CatalogItem, cart: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (item.brand.isNotBlank()) "${item.name} · ${item.brand}" else item.name,
                    fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.onBg,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val line = listOfNotNull(
                    if (item.price > 0) uah(item.price) else null,
                    warrantyLabel(item),
                ).joinToString(" · ")
                if (line.isNotEmpty()) {
                    Text(line, fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright, modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (item.isService) {
                Badge("послуга", C.neuBg, C.neuTx)
            } else {
                Badge(
                    "${item.qty} шт",
                    if (item.qty > 0) C.blueBg else C.amberBg,
                    if (item.qty > 0) C.blueTx else C.amber,
                )
            }
            if (cart && !item.isService) {
                val inCart = CartState.qtyOf(item.id)
                if (inCart == 0) {
                    Icon(
                        Icons.Rounded.AddCircle, contentDescription = "В корзину", tint = C.accBright,
                        modifier = Modifier.size(26.dp).clickable { CartState.add(item) },
                    )
                } else {
                    StepQty(
                        inCart, qtyColor = C.accBright,
                        onMinus = { CartState.minus(item.id) },
                        onPlus = { CartState.add(item) },
                    )
                }
            } else {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(16.dp))
            }
        }
        val attrLine = item.attrs.entries
            .filter { it.value.isNotBlank() }
            .joinToString(" · ") { "${it.key}: ${it.value}" }
        if (attrLine.isNotEmpty()) {
            Text(
                attrLine, fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                modifier = Modifier.padding(top = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Простий діалог введення назви (створити розділ/категорію каталогу). */
@Composable
fun ShopNameInputDialog(
    title: String,
    label: String,
    initial: String = "",
    placeholder: String? = null,
    confirmLabel: String = "Створити",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text(title, fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
        text = { InputField(label, value, { value = it }, placeholder) },
        confirmButton = {
            DialogTextBtn(confirmLabel, accent = true, enabled = value.isNotBlank()) {
                if (value.isNotBlank()) onConfirm(value)
            }
        },
        dismissButton = { DialogTextBtn("Скасувати") { onDismiss() } },
    )
}

/**
 * Редактор товару/послуги каталогу: назва, категорія, бренд, ціна, залишок,
 * гарантія (внутрішня / від бренду + строк), характеристики розділу, примітка.
 * sectionPicker = true (для послуг) — спершу вибір розділу.
 */
@Composable
private fun CatalogItemDialog(
    title: String,
    section: CatalogSection,
    initial: CatalogItem? = null,
    presetService: Boolean = false,
    sectionPicker: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (
        sectionId: Int, categoryId: Int?, name: String, brand: String,
        price: Int, qty: Int, isService: Boolean,
        warrantyKind: String, warrantyMonths: Int, attrs: Map<String, String>, note: String,
    ) -> Unit,
) {
    val sections = CatalogState.sections
    var selSectionIdx by remember { mutableStateOf(sections.indexOfFirst { it.id == section.id }.coerceAtLeast(0)) }
    val activeSection = if (sectionPicker && sections.isNotEmpty()) sections[selSectionIdx.coerceIn(0, sections.lastIndex)] else section
    val cats = CatalogState.categoriesOf(activeSection.id)

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var brand by remember { mutableStateOf(initial?.brand ?: "") }
    var priceText by remember { mutableStateOf(if ((initial?.price ?: 0) > 0) initial!!.price.toString() else "") }
    var qtyText by remember { mutableStateOf(if ((initial?.qty ?: 0) > 0) initial!!.qty.toString() else "") }
    var isService by remember { mutableStateOf(initial?.isService ?: presetService) }
    var warrantyIdx by remember {
        mutableStateOf(
            when (initial?.warrantyKind) {
                "internal" -> 1
                "brand" -> 2
                else -> 0
            },
        )
    }
    var monthsText by remember { mutableStateOf(if ((initial?.warrantyMonths ?: 0) > 0) initial!!.warrantyMonths.toString() else "") }
    var catIdx by remember {
        mutableStateOf(
            initial?.categoryId?.let { id -> cats.indexOfFirst { it.id == id } + 1 }?.coerceAtLeast(0) ?: 0,
        )
    }
    var attrs by remember { mutableStateOf(initial?.attrs ?: emptyMap()) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    val warrantyKinds = listOf("", "internal", "brand")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text(title, fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (sectionPicker && sections.isNotEmpty()) {
                    DropdownField(
                        "РОЗДІЛ", sections.map { it.name }, selSectionIdx.coerceIn(0, sections.lastIndex),
                    ) { selSectionIdx = it }
                }
                InputField("НАЗВА", name, { name = it }, placeholder = "напр. Кабель USB-C Baseus 1м")
                if (cats.isNotEmpty()) {
                    DropdownField("КАТЕГОРІЯ", listOf("— без категорії —") + cats.map { it.name }, catIdx.coerceIn(0, cats.lastIndex + 1)) { catIdx = it }
                }
                InputField("БРЕНД", brand, { brand = it }, placeholder = "напр. Baseus")
                InputField("ЦІНА (₴)", priceText, { priceText = it }, placeholder = "0", numeric = true)
                Row(
                    Modifier.fillMaxWidth().clickable { isService = !isService },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = isService,
                        onCheckedChange = { isService = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = C.accBright,
                            checkmarkColor = C.onAccBright,
                            uncheckedColor = C.muted,
                        ),
                    )
                    Text("Послуга — без кількості і гарантії", fontFamily = monoFamily(), fontSize = 12.sp, color = C.bodyTx)
                }
                if (!isService) {
                    InputField("ЗАЛИШОК, шт", qtyText, { qtyText = it }, placeholder = "0", numeric = true)
                    Text(
                        "ГАРАНТІЯ",
                        fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                    )
                    Segmented(listOf("Немає", "Внутрішня", "Від бренду"), warrantyIdx) { warrantyIdx = it }
                    if (warrantyIdx > 0) {
                        InputField("СТРОК ГАРАНТІЇ, міс", monthsText, { monthsText = it }, placeholder = "напр. 12", numeric = true)
                    }
                }
                activeSection.attrs.forEach { attr ->
                    InputField(attr.uppercase(), attrs[attr] ?: "", { attrs = attrs + (attr to it) }, placeholder = "значення…")
                }
                InputField("ПРИМІТКА", note, { note = it }, placeholder = "не обовʼязково…")
            }
        },
        confirmButton = {
            DialogTextBtn(if (initial == null) "Додати" else "Зберегти", accent = true, enabled = name.isNotBlank()) {
                if (name.isBlank()) return@DialogTextBtn
                val catId = if (cats.isEmpty() || catIdx <= 0) null else cats[(catIdx - 1).coerceIn(0, cats.lastIndex)].id
                onConfirm(
                    activeSection.id, catId, name.trim(), brand.trim(),
                    priceText.toIntOrNull() ?: 0, qtyText.toIntOrNull() ?: 0, isService,
                    warrantyKinds[warrantyIdx.coerceIn(0, warrantyKinds.lastIndex)],
                    monthsText.toIntOrNull() ?: 0,
                    attrs, note,
                )
            }
        },
        dismissButton = { DialogTextBtn("Скасувати") { onDismiss() } },
    )
}

/** Діалог розділу: назва + іконка + характеристики (нова характеристика одразу стає фільтром). */
@Composable
private fun SectionAttrsDialog(
    section: CatalogSection,
    onDismiss: () -> Unit,
    onSave: (name: String, attrs: List<String>, icon: String) -> Unit,
) {
    var name by remember { mutableStateOf(section.name) }
    var icon by remember { mutableStateOf(section.icon) }
    val attrs = remember { androidx.compose.runtime.mutableStateListOf(*section.attrs.toTypedArray()) }
    var newAttr by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text("Розділ «${section.name}»", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InputField("НАЗВА РОЗДІЛУ", name, { name = it })
                Text(
                    "ІКОНКА (ДЛЯ КАРТКИ КАТАЛОГУ)",
                    fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    catalogIcons.forEach { (key, vector) ->
                        val selected = icon == key
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) C.accDark else Color.Transparent)
                                .clickable { icon = key },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(vector, contentDescription = key, tint = if (selected) C.accIco else C.muted, modifier = Modifier.size(21.dp))
                        }
                    }
                }
                Text(
                    "ХАРАКТЕРИСТИКИ (СТАЮТЬ ФІЛЬТРАМИ)",
                    fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                )
                attrs.forEachIndexed { i, a ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(a, fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.onBg, modifier = Modifier.weight(1f))
                        Icon(
                            Icons.Rounded.Close, contentDescription = "Прибрати $a", tint = C.muted,
                            modifier = Modifier.size(18.dp).clickable { attrs.removeAt(i) },
                        )
                    }
                }
                if (attrs.isEmpty()) Note("характеристик ще немає — додайте першу (напр. «Бренд»)")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InputField("Нова характеристика", newAttr, { newAttr = it }, placeholder = "напр. Метраж", modifier = Modifier.weight(1f))
                    Icon(
                        Icons.Rounded.Add, contentDescription = "Додати характеристику", tint = C.accIco,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(enabled = newAttr.isNotBlank()) {
                                attrs.add(newAttr.trim())
                                newAttr = ""
                            },
                    )
                }
            }
        },
        confirmButton = {
            DialogTextBtn("Зберегти", accent = true, enabled = name.isNotBlank()) {
                if (name.isNotBlank()) onSave(name, attrs.toList(), icon)
            }
        },
        dismissButton = { DialogTextBtn("Скасувати") { onDismiss() } },
    )
}

// ---------- МАГАЗИН · РОЗДІЛ КАТАЛОГУ (сітка категорій + фільтри + товари) ----------

/** Міні-картка категорії у сітці розділу (3 у ряд). */
@Composable
private fun CategoryCard(
    name: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) C.accDark else C.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            name,
            fontFamily = nunitoFamily(),
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
            fontSize = 12.sp,
            color = if (selected) C.accIco else C.onBg,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CatalogSectionScreen(nav: NavState) {
    val section = CatalogState.sectionById(Selected.catSection)
    var showAddItem by remember { mutableStateOf(false) }
    var showAttrs by remember { mutableStateOf(false) }
    var showAddCategory by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var selCategory by remember { mutableStateOf<Int?>(null) }

    DsScreen(
        title = section?.name ?: "Розділ",
        onBack = { nav.back() },
        trailing = {
            if (section != null) {
                RoundIconBtn(Icons.Rounded.Edit, "Назва, іконка, характеристики", onClick = { showAttrs = true })
                if (section.attrs.isNotEmpty()) {
                    RoundIconBtn(Icons.Rounded.FilterList, "Фільтри розділу", onClick = { nav.go(Screen.SHOP_FILTERS) })
                }
                RoundIconBtn(Icons.Rounded.Delete, "Видалити розділ", bg = C.redBg, tint = C.red, onClick = { confirmDelete = true })
            }
        },
        bottomBar = {
            if (section != null) {
                PillButton("Додати товар", icon = Icons.Rounded.Add, onClick = { showAddItem = true })
            }
        },
        scrollable = false,
    ) {
        if (section == null) {
            Note("Розділ не знайдено")
            return@DsScreen
        }
        // сітка категорій (3 у ряд) + лінивий список товарів: перерахунок лише при
        // зміні даних (dataVersion) або фільтрів (catFiltersVersion) — не на кожну рекомпозицію
        val cats = remember(section.id, CatalogState.dataVersion) { CatalogState.categoriesOf(section.id) }
        val rows = cats.chunked(3)
        val needsExtraRow = rows.isEmpty() || rows.last().size == 3
        val priceActive = Selected.catPriceMin != null || Selected.catPriceMax != null
        val activeCount = Selected.catFilters.size + if (priceActive) 1 else 0
        val list = remember(section.id, selCategory, Selected.catFiltersVersion, CatalogState.dataVersion) {
            CatalogState.filteredItems(section.id, selCategory, Selected.catFilters, Selected.catPriceMin, Selected.catPriceMax)
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rows.forEachIndexed { rIdx, rowItems ->
                item(key = "cg$rIdx") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { c ->
                            CategoryCard(c.name, selCategory == c.id, Modifier.weight(1f)) {
                                selCategory = if (selCategory == c.id) null else c.id
                            }
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            if (needsExtraRow) {
                item(key = "cgadd") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryCard("+ Категорія", false, Modifier.weight(1f)) { showAddCategory = true }
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (activeCount > 0) {
                item(key = "fsum") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "активні фільтри: $activeCount",
                            fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "скинути всі",
                            fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright,
                            modifier = Modifier.clickable {
                                Selected.catFilters = emptyMap()
                                Selected.catPriceMin = null
                                Selected.catPriceMax = null
                            },
                        )
                    }
                }
            }
            item(key = "info") {
                InfoRow {
                    Text("знайдено: ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    Text("${list.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
                    Text(" ${plural(list.size, "товар", "товари", "товарів")}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                }
            }
            items(list, key = { "c${it.id}" }) { item ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(C.card)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    CatalogItemRow(item, cart = true) {
                        Selected.catItem = item.id
                        nav.go(Screen.SHOP_ITEM)
                    }
                }
            }
            if (list.isEmpty()) item(key = "empty") { Note("товарів ще немає — додайте перший кнопкою внизу") }
            item(key = "note") { Note("фільтри — кнопкою у шапці: характеристики розділу стають фільтрами") }
        }
    }
    if (showAddItem && section != null) {
        CatalogItemDialog(
            title = "Товар у «${section.name}»",
            section = section,
            onDismiss = { showAddItem = false },
        ) { sid, cid, name, brand, price, qty, isService, wk, wm, attrs, note ->
            CatalogState.addItem(sid, cid, name, brand, price, qty, isService, wk, wm, attrs, note)
            showAddItem = false
        }
    }
    if (showAttrs && section != null) {
        SectionAttrsDialog(
            section = section,
            onDismiss = { showAttrs = false },
        ) { newName, attrs, newIcon ->
            CatalogState.updateSection(section.id, newName, attrs, newIcon)
            showAttrs = false
        }
    }
    if (showAddCategory && section != null) {
        ShopNameInputDialog(
            title = "Нова категорія в «${section.name}»",
            label = "Назва категорії",
            placeholder = "напр. Магнітні",
            onDismiss = { showAddCategory = false },
        ) {
            CatalogState.addCategory(section.id, it)
            showAddCategory = false
        }
    }
    if (confirmDelete && section != null) {
        AlertDialogConfirm(
            title = "Видалити розділ «${section.name}»?",
            text = "Разом з розділом буде видалено всі його категорії та товари. Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { confirmDelete = false },
        ) {
            confirmDelete = false
            CatalogState.removeSection(section.id)
            nav.back()
        }
    }
}

// ---------- МАГАЗИН · ФІЛЬТРИ РОЗДІЛУ (групи характеристик + ціна, як у каталогах) ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogFiltersScreen(nav: NavState) {
    val section = CatalogState.sectionById(Selected.catSection)
    var minText by remember { mutableStateOf(Selected.catPriceMin?.toString() ?: "") }
    var maxText by remember { mutableStateOf(Selected.catPriceMax?.toString() ?: "") }
    var expanded by remember { mutableStateOf(emptySet<String>()) }

    // рахунок результату: один раз на зміну фільтрів/ціни/даних (не на кожну рекомпозицію bottomBar)
    val result: List<CatalogItem> = if (section != null)
        remember(section.id, Selected.catFiltersVersion, minText, maxText, CatalogState.dataVersion) {
            CatalogState.filteredItems(section.id, null, Selected.catFilters, minText.toIntOrNull(), maxText.toIntOrNull())
        } else emptyList()

    DsScreen(
        title = "Фільтри",
        onBack = { nav.back() },
        bottomBar = {
            if (section != null) {
                PillButton(
                    "Показати ${result.size} ${plural(result.size, "товар", "товари", "товарів")}",
                    onClick = { nav.back() },
                )
            }
        },
        scrollable = false,
    ) {
        if (section == null) {
            Note("Розділ не знайдено")
            return@DsScreen
        }
        // значення характеристик — один раз на зміну даних, не на кожну рекомпозицію чіпа
        val attrGroups = remember(section.id, CatalogState.dataVersion) {
            section.attrs.mapNotNull { attr ->
                val values = CatalogState.attributeValues(section.id, attr)
                if (values.isEmpty()) null else attr to values
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "price") {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(13.dp)) {
                    Text("ЦІНА, ₴", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        InputField(
                            "Від", minText,
                            { minText = it; Selected.catPriceMin = it.toIntOrNull() },
                            placeholder = "0", numeric = true, modifier = Modifier.weight(1f),
                        )
                        InputField(
                            "До", maxText,
                            { maxText = it; Selected.catPriceMax = it.toIntOrNull() },
                            placeholder = "без обмеження", numeric = true, modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            // групи характеристик — картками, як у великих каталогах; значення чіпами
            attrGroups.forEach { (attr, values) ->
                item(key = "f$attr") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(C.card)
                            .padding(13.dp),
                    ) {
                        Text(attr.uppercase(), fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = C.onBg)
                        FlowRow(
                            Modifier.padding(top = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val shownValues = if (attr in expanded) values else values.take(8)
                            shownValues.forEach { v ->
                                val selected = Selected.catFilters[attr]?.contains(v) == true
                                Chip(v, selected = selected) {
                                    val cur = Selected.catFilters[attr] ?: emptySet()
                                    Selected.catFilters = if (selected) {
                                        val next = cur - v
                                        if (next.isEmpty()) Selected.catFilters - attr else Selected.catFilters + (attr to next)
                                    } else {
                                        Selected.catFilters + (attr to (cur + v))
                                    }
                                }
                            }
                        }
                        if (values.size > 8) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .clickable { expanded = if (attr in expanded) expanded - attr else expanded + attr },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (attr in expanded) "Згорнути" else "Дивитись всі (${values.size})",
                                    fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = C.accBright,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.accBright, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            item(key = "reset") {
                Pill2Button("Скинути фільтри", Icons.Rounded.Close, ghost = true, modifier = Modifier.fillMaxWidth()) {
                    Selected.catFilters = emptyMap()
                    Selected.catPriceMin = null
                    Selected.catPriceMax = null
                    minText = ""
                    maxText = ""
                    expanded = emptySet()
                }
            }
            if (section.attrs.isEmpty()) item(key = "noattrs") {
                Note("характеристик у розділу немає — додайте їх олівцем у шапці розділу")
            }
        }
    }
}

// ---------- МАГАЗИН · КАРТКА ТОВАРУ ----------

@Composable
fun CatalogItemScreen(nav: NavState) {
    val item = CatalogState.itemById(Selected.catItem)
    var showEdit by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    DsScreen(
        title = item?.name ?: "Товар",
        onBack = { nav.back() },
        trailing = {
            if (item != null) {
                RoundIconBtn(Icons.Rounded.Delete, "Видалити товар", bg = C.redBg, tint = C.red, onClick = { confirmDelete = true })
            }
        },
        bottomBar = {
            if (item != null) {
                PillButton("Редагувати", icon = Icons.Rounded.Edit, onClick = { showEdit = true })
            }
        },
    ) {
        if (item == null) {
            Note("Товар не знайдено")
            return@DsScreen
        }
        val section = CatalogState.sectionById(item.sectionId)
        val category = CatalogState.categoryById(item.categoryId)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(11.dp)) {
            Text(item.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = C.onBg)
            Row(
                Modifier.fillMaxWidth().padding(top = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.isService) Badge("послуга", C.neuBg, C.neuTx) else Badge("товар", C.blueBg, C.blueTx)
                if (item.price > 0) {
                    Text(uah(item.price), fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.accBright)
                }
            }
            Text(
                listOfNotNull(
                    section?.name?.let { "розділ: $it" },
                    category?.name,
                ).joinToString(" · ").ifBlank { null } ?: "розділ не вказано",
                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                modifier = Modifier.padding(top = 5.dp),
            )
            if (item.note.isNotBlank()) {
                Text(item.note, fontFamily = nunitoFamily(), fontSize = 12.5.sp, color = C.bodyTx, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (!item.isService) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("НАЯВНІСТЬ", "${item.qty} шт", modifier = Modifier.weight(1f))
                Tile("ГАРАНТІЯ", warrantyLabel(item) ?: "—", "", modifier = Modifier.weight(1f))
            }
        }
        if (item.attrs.isNotEmpty()) {
            SectionHead("Характеристики")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                val shown = item.attrs.entries.filter { it.value.isNotBlank() }
                shown.forEachIndexed { i, (attr, value) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Text(attr, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.weight(0.7f))
                        Text(value, fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.onBg, modifier = Modifier.weight(1.3f))
                    }
                    if (i < shown.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }
        Note("зміни одразу в базі · продажі й чеки — пізніше, окремим кроком")
    }
    if (showEdit && item != null) {
        val section = CatalogState.sectionById(item.sectionId)
        if (section != null) {
            CatalogItemDialog(
                title = "Редагувати товар",
                section = section,
                initial = item,
                onDismiss = { showEdit = false },
            ) { sid, cid, name, brand, price, qty, isService, wk, wm, attrs, note ->
                CatalogState.editItem(item.id, cid, name, brand, price, qty, isService, wk, wm, attrs, note)
                showEdit = false
            }
        }
    }
    if (confirmDelete && item != null) {
        AlertDialogConfirm(
            title = "Видалити «${item.name}»?",
            text = "Товар буде видалено з каталогу. Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { confirmDelete = false },
        ) {
            confirmDelete = false
            CatalogState.removeItem(item.id)
            nav.back()
        }
    }
}

// ---------- МАГАЗИН · ПОСЛУГИ ----------

@Composable
fun ServicesScreen(nav: NavState) {
    var showAdd by remember { mutableStateOf(false) }
    DsScreen(
        title = "Послуги",
        onBack = { nav.back() },
        bottomBar = {
            PillButton(
                "Додати послугу", icon = Icons.Rounded.Add,
                enabled = CatalogState.sections.isNotEmpty(),
                onClick = { showAdd = true },
            )
        },
    ) {
        val services = CatalogState.services()
        InfoRow {
            Text("${services.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
            Text(" ${plural(services.size, "послуга", "послуги", "послуг")}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            services.forEachIndexed { i, item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp)
                        .clickable {
                            Selected.catItem = item.id
                            nav.go(Screen.SHOP_ITEM)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.onBg)
                        Text(
                            CatalogState.sectionById(item.sectionId)?.name ?: "",
                            fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (item.price > 0) {
                        Text(uah(item.price), fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = C.accBright)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(16.dp))
                }
                if (i < services.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        if (services.isEmpty()) Note("послуг ще немає — додайте першу")
        Note("послуги — без залишку і гарантії · на кшталт «Заміна дисплея», «Прошивка»")
    }
    if (showAdd && CatalogState.sections.isNotEmpty()) {
        CatalogItemDialog(
            title = "Нова послуга",
            section = CatalogState.sections.first(),
            presetService = true,
            sectionPicker = true,
            onDismiss = { showAdd = false },
        ) { sid, cid, name, brand, price, _qty, _isService, _wk, _wm, attrs, note ->
            CatalogState.addItem(sid, cid, name, brand, price, 0, true, "", 0, attrs, note)
            showAdd = false
        }
    }
}
