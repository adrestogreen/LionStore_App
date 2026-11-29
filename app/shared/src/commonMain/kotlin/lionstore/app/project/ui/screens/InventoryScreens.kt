package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lionstore.app.project.NavState
import lionstore.app.project.afm.InventoryState
import lionstore.app.project.ui.AppState
import lionstore.app.project.ui.C
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.RoundIconBtn
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.Selected
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.HistoryItem
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.plural
import lionstore.app.project.ui.stampShort
import lionstore.app.project.ui.nunitoFamily

// ---------- діалоги ----------

/** Прості діалоги введення тексту (створити/перейменувати розділ, категорію). */
@Composable
private fun NameInputDialog(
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

/** Діалог створення/редагування запису: назва, ціна, галочка «послуга», наявність для товару. */
@Composable
private fun ItemDialog(
    title: String,
    initialName: String = "",
    initialPrice: String = "",
    initialService: Boolean = false,
    initialQty: Int = 0,
    confirmLabel: String = "Створити",
    editableType: Boolean = true, // false при редагуванні: тип фіксуємо, кількість — через поставки
    onDismiss: () -> Unit,
    onConfirm: (name: String, isService: Boolean, price: String, qty: Int) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var price by remember { mutableStateOf(initialPrice) }
    var isService by remember { mutableStateOf(initialService) }
    var qtyText by remember { mutableStateOf(if (initialQty > 0) initialQty.toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text(title, fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InputField("Назва", name, { name = it }, "напр. Перенесення даних")
                InputField("Ціна (текстом)", price, { price = it }, "250 · від 300 ₴")
                if (editableType) {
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
                        Text(
                            "Послуга — без кількості і поставок",
                            fontFamily = monoFamily(), fontSize = 12.sp, color = C.bodyTx,
                        )
                    }
                    if (!isService) {
                        InputField("Початкова наявність", qtyText, { qtyText = it }, "0", numeric = true)
                    }
                }
            }
        },
        confirmButton = {
            DialogTextBtn(confirmLabel, accent = true, enabled = name.isNotBlank()) {
                if (name.isNotBlank()) onConfirm(name, isService, price, qtyText.toIntOrNull() ?: 0)
            }
        },
        dismissButton = { DialogTextBtn("Скасувати") { onDismiss() } },
    )
}

/** Діалог внесення поставки товару. */
@Composable
private fun DeliveryDialog(
    itemName: String,
    currentQty: Int,
    onDismiss: () -> Unit,
    onConfirm: (qty: Int, comment: String) -> Unit,
) {
    var qtyText by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    val qty = qtyText.toIntOrNull() ?: 0
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text("Поставка · $itemName", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "наявність: $currentQty шт → ${currentQty + (if (qty > 0) qty else 0)} шт",
                    fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
                )
                InputField("Кількість, шт", qtyText, { qtyText = it }, "0", numeric = true)
                InputField("Коментар", comment, { comment = it }, "звідки поставка, ціна закупки")
            }
        },
        confirmButton = {
            DialogTextBtn("Внести", accent = true, enabled = qty > 0) { if (qty > 0) onConfirm(qty, comment) }
        },
        dismissButton = { DialogTextBtn("Скасувати") { onDismiss() } },
    )
}

// ---------- ІНВЕНТАРИЗАЦІЯ · РОЗДІЛИ ----------

