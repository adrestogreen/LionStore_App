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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RemoveShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import lionstore.app.project.NavState
import lionstore.app.project.afm.AfmState
import lionstore.app.project.afm.CartLine
import lionstore.app.project.afm.CartState
import lionstore.app.project.afm.CatalogState
import lionstore.app.project.afm.Receipt
import lionstore.app.project.afm.ReceiptItem
import lionstore.app.project.afm.ReceiptState
import lionstore.app.project.ui.AppState
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Chip
import lionstore.app.project.ui.DropdownField
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.RoundIconBtn
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.Segmented
import lionstore.app.project.ui.Selected
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.StepQty
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.TotalCard
import lionstore.app.project.ui.fmtDate
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nowStamp
import lionstore.app.project.ui.nunitoFamily
import lionstore.app.project.ui.parseStampDate
import lionstore.app.project.ui.plural
import lionstore.app.project.ui.stampShort
import lionstore.app.project.ui.today
import lionstore.app.project.ui.uah

// ---------- допоміжне ----------

internal fun paymentLabel(p: String): String = when (p) {
    "card" -> "картка"
    "mixed" -> "змішано"
    else -> "готівка"
}

internal fun paymentBadgeColors(p: String): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> = when (p) {
    "card" -> C.blueBg to C.blueTx
    "mixed" -> C.amberBg to C.amber
    else -> C.greenBg to C.green
}

/** «гарантія до 30.11.2027» або null — без гарантії. */
private fun warrantyUntil(stamp: String, months: Int): String? =
    if (months <= 0) null
    else runCatching { fmtDate(parseStampDate(stamp).plus(DatePeriod(months = months))) }.getOrNull()

// ---------- КОШИК (тимчасовий; оформлення = чек у базі + списання залишків) ----------