@Composable
fun InventoryScreen(nav: NavState) {
    var showAdd by remember { mutableStateOf(false) }
    DsScreen(
        title = "Інвентаризація",
        onBack = { nav.back() },
        bottomBar = {
            PillButton("Створити розділ", icon = Icons.Rounded.Add, onClick = { showAdd = true })
        },
    ) {
        InfoRow {
            Text("${InventoryState.sections.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
            Text(" ${plural(InventoryState.sections.size, "розділ", "розділи", "розділів")} · ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
            Text("${InventoryState.items.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
            Text(" ${plural(InventoryState.items.size, "запис", "записи", "записів")}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            InventoryState.sections.forEachIndexed { i, s ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .clickable {
                            Selected.invSection = i
                            nav.go(Screen.INV_SECTION)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = C.onBg)
                        Text(
                            "${InventoryState.categoriesOf(s.id).size} ${plural(InventoryState.categoriesOf(s.id).size, "категорія", "категорії", "категорій")} · ${InventoryState.recordsCount(s.id)} ${plural(InventoryState.recordsCount(s.id), "запис", "записи", "записів")}",
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(18.dp))
                }
                if (i < InventoryState.sections.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        if (InventoryState.sections.isEmpty()) {
            Note("Створіть перший розділ — «Запчастини», «Аксесуари», «Послуги»…")
        }
        Note("запис може бути товаром (наявність + поставки) або послугою (без кількості)")
    }
    if (showAdd) {
        NameInputDialog(
            title = "Новий розділ",
            label = "Назва розділу",
            placeholder = "Запчастини",
            onDismiss = { showAdd = false },
        ) {
            InventoryState.addSection(it)
            showAdd = false
        }
    }
}

// ---------- ІНВЕНТАРИЗАЦІЯ · КАТЕГОРІЇ РОЗДІЛУ ----------

@Composable
fun InvSectionScreen(nav: NavState) {
    val section = InventoryState.sections.getOrNull(Selected.invSection)
    var showAdd by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    DsScreen(
        title = section?.name ?: "Розділ",
        onBack = { nav.back() },
        trailing = {
            RoundIconBtn(Icons.Rounded.Edit, "Перейменувати розділ", onClick = { showRename = true })
            RoundIconBtn(Icons.Rounded.Delete, "Видалити розділ", bg = C.redBg, tint = C.red, onClick = { confirmDelete = true })
        },
        bottomBar = {
            PillButton("Створити категорію", icon = Icons.Rounded.Add, onClick = { showAdd = true })
        },
    ) {
        val cats = section?.let { InventoryState.categoriesOf(it.id) }.orEmpty()
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            cats.forEachIndexed { i, cat ->
                val itemsInCat = InventoryState.itemsOf(cat.id)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .clickable {
                            Selected.invCategory = InventoryState.categories.indexOf(cat).coerceAtLeast(0)
                            nav.go(Screen.INV_CATEGORY)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(cat.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.onBg)
                        Text(
                            "${itemsInCat.size} ${plural(itemsInCat.size, "запис", "записи", "записів")}",
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(18.dp))
                }
                if (i < cats.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        if (cats.isEmpty()) Note("Категорій ще немає — створіть першу")
    }
    if (showAdd && section != null) {
        NameInputDialog(
            title = "Нова категорія в «${section.name}»",
            label = "Назва категорії",
            placeholder = "Дисплейні модулі",
            onDismiss = { showAdd = false },
        ) {
            InventoryState.addCategory(section.id, it)
            showAdd = false
        }
    }
    if (showRename && section != null) {
        NameInputDialog(
            title = "Перейменувати розділ",
            label = "Назва розділу",
            initial = section.name,
            confirmLabel = "Зберегти",
            onDismiss = { showRename = false },
        ) {
            InventoryState.renameSection(section.id, it)
            showRename = false
        }
    }
    if (confirmDelete && section != null) {
        AlertDialogConfirm(
            title = "Видалити розділ «${section.name}»?",
            text = "Разом з розділом буде видалено всі його категорії та записи (товари й послуги). Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { confirmDelete = false },
        ) {
            confirmDelete = false
            InventoryState.removeSection(section.id)
            nav.back()
        }
    }
}

// ---------- ІНВЕНТАРИЗАЦІЯ · ЗАПИСИ КАТЕГОРІЇ ----------

@Composable
fun InvCategoryScreen(nav: NavState) {
    val category = InventoryState.categories.getOrNull(Selected.invCategory)
    var showAdd by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    DsScreen(
        title = category?.name ?: "Категорія",
        onBack = { nav.back() },
        trailing = {
            RoundIconBtn(Icons.Rounded.Edit, "Перейменувати категорію", onClick = { showRename = true })
            RoundIconBtn(Icons.Rounded.Delete, "Видалити категорію", bg = C.redBg, tint = C.red, onClick = { confirmDelete = true })
        },
        bottomBar = {
            PillButton("Додати запис", icon = Icons.Rounded.Add, onClick = { showAdd = true })
        },
    ) {
        val rows = category?.let { InventoryState.itemsOf(it.id) }.orEmpty()
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            rows.forEachIndexed { i, item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp)
                        .clickable {
                            Selected.invItem = InventoryState.items.indexOf(item).coerceAtLeast(0)
                            nav.go(Screen.INV_ITEM)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.onBg)
                        if (item.price.isNotBlank()) {
                            Text(item.price, fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright, modifier = Modifier.padding(top = 2.dp))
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
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(16.dp))
                }
                if (i < rows.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        if (rows.isEmpty()) Note("Записів ще немає — додайте товар або послугу")
    }
    if (showAdd && category != null) {
        ItemDialog(
            title = "Запис у «${category.name}»",
            onDismiss = { showAdd = false },
        ) { name, isService, price, qty ->
            InventoryState.addItem(category.id, name, isService, price, qty)
            showAdd = false
        }
    }
    if (showRename && category != null) {
        NameInputDialog(
            title = "Перейменувати категорію",
            label = "Назва категорії",
            initial = category.name,
            confirmLabel = "Зберегти",
            onDismiss = { showRename = false },
        ) {
            InventoryState.renameCategory(category.id, it)
            showRename = false
        }
    }
    if (confirmDelete && category != null) {
        AlertDialogConfirm(
            title = "Видалити категорію «${category.name}»?",
            text = "Разом з категорією буде видалено всі її записи (товари й послуги). Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { confirmDelete = false },
        ) {
            confirmDelete = false
            InventoryState.removeCategory(category.id)
            nav.back()
        }
    }
}

// ---------- ІНВЕНТАРИЗАЦІЯ · КАРТКА ЗАПИСУ ----------

@Composable
fun InvItemScreen(nav: NavState) {
    val item = InventoryState.items.getOrNull(Selected.invItem)
    var showEdit by remember { mutableStateOf(false) }
    var showDelivery by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    DsScreen(
        title = item?.name ?: "Запис",
        onBack = { nav.back() },
        trailing = {
            RoundIconBtn(Icons.Rounded.Delete, "Видалити запис", bg = C.redBg, tint = C.red, onClick = { confirmDelete = true })
        },
        bottomBar = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Редагувати", icon = Icons.Rounded.Edit, modifier = Modifier.weight(1f), onClick = { showEdit = true })
                if (item != null && !item.isService) {
                    PillButton("Поставка", icon = Icons.Rounded.Add, onClick = { showDelivery = true })
                }
            }
        },
    ) {
        if (item == null) {
            Note("Запис не знайдено")
            return@DsScreen
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(11.dp)) {
            Text(item.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = C.onBg)
            Row(
                Modifier.fillMaxWidth().padding(top = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.isService) Badge("послуга", C.neuBg, C.neuTx) else Badge("товар", C.blueBg, C.blueTx)
                if (item.price.isNotBlank()) {
                    Text(item.price, fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.accBright)
                }
            }
            if (item.note.isNotBlank()) {
                Text(item.note, fontFamily = nunitoFamily(), fontSize = 12.5.sp, color = C.bodyTx, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (!item.isService) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("НАЯВНІСТЬ", "${item.qty} шт", modifier = Modifier.weight(1f))
                Tile("ПОСТАВОК", "${InventoryState.deliveriesOf(item.id).size}", modifier = Modifier.weight(1f))
            }
            SectionHead("Журнал поставок")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
                val log = InventoryState.deliveriesOf(item.id).asReversed()
                if (log.isEmpty()) {
                    Text("Поставок ще не було", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(6.dp))
                }
                log.forEach { d ->
                    HistoryItem(
                        stampShort(d.stamp),
                        "+${d.qty} шт${if (d.user.isNotBlank()) " · ${d.user}" else ""}",
                        sub = d.comment.ifBlank { null },
                    )
                }
            }
        } else {
            Note("Послуга — без кількості й поставок; ціна за домовленістю з клієнтом")
        }
    }
    if (showEdit && item != null) {
        ItemDialog(
            title = "Редагувати запис",
            initialName = item.name,
            initialPrice = item.price,
            initialService = item.isService,
            confirmLabel = "Зберегти",
            editableType = false,
            onDismiss = { showEdit = false },
        ) { name, _, price, _ ->
            InventoryState.editItem(item.id, name, price, item.note)
            showEdit = false
        }
    }
    if (showDelivery && item != null) {
        DeliveryDialog(
            itemName = item.name,
            currentQty = item.qty,
            onDismiss = { showDelivery = false },
        ) { qty, comment ->
            InventoryState.receiveDelivery(item.id, qty, comment, AppState.currentUser)
            showDelivery = false
        }
    }
    if (confirmDelete && item != null) {
        AlertDialogConfirm(
            title = "Видалити «${item.name}»?",
            text = "Запис та журнал його поставок буде видалено. Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { confirmDelete = false },
        ) {
            confirmDelete = false
            InventoryState.removeItem(item.id)
            nav.back()
        }
    }
}