@Composable
fun CartScreen(nav: NavState) {
    var showLine by remember { mutableStateOf<CartLine?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    // продавець: один касир на чек або по-товарному на кожній позиції
    var perLineSellers by remember { mutableStateOf(false) }
    val sellerOptions = remember {
        (ServerState.team.filter { it.active }.map { it.name } + AppState.currentUser).distinct()
    }
    var sellerIdx by remember { mutableStateOf(sellerOptions.indexOf(AppState.currentUser).coerceAtLeast(0)) }

    // клієнт (прив'язка покупок)
    var phone by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }

    // знижка/надбавка на весь чек
    var adjustIdx by remember { mutableIntStateOf(0) } // 0 немає · 1 знижка · 2 надбавка
    var adjustTypeIdx by remember { mutableIntStateOf(0) } // 0 ₴ · 1 %
    var adjustValue by remember { mutableStateOf("") }

    // оплата
    var payIdx by remember { mutableIntStateOf(0) } // 0 готівка · 1 картка · 2 змішано
    var cashText by remember { mutableStateOf("") }

    val subtotal = CartState.subtotal
    val adjustAbs = when (adjustIdx) {
        1 -> when (adjustTypeIdx) {
            0 -> adjustValue.toIntOrNull() ?: 0
            else -> subtotal * (adjustValue.toIntOrNull() ?: 0) / 100
        }
        2 -> -when (adjustTypeIdx) {
            0 -> adjustValue.toIntOrNull() ?: 0
            else -> subtotal * (adjustValue.toIntOrNull() ?: 0) / 100
        }
        else -> 0
    }
    val total = (subtotal - adjustAbs).coerceAtLeast(0)
    val cashPart = cashText.toIntOrNull() ?: 0
    val cardPart = (total - cashPart).coerceAtLeast(0)

    DsScreen(
        title = "Кошик",
        onBack = { nav.back() },
        trailing = {
            if (CartState.lines.isNotEmpty()) {
                RoundIconBtn(Icons.Rounded.Delete, "Очистити кошик", bg = C.redBg, tint = C.red, onClick = { confirmClear = true })
            }
        },
        bottomBar = {
            if (CartState.lines.isNotEmpty()) {
                PillButton(
                    "Оформити продаж · ${uah(total)}",
                    icon = Icons.Rounded.Check,
                    onClick = {
                        if (payIdx == 2 && (cashPart <= 0 || cashPart >= total)) {
                            AfmState.showToast("Готівка — частина суми від 1 до ${total - 1} ₴")
                            return@PillButton
                        }
                        val receipt = Receipt(
                            id = ReceiptState.nextReceiptId(),
                            stamp = nowStamp(),
                            items = CartState.lines.map { l ->
                                ReceiptItem(
                                    itemId = l.itemId, name = l.name, brand = l.brand, spec = l.spec,
                                    qty = l.qty, origPrice = l.listPrice, unitPrice = l.unitPrice,
                                    adjustLabel = l.adjustLabel, warrantyMonths = l.warrantyMonths,
                                    seller = if (perLineSellers) l.seller else "",
                                )
                            },
                            subtotal = subtotal,
                            adjustLabel = when {
                                adjustIdx == 1 && adjustAbs != 0 ->
                                    "знижка ${adjustValue.toIntOrNull() ?: 0}${if (adjustTypeIdx == 1) " %" else " ₴"} на чек"
                                adjustIdx == 2 && adjustAbs != 0 ->
                                    "надбавка ${adjustValue.toIntOrNull() ?: 0}${if (adjustTypeIdx == 1) " %" else " ₴"} на чек"
                                else -> ""
                            },
                            total = total,
                            payment = when (payIdx) { 0 -> "cash"; 1 -> "card"; else -> "mixed" },
                            cashAmount = if (payIdx == 0) total else if (payIdx == 2) cashPart else 0,
                            cardAmount = if (payIdx == 1) total else if (payIdx == 2) cardPart else 0,
                            seller = if (perLineSellers) "" else sellerOptions[sellerIdx.coerceIn(0, sellerOptions.lastIndex)],
                            phone = phone.trim(),
                            clientName = clientName.trim(),
                        )
                        ReceiptState.addReceipt(receipt)
                        CartState.lines.forEach { l -> CatalogState.subtractStock(l.itemId, l.qty) }
                        CartState.clear()
                        AfmState.showToast("Чек #${receipt.id} оформлено · ${uah(total)}")
                        nav.back()
                    },
                )
            }
        },
    ) {
        if (CartState.lines.isEmpty()) {
            Note("Кошик порожній — додайте товари в каталозі (± біля картки товару)")
            return@DsScreen
        }
        // позиції
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            CartState.lines.forEachIndexed { i, line ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp)
                        .clickable { showLine = line },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (line.brand.isNotBlank()) "${line.name} · ${line.brand}" else line.name,
                            fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            buildString {
                                if (line.unitPrice != line.listPrice) append("${uah(line.listPrice)} → ")
                                append(uah(line.unitPrice))
                                if (line.adjustLabel.isNotBlank()) append(" · ${line.adjustLabel}")
                            },
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        if (line.spec.isNotBlank()) {
                            Text(
                                line.spec, fontFamily = monoFamily(), fontSize = 10.sp, color = C.muted,
                                modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StepQty(
                            line.qty, qtyColor = C.onBg,
                            onMinus = { CartState.minus(line.itemId) },
                            onPlus = { CartState.update(line.lineId) { it.copy(qty = it.qty + 1) } },
                        )
                        Text(uah(line.lineTotal), fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                    }
                }
                if (i < CartState.lines.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        Note("тап по позиції — кількість, ціна (знижка/надбавка), гарантія, продавець")
        // продавець
        SectionHead("Хто продає")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(13.dp)) {
            Segmented(listOf("Один на чек", "По-товарному"), if (perLineSellers) 1 else 0) { perLineSellers = it == 1 }
            if (perLineSellers) {
                Text(
                    "касира вибираєте на кожній позиції (тап по рядку кошика) — для статистики продажів",
                    fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                DropdownField(
                    "КАСИР ЧЕКА", sellerOptions, sellerIdx.coerceIn(0, sellerOptions.lastIndex),
                    modifier = Modifier.padding(top = 8.dp),
                ) { sellerIdx = it }
            }
        }
        // клієнт
        SectionHead("Клієнт (для привʼязки покупок)")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(13.dp)) {
            InputField("ТЕЛЕФОН КЛІЄНТА", phone, { phone = it }, placeholder = "+380 …", modifier = Modifier.fillMaxWidth())
            InputField(
                "ІМʼЯ (НЕ ОБОВʼЯЗКОВО)", clientName, { clientName = it },
                placeholder = "заповниться з бази клієнтів", modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        // знижка/надбавка на чек
        SectionHead("Знижка / надбавка на чек")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(13.dp)) {
            Segmented(listOf("Немає", "Знижка", "Надбавка"), adjustIdx) { adjustIdx = it }
            if (adjustIdx > 0) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("₴", selected = adjustTypeIdx == 0) { adjustTypeIdx = 0 }
                        Chip("%", selected = adjustTypeIdx == 1) { adjustTypeIdx = 1 }
                    }
                    InputField(
                        if (adjustTypeIdx == 0) "СУМА, ₴" else "ВІДСОТОК", adjustValue, { adjustValue = it },
                        placeholder = "0", numeric = true, modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    "сума позицій ${uah(subtotal)} → до сплати ${uah(total)}",
                    fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        // оплата
        SectionHead("Оплата")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(13.dp)) {
            Segmented(listOf("Готівка", "Картка", "Змішано"), payIdx) { payIdx = it }
            if (payIdx == 2) {
                InputField(
                    "ГОТІВКОЮ, ₴ (РЕШТА — КАРТОЮ)", cashText, { cashText = it },
                    placeholder = "напр. 500 з ${total}", numeric = true, modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                )
                Text(
                    "готівка ${uah(cashPart)} · картка ${uah(cardPart)}",
                    fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        TotalCard("До сплати", if (adjustAbs != 0) "знижка/надбавка чека врахована" else null, uah(total))
    }
    // редагування позиції
    showLine?.let { line ->
        CartLineDialog(
            line = line,
            perLineSeller = perLineSellers,
            sellerOptions = sellerOptions,
            onDismiss = { showLine = null },
        ) { updated ->
            CartState.update(line.lineId) { updated }
            showLine = null
        }
    }
    if (confirmClear) {
        AlertDialogConfirm(
            title = "Очистити кошик?",
            text = "Усі обрані товари зникнуть з кошика (залишки не змінюються).",
            confirmLabel = "Очистити",
            onCancel = { confirmClear = false },
        ) {
            confirmClear = false
            CartState.clear()
        }
    }
}

/** Діалог позиції кошика: кількість, знижка/надбавка ₴ або %, гарантія, продавець позиції. */
@Composable
private fun CartLineDialog(
    line: CartLine,
    perLineSeller: Boolean,
    sellerOptions: List<String>,
    onDismiss: () -> Unit,
    onSave: (CartLine) -> Unit,
) {
    var qty by remember { mutableIntStateOf(line.qty) }
    var kindIdx by remember { mutableIntStateOf(line.adjustKind) } // 0 немає · 1 знижка · 2 надбавка
    var typeIdx by remember { mutableIntStateOf(line.adjustType) } // 0 ₴ · 1 %
    var value by remember { mutableStateOf(if (line.adjustKind == 0) "" else line.adjustValue.toString()) }
    val warrantyValues = remember(line.warrantyMonths) {
        (listOf(0, 1, 3, 12, 24, 60) + line.warrantyMonths).distinct().sorted()
    }
    var warrantyIdx by remember { mutableIntStateOf(warrantyValues.indexOf(line.warrantyMonths).coerceAtLeast(0)) }
    var sellerIdx by remember { mutableStateOf(sellerOptions.indexOf(line.seller.ifBlank { AppState.currentUser }).coerceAtLeast(0)) }

    val unitPrice = when {
        kindIdx == 0 -> line.listPrice
        typeIdx == 1 -> (line.listPrice + line.listPrice * (if (kindIdx == 1) -(value.toIntOrNull() ?: 0) else (value.toIntOrNull() ?: 0)) / 100).coerceAtLeast(0)
        else -> (line.listPrice + if (kindIdx == 1) -(value.toIntOrNull() ?: 0) else (value.toIntOrNull() ?: 0)).coerceAtLeast(0)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = {
            Text(
                if (line.brand.isNotBlank()) "${line.name} · ${line.brand}" else line.name,
                fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("КІЛЬКІСТЬ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                    StepQty(qty, onMinus = { if (qty > 1) qty-- }, onPlus = { qty++ })
                }
                Text(
                    "ЦІНА ПОЗИЦІЇ (тільки для цього кошика — каталог не змінюється)",
                    fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                )
                Segmented(listOf("Без змін", "Знижка", "Надбавка"), kindIdx) { kindIdx = it }
                if (kindIdx > 0) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Chip("₴", selected = typeIdx == 0) { typeIdx = 0 }
                            Chip("%", selected = typeIdx == 1) { typeIdx = 1 }
                        }
                        InputField(
                            if (typeIdx == 0) "СУМА, ₴" else "ВІДСОТОК", value, { value = it },
                            placeholder = "0", numeric = true, modifier = Modifier.weight(1f),
                        )
                    }
                }
                Text(
                    "ціна за штуку: ${uah(line.listPrice)} → ${uah(unitPrice)} · за позицію: ${uah(unitPrice * qty)}",
                    fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright,
                )
                Text("ГАРАНТІЯ ТОВАРУ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                Segmented(
                    warrantyValues.map { if (it == 0) "Без" else "${it} міс" },
                    warrantyIdx.coerceIn(0, warrantyValues.lastIndex),
                ) { warrantyIdx = it }
                if (perLineSeller) {
                    DropdownField(
                        "ХТО ПРОДАВ ЦЮ ПОЗИЦІЮ", sellerOptions, sellerIdx.coerceIn(0, sellerOptions.lastIndex),
                    ) { sellerIdx = it }
                }
            }
        },
        confirmButton = {
            DialogTextBtn("Зберегти", accent = true) {
                onSave(
                    line.copy(
                        qty = qty.coerceAtLeast(1),
                        adjustKind = kindIdx,
                        adjustType = typeIdx,
                        adjustValue = value.toIntOrNull() ?: 0,
                        warrantyMonths = warrantyValues[warrantyIdx.coerceIn(0, warrantyValues.lastIndex)],
                        seller = if (perLineSeller) sellerOptions[sellerIdx.coerceIn(0, sellerOptions.lastIndex)] else "",
                    ),
                )
            }
        },
        dismissButton = { DialogTextBtn("Скасувати") { onDismiss() } },
    )
}

// ---------- ПРОДАЖІ (журнал чеків + статистика по періодах і продавцях) ----------

@Composable
fun SalesHistoryScreen(nav: NavState) {
    var period by remember { mutableIntStateOf(0) } // 0 день · 1 тиждень · 2 місяць · 3 рік · 4 усе

    DsScreen(
        title = "Продажі",
        onBack = { nav.back() },
        bottomBar = {
            PillButton("Кошик", icon = Icons.Rounded.Check, enabled = CartState.lines.isNotEmpty(), onClick = { nav.go(Screen.SALE) })
        },
    ) {
        val sorted = ReceiptState.receipts
            .sortedByDescending { r ->
                val d = runCatching { parseStampDate(r.stamp).toEpochDays() }.getOrDefault(0L)
                d * 100000 + r.id
            }
        val windowDays = when (period) { 0 -> 1; 1 -> 7; 2 -> 30; 3 -> 365; else -> Int.MAX_VALUE }
        val todayDays = today().toEpochDays()
        val inPeriod = sorted.filter { r ->
            val d = runCatching { parseStampDate(r.stamp).toEpochDays() }.getOrDefault(0L)
            windowDays == Int.MAX_VALUE || (d > 0 && todayDays - d < windowDays)
        }
        val sum = inPeriod.sumOf { it.total }
        val pieces = inPeriod.sumOf { r -> r.items.sumOf { it.qty } }

        Segmented(listOf("День", "Тиждень", "Місяць", "Рік", "Усе"), period) { period = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("ЧЕКІВ", "${inPeriod.size}", "", modifier = Modifier.weight(1f))
            Tile("ТОВАРІВ", "$pieces шт", "", modifier = Modifier.weight(1f))
            Tile("ОБСЯГ", uah(sum), "", modifier = Modifier.weight(1f))
        }
        // хто продавав: по позиціях (продавець позиції або касир чека)
        val sellerStats = LinkedHashMap<String, IntArray>() // name → [qty, sum]
        inPeriod.forEach { r ->
            r.items.forEach { item ->
                val name = item.seller.ifBlank { r.seller }.ifBlank { "—" }
                val cur = sellerStats[name] ?: IntArray(2)
                cur[0] += item.qty
                cur[1] += item.unitPrice * item.qty
                sellerStats[name] = cur
            }
        }
        if (sellerStats.isNotEmpty()) {
            SectionHead("Хто продавав")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                sellerStats.entries.sortedByDescending { it.value[1] }.forEachIndexed { i, (name, st) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg, modifier = Modifier.weight(1f))
                        Text(
                            "${st[0]} ${plural(st[0], "шт", "шт", "шт")} · ${uah(st[1])}",
                            fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright,
                        )
                    }
                    if (i < sellerStats.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }
        // товари періоду
        val itemStats = LinkedHashMap<String, IntArray>() // name → [qty, sum]
        inPeriod.forEach { r ->
            r.items.forEach { item ->
                val cur = itemStats[item.name] ?: IntArray(2)
                cur[0] += item.qty
                cur[1] += item.unitPrice * item.qty
                itemStats[item.name] = cur
            }
        }
        if (itemStats.isNotEmpty()) {
            SectionHead("Товари періоду")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                itemStats.entries.sortedByDescending { it.value[1] }.take(10).forEachIndexed { i, (name, st) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.onBg, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${st[0]} ${plural(st[0], "шт", "шт", "шт")} · ${uah(st[1])}",
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                        )
                    }
                    if (i < (itemStats.size.coerceAtMost(10)) - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }
        // по днях
        val dayStats = LinkedHashMap<Long, IntArray>() // epochDay → [чеків, шт, сума]
        inPeriod.forEach { r ->
            val d = runCatching { parseStampDate(r.stamp).toEpochDays() }.getOrDefault(0L)
            if (d > 0) {
                val cur = dayStats[d] ?: IntArray(3)
                cur[0] += 1
                cur[1] += r.items.sumOf { it.qty }
                cur[2] += r.total
                dayStats[d] = cur
            }
        }
        if (dayStats.size > 1) {
            SectionHead("По днях")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                dayStats.entries.sortedByDescending { it.key }.forEachIndexed { i, (day, st) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            fmtDate(today().let { kotlinx.datetime.LocalDate.fromEpochDays(day) }),
                            fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted, modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${st[0]} ${plural(st[0], "чек", "чеки", "чеків")} · ${st[1]} шт · ${uah(st[2])}",
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.onBg,
                        )
                    }
                    if (i < dayStats.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }
        // чеки (показуємо останні 100 — журнал росте щодня)
        val shownReceipts = inPeriod.take(100)
        SectionHead("Чеки (${inPeriod.size})")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            shownReceipts.forEachIndexed { i, r ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 9.dp)
                        .clickable {
                            Selected.receiptId = r.id
                            nav.go(Screen.RECEIPT)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Чек #${r.id} · ${stampShort(r.stamp)}",
                            fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright,
                        )
                        Text(
                            r.items.joinToString(", ") { "${it.name} ×${it.qty}" },
                            fontFamily = nunitoFamily(), fontSize = 12.5.sp, color = C.onBg,
                            modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(uah(r.total), fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                        val (bg, tx) = paymentBadgeColors(r.payment)
                        Badge(paymentLabel(r.payment), bg, tx, modifier = Modifier.padding(top = 3.dp))
                    }
                }
                if (i < shownReceipts.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        if (inPeriod.size > 100) Note("показано останні 100 чеків з ${inPeriod.size}")
        if (inPeriod.isEmpty()) Note("продажів за період немає")
    }
}

// ---------- ЧЕК (деталі) ----------

@Composable
fun ReceiptDetailsScreen(nav: NavState) {
    val r = ReceiptState.receiptById(Selected.receiptId)
    DsScreen(
        title = if (r != null) "Чек #${r.id}" else "Чек",
        onBack = { nav.back() },
    ) {
        if (r == null) {
            Note("Чек не знайдено")
            return@DsScreen
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(11.dp)) {
            Text(
                "від ${r.stamp} · касир ${r.seller.ifBlank { "—" }}",
                fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
            )
            if (r.phone.isNotBlank() || r.clientName.isNotBlank()) {
                Text(
                    listOfNotNull(
                        r.clientName.takeIf { it.isNotBlank() },
                        r.phone.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.onBg,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            r.items.forEachIndexed { i, item ->
                Column(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (item.brand.isNotBlank()) "${item.name} · ${item.brand}" else item.name,
                            fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${item.qty} × ${uah(item.unitPrice)}",
                            fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = C.onBg,
                        )
                    }
                    if (item.spec.isNotBlank()) {
                        Text(item.spec, fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                    if (item.unitPrice != item.origPrice && item.adjustLabel.isNotBlank()) {
                        Text(
                            "${uah(item.origPrice)} → ${uah(item.unitPrice)} · ${item.adjustLabel}",
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.amber,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    val until = warrantyUntil(r.stamp, item.warrantyMonths)
                    if (until != null) {
                        Text(
                            "гарантія ${item.warrantyMonths} міс · до $until",
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.green,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (item.seller.isNotBlank()) {
                        Text(
                            "продав: ${item.seller}",
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                if (i < r.items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(
                "ОПЛАТА", paymentLabel(r.payment),
                if (r.payment == "mixed") "готівка ${uah(r.cashAmount)} · картка ${uah(r.cardAmount)}" else "",
                modifier = Modifier.weight(1f),
            )
            Tile("ДО СПЛАТИ", uah(r.total), "", modifier = Modifier.weight(1f))
        }
        if (r.subtotal != r.total && r.adjustLabel.isNotBlank()) {
            Text(
                "позиції ${uah(r.subtotal)} → ${r.adjustLabel} → ${uah(r.total)}",
                fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
            )
        }
        Note("друк чека — окремий фінальний етап (ТЗ 29.11); покупки привʼязані до клієнта за телефоном")
    }
}
