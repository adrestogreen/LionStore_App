package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import lionstore.app.project.NavState
import lionstore.app.project.afm.AfmOrder
import lionstore.app.project.afm.AfmState
import lionstore.app.project.afm.PartStock
import lionstore.app.project.afm.PartsState
import lionstore.app.project.afm.ReturnAct
import lionstore.app.project.afm.currentMonthLabel
import lionstore.app.project.afm.fmtUah
import lionstore.app.project.afm.isAccessoryLike
import lionstore.app.project.ui.AppState
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Demo
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.DropdownField
import lionstore.app.project.ui.FloatingNavBar
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.Pill2Button
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.Status
import lionstore.app.project.ui.Selected
import lionstore.app.project.ui.StepQty
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.TotalCard
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nunitoFamily

// ---------- ЗАПЧАСТИНИ (склад, ящик) ----------

@Composable
fun PartsScreen(nav: NavState) {
    DsScreen(
        title = "Запчастини",
        navBar = { FloatingNavBar(Screen.PARTS) { nav.reset(it) } },
        bottomBar = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill2Button("AFM", Icons.Rounded.Cloud, modifier = Modifier.weight(1f)) { nav.go(Screen.AFM) }
                Pill2Button("Прийом", Icons.Rounded.Inventory2, ghost = true, modifier = Modifier.weight(1f)) { nav.go(Screen.RECEIVE) }
                Pill2Button("Брак", Icons.Rounded.Undo, ghost = true, modifier = Modifier.weight(1f)) { nav.go(Screen.DEFECTS) }
            }
        },
    ) {
        // шапка-плитки: клік — детальний облік ящика (хто що взяв, використано, брак)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("У ЯЩИКУ", "${PartsState.totalInBox} шт", sub = "${PartsState.totalPositions} позицій", modifier = Modifier.weight(1f), onClick = { nav.go(Screen.BOX_LEDGER) })
            Tile("ВЗЯТО", "${PartsState.totalTaken}", sub = "на руках у майстрів", modifier = Modifier.weight(1f), onClick = { nav.go(Screen.BOX_LEDGER) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("ВИКОРИСТАНО", "${PartsState.totalUsed}", sub = "списано на ремонти", modifier = Modifier.weight(1f), onClick = { nav.go(Screen.BOX_LEDGER) })
            Tile("БРАК", "${PartsState.openDefectsCount}", sub = "на повернення", modifier = Modifier.weight(1f), subColor = if (PartsState.openDefectsCount > 0) C.amber else C.muted, onClick = { nav.go(Screen.BOX_LEDGER) })
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            PartsState.items.sortedBy { it.name }.forEachIndexed { i, p ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clickable {
                            Selected.partCode = p.code
                            nav.go(Screen.PART_DETAILS)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(C.rowIcoBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = C.accIco, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(partInfoLine(p), fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    partStockBadge(p)
                }
                if (i < PartsState.items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        if (PartsState.openDefectsCount > 0 || PartsState.openReturnsCount > 0) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(C.amberBg)
                    .clickable { nav.go(Screen.DEFECTS) }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Icon(Icons.Rounded.Undo, contentDescription = null, tint = C.amber, modifier = Modifier.size(17.dp))
                Text(
                    buildList {
                        if (PartsState.openDefectsCount > 0) add("${PartsState.openDefectsCount} браку")
                        if (PartsState.openReturnsCount > 0) add("${PartsState.openReturnsCount} на повернення")
                    }.joinToString(" · ") + " · ${fmtUah(PartsState.openDefectsSumUah + PartsState.openReturnsSumUah)}",
                    fontFamily = monoFamily(), fontWeight = FontWeight.Medium, fontSize = 13.sp, color = C.amber,
                )
            }
        }
        // місячне підбиття підсумків: повний список залишків по розділах
        PillButton(
            "Сформувати місяць",
            icon = Icons.Rounded.Receipt,
            onClick = { nav.go(Screen.MONTH_FORM) },
            modifier = Modifier.fillMaxWidth(),
        )
        Note("прийом — через AFM → Прийом поставки · брак повертається по місячному акту")
    }
}

private fun partInfoLine(p: PartStock): String = buildString {
    append("залишок ${p.stock}")
    if (p.takenTotal > 0) {
        append(" · взято: " + p.taken.joinToString { "${it.user.substringBefore(" ")} (${it.qty})" })
    }
    if (p.usedCount > 0) append(" · використано ${p.usedCount}")
    val defQty = PartsState.defects.filter { it.code == p.code && it.isOpen }.sumOf { it.qty }
    if (defQty > 0) append(" · брак $defQty")
}

@Composable
private fun partStockBadge(p: PartStock) {
    when {
        p.stock > 0 -> Badge("${p.stock} шт", C.neuBg, C.neuTx)
        p.takenTotal > 0 -> Badge("взято ${p.takenTotal}", C.blueBg, C.blueTx)
        else -> Badge("нема", C.redBg, C.red)
    }
}

// ---------- КАРТКА ПОЗИЦІЇ (взяти / використано / брак / повернення) ----------

@Composable
fun PartDetailsScreen(nav: NavState) {
    val code = Selected.partCode
    val item = PartsState.byCode(code)
    var memberIdx by remember { mutableIntStateOf(0) }
    var takeQty by remember { mutableIntStateOf(1) }
    var confirmTake by remember { mutableStateOf(false) }
    var returnStockQty by remember { mutableIntStateOf(1) }
    var confirmReturn by remember { mutableStateOf(false) }
    // дії з «на руках» — кожна з підтвердженням
    var usedForUser by remember { mutableStateOf<String?>(null) }
    var returnedForUser by remember { mutableStateOf<String?>(null) }
    var defectFor by remember { mutableStateOf<String?>(null) }        // брак з резерву
    var returnUsedTarget by remember { mutableStateOf<lionstore.app.project.afm.UsedEntry?>(null) }
    var defectFromUsed by remember { mutableStateOf<lionstore.app.project.afm.UsedEntry?>(null) } // брак з використаних
    var defectReasonIdx by remember { mutableIntStateOf(0) }
    var defectComment by remember { mutableStateOf("") }
    var usedTicketIdx by remember { mutableIntStateOf(0) }
    val members = Demo.team.map { it.name }
    val openTickets = ServerState.tickets.filter { it.effectiveStatus != Status.DONE && it.effectiveStatus != Status.OVERDUE }
    val ticketOptions = listOf("без талона") + openTickets.map { "${it.num} · ${it.model}" }

    DsScreen(
        title = "Позиція",
        onBack = { nav.back() },
    ) {
        if (item == null) {
            Note("позицію не знайдено в ящику")
            return@DsScreen
        }
        val p = item

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
            Text(p.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.onBg)
            Text("код AFM: ${p.code}", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 4.dp))
            Text(
                AfmState.categoryPathOf(p.code) ?: (p.rootCategory + (if (p.category.isNotEmpty()) " → ${p.category}" else "")),
                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
            )
            if (p.priceUah > 0) {
                Text("закупівля ${fmtUah(p.priceUah)}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright, modifier = Modifier.padding(top = 4.dp))
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("У ЯЩИКУ", "${p.stock}", modifier = Modifier.weight(1f))
            Tile("ВЗЯТО", "${p.takenTotal}", modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("ВИКОРИСТАНО", "${p.usedCount}", modifier = Modifier.weight(1f))
            Tile("БРАК", "${PartsState.defects.filter { it.code == p.code && it.isOpen }.sumOf { it.qty }}", modifier = Modifier.weight(1f))
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
            Text("ВЗЯТИ В КОРИСТУВАННЯ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
            DropdownField(
                "Хто бере",
                members,
                memberIdx,
                onSelect = { memberIdx = it },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Кількість:", fontFamily = monoFamily(), fontSize = 13.sp, color = C.bodyTx)
                StepQty(takeQty, qtyColor = if (takeQty > p.stock) C.red else C.onBg, onMinus = { if (takeQty > 1) takeQty-- }, onPlus = { if (takeQty < 99) takeQty++ })
                Spacer(Modifier.weight(1f))
                PillButton(
                    "Взяти",
                    enabled = p.stock > 0 && takeQty in 1..p.stock,
                    onClick = { confirmTake = true },
                )
            }
        }

        if (p.stock > 0) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
                Text("ПОВЕРНЕННЯ ПОСТАЧАЛЬНИКУ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Кількість:", fontFamily = monoFamily(), fontSize = 13.sp, color = C.bodyTx)
                    StepQty(returnStockQty, onMinus = { if (returnStockQty > 1) returnStockQty-- }, onPlus = { if (returnStockQty < p.stock) returnStockQty++ })
                    Text("з ${p.stock} шт", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted)
                    Spacer(Modifier.weight(1f))
                    Pill2Button("На повернення", Icons.Rounded.Undo, ghost = true) { confirmReturn = true }
                }
                Text(
                    "не використано / зайва — потрапить в акт повернення окремо від браку",
                    fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        if (p.taken.isNotEmpty()) {
            SectionHead("Зараз на руках")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                p.taken.forEachIndexed { i, t ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(t.user, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, modifier = Modifier.weight(1f))
                        Badge("${t.qty} шт", C.blueBg, C.blueTx)
                        Text("використано", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.accBright,
                            modifier = Modifier.clickable { usedForUser = t.user; usedTicketIdx = 0 }.padding(4.dp))
                        Text("брак", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.amber,
                            modifier = Modifier.clickable { defectFor = t.user; defectReasonIdx = 0; defectComment = "" }.padding(4.dp))
                        Text("повернути", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                            modifier = Modifier.clickable { returnedForUser = t.user }.padding(4.dp))
                    }
                    if (i < p.taken.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            Note("кожна дія — з підтвердженням · «використано» прив'язується до талона")
        }

        val usedEntries = PartsState.usedLogFor(p.code)
        if (usedEntries.isNotEmpty()) {
            SectionHead("Використано · журнал")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                usedEntries.forEachIndexed { i, e ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                e.stamp + " · " + e.user,
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            )
                            Text(
                                if (e.ticket.isNotBlank()) "для талона №${e.ticket}" else "без талона",
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.bodyTx,
                                modifier = Modifier.padding(top = 1.dp),
                            )
                        }
                        Badge("${e.qty} шт", C.neuBg, C.neuTx)
                        Text(
                            "повернути",
                            fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.accBright,
                            modifier = Modifier.clickable { returnUsedTarget = e }.padding(4.dp),
                        )
                    }
                    if (i < usedEntries.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            Note("«повернути» — деталь зняли з апарата: або в ящик, або брак по гарантії")
        }

        val itemDefects = PartsState.defects.filter { it.code == p.code }
        if (itemDefects.isNotEmpty()) {
            SectionHead("Брак цієї позиції")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                itemDefects.forEachIndexed { i, d ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${d.stamp} · ${d.who}", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted)
                            Text(d.reason, fontFamily = monoFamily(), fontSize = 12.sp, color = C.bodyTx, modifier = Modifier.padding(top = 2.dp))
                            if (d.comment.isNotBlank()) Text(d.comment, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 1.dp))
                        }
                        if (d.isOpen) Badge("${d.qty} шт", C.amberBg, C.amber) else Badge("акт №${d.actNum}", C.neuBg, C.neuTx)
                    }
                    if (i < itemDefects.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }
    }

    if (confirmTake && item != null) {
        AlertDialogConfirm(
            title = "Взяти ${takeQty} шт?",
            text = "${item.name}\n${members[memberIdx]} → на руках ${takeQty} шт (залишок у ящику стане ${item.stock - takeQty})",
            confirmLabel = "Підтвердити",
            onCancel = { confirmTake = false },
        ) {
            PartsState.take(item.code, members[memberIdx], takeQty)
            AfmState.showToast("Взято: ${members[memberIdx]} — ${takeQty} шт")
            takeQty = 1
            confirmTake = false
        }
    }

    // ---------- підтвердження «на повернення» (не брак) ----------
    if (confirmReturn && item != null) {
        AlertDialogConfirm(
            title = "На повернення ${returnStockQty} шт?",
            text = "${item.name}\nПричина: не використано. Позиція піде в акт повернення окремо від браку.",
            confirmLabel = "На повернення",
            onCancel = { confirmReturn = false },
        ) {
            PartsState.markReturn(item.code, returnStockQty, AppState.currentUser)
            AfmState.showToast("На повернення: ${returnStockQty} шт — не використано")
            returnStockQty = 1
            confirmReturn = false
        }
    }

    // ---------- підтвердження «використано» + привʼязка до талона ----------
    usedForUser?.let { user ->
        AlertDialog(
            onDismissRequest = { usedForUser = null },
            containerColor = C.card,
            titleContentColor = C.onBg,
            textContentColor = C.bodyTx,
            title = { Text("Використано 1 шт?", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
            text = {
                Column {
                    Text(
                        "${item?.name.orEmpty()}\nвикористав: $user",
                        fontFamily = nunitoFamily(), fontSize = 13.5.sp,
                    )
                    DropdownField(
                        "Для якого талона",
                        ticketOptions,
                        usedTicketIdx,
                        onSelect = { usedTicketIdx = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    )
                }
            },
            confirmButton = {
                DialogTextBtn("Використано", accent = true) {
                    val ticket = if (usedTicketIdx in 1..openTickets.lastIndex) openTickets[usedTicketIdx - 1].num else ""
                    PartsState.markUsed(code, user, 1, ticket)
                    AfmState.showToast("Використано 1 шт" + if (ticket.isNotBlank()) " — талон №$ticket" else "")
                    usedForUser = null
                }
            },
            dismissButton = { DialogTextBtn("Скасувати") { usedForUser = null } },
        )
    }

    // ---------- підтвердження «повернути» з на руках ----------
    returnedForUser?.let { user ->
        AlertDialogConfirm(
            title = "Повернути 1 шт у ящик?",
            text = "${item?.name.orEmpty()}\nрезерв $user зніметься, деталь повернеться в спільний ящик",
            confirmLabel = "Повернути",
            onCancel = { returnedForUser = null },
        ) {
            PartsState.returnToBox(code, user, 1)
            AfmState.showToast("Повернуто в ящик — 1 шт")
            returnedForUser = null
        }
    }

    // ---------- повернення раніше використаної деталі ----------
    returnUsedTarget?.let { e ->
        AlertDialog(
            onDismissRequest = { returnUsedTarget = null },
            containerColor = C.card,
            titleContentColor = C.onBg,
            textContentColor = C.bodyTx,
            title = { Text("Повернути використану деталь?", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
            text = {
                Column {
                    Text(
                        "${e.name}\n${e.stamp} · ${e.qty} шт · використав ${e.user}" +
                            (if (e.ticket.isNotBlank()) " · талон №${e.ticket}" else ""),
                        fontFamily = nunitoFamily(), fontSize = 13.5.sp,
                    )
                    DialogTextBtn("У ящик (деталь робоча)", accent = true) {
                        PartsState.returnUsedToBox(e.code, e.qty)
                        AfmState.showToast("Повернуто в ящик — ${e.qty} шт")
                        returnUsedTarget = null
                    }
                    DialogTextBtn("Брак (по гарантії)") {
                        returnUsedTarget = null
                        defectFromUsed = e
                        defectReasonIdx = 0
                        defectComment = ""
                    }
                    DialogTextBtn("Скасувати") { returnUsedTarget = null }
                }
            },
            confirmButton = {},
            dismissButton = {},
        )
    }

    // ---------- брак: з резерву або з використаних ----------
    val defectUser: String? = defectFor
    val fromUsed = defectFromUsed
    if (defectUser != null || fromUsed != null) {
        AlertDialog(
            onDismissRequest = { defectFor = null; defectFromUsed = null },
            containerColor = C.card,
            titleContentColor = C.onBg,
            textContentColor = C.bodyTx,
            title = { Text("Брак — ${fromUsed?.qty ?: 1} шт", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
            text = {
                Column {
                    DropdownField("Причина", PartsState.defectReasons, defectReasonIdx, onSelect = { defectReasonIdx = it }, modifier = Modifier.fillMaxWidth())
                    InputField("Коментар (не обовʼязково)", defectComment, { defectComment = it }, placeholder = "напр. «мерехтить знизу зліва»", singleLine = false, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                }
            },
            confirmButton = {
                DialogTextBtn("Підтвердити", accent = true) {
                    if (fromUsed != null) {
                        PartsState.returnUsedAsDefect(code, fromUsed.qty, PartsState.defectReasons[defectReasonIdx], defectComment.trim(), fromUsed.user)
                        AfmState.showToast("Брак відмічено — потрапить в акт повернення")
                    } else {
                        PartsState.markDefect(code, defectUser ?: "", 1, PartsState.defectReasons[defectReasonIdx], defectComment.trim())
                        AfmState.showToast("Брак відмічено — потрапить в акт повернення")
                    }
                    defectFor = null
                    defectFromUsed = null
                }
            },
            dismissButton = { DialogTextBtn("Скасувати") { defectFor = null; defectFromUsed = null } },
        )
    }
}

// ---------- ПРИЙОМ ПОСТАВКИ (ТЗ 6.6) ----------

@Composable
fun ReceiveScreen(nav: NavState) {
    var selectedHash by remember { mutableStateOf(Selected.receiveOrderHash) }
    var order: AfmOrder? by remember { mutableStateOf(null) }
    var loadingOrder by remember { mutableStateOf(false) }
    val checked = remember(order?.hash) { mutableStateMapOf<String, Boolean>() }
    val qty = remember(order?.hash) { mutableStateMapOf<String, Int>() }
    var confirmReceive by remember { mutableStateOf(false) }

    // вибір замовлення: з кешу, або довантажуємо сторінку з AFM (раніше «нічого не відбувалось»)
    LaunchedEffect(selectedHash) {
        if (selectedHash.isEmpty()) {
            order = null
            loadingOrder = false
        } else {
            order = AfmState.ordersCache[selectedHash]
            if (order == null) {
                loadingOrder = true
                AfmState.loadOrder(selectedHash) { o ->
                    order = o
                    loadingOrder = false
                    if (o == null) {
                        Selected.receiveOrderHash = ""
                        selectedHash = ""
                    }
                }
            }
        }
    }

    LaunchedEffect(order) {
        val o = order ?: return@LaunchedEffect
        o.items.forEach { item ->
            if (!checked.containsKey(item.code)) {
                checked[item.code] = !isAccessoryLike(item.name, AfmState.rootNameOf(item.code))
                qty[item.code] = item.quantity
            }
        }
    }

    DsScreen(
        title = "Прийом поставки",
        onBack = {
            if (selectedHash.isNotEmpty()) {
                // назад — до списку замовлень, а не на попередній екран
                Selected.receiveOrderHash = ""
                selectedHash = ""
            } else {
                nav.back()
            }
        },
        bottomBar = {
            if (selectedHash.isNotEmpty() && order != null) {
                PillButton(
                    "Підтвердити прийом запчастин",
                    icon = Icons.Rounded.Check,
                    enabled = order!!.items.any { checked[it.code] == true && (qty[it.code] ?: 0) > 0 },
                    onClick = { confirmReceive = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) {
        if (selectedHash.isEmpty() || order == null) {
            // ---------- крок 1: вибір замовлення ----------
            AfmFeedback()
            InfoRow {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
                Text("оберіть замовлення AFM, склад якого відповідає посилці", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
            }
            if (loadingOrder) {
                Note("завантаження складу замовлення з AFM…")
            }
            if (AfmState.orderSummaries.isEmpty()) {
                Note("сформованих замовлень немає\n(оболонка AFM → Синхронізувати зараз)")
            } else {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                    AfmState.orderSummaries.forEachIndexed { i, s ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Selected.receiveOrderHash = s.hash
                                    selectedHash = s.hash
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(s.num.ifEmpty { "№${s.hash.takeLast(6)}" }, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg)
                                Text(s.date, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                            }
                            s.sumUah?.let { Text(fmtUah(it), fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = C.accBright) }
                        }
                        if (i < AfmState.orderSummaries.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                    }
                }
            }
            return@DsScreen
        }

        // ---------- крок 2: позиції замовлення ----------
        val o = order!!

        InfoRow {
            Icon(Icons.Rounded.Receipt, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    (o.num.ifEmpty { "№${o.hash.takeLast(6)}" }) + " · ${o.date}",
                    fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright,
                )
                Text("галочка = приймаємо в ящик; степер — скільки привезли", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
            }
            Text(
                "змінити",
                fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright,
                modifier = Modifier.clickable {
                    Selected.receiveOrderHash = ""
                    selectedHash = ""
                    order = null
                }.padding(4.dp),
            )
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            o.items.forEachIndexed { i, item ->
                val isChecked = checked[item.code] == true
                val takeQty = qty[item.code] ?: 0
                val accessory = isAccessoryLike(item.name, AfmState.rootNameOf(item.code))
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // будь-яку позицію можна прийняти в ящик — класифікація AFM лише підказка
                    CheckCircle(isChecked) { checked[item.code] = !isChecked }
                    Column(Modifier.weight(1f)) {
                        Text(item.name.trim(), fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                        Text(
                            "замовлено ${item.quantity} шт · " + fmtUah(item.priceUah) + (if (accessory) " · аксесуар (AFM)" else ""),
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    if (isChecked) {
                        StepQty(takeQty, onMinus = { qty[item.code] = (takeQty - 1).coerceAtLeast(0) }, onPlus = { qty[item.code] = (takeQty + 1).coerceAtMost(item.quantity) })
                    } else {
                        Badge("—", C.neuBg, C.neuTx)
                    }
                }
                if (i < o.items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }

        if (confirmReceive) {
            val accepted = o.items.filter { checked[it.code] == true && (qty[it.code] ?: 0) > 0 }
            AlertDialogConfirm(
                title = "Прийняти ${accepted.size} позицій?",
                text = "Підуть у ящик запчастин:\n" + accepted.joinToString("\n") { "${it.name.trim().take(34)} — ${qty[it.code]} шт" } +
                    "\n\nНе відмічене приймається в Магазині вручну.",
                confirmLabel = "Прийняти",
                onCancel = { confirmReceive = false },
            ) {
                accepted.forEach { item ->
                    val path = AfmState.categoryPathOf(item.code)?.split(" → ").orEmpty()
                    PartsState.receive(
                        code = item.code,
                        name = item.name.trim(),
                        category = path.getOrNull(1) ?: "",
                        rootCategory = path.firstOrNull() ?: "",
                        priceUah = item.priceUah,
                        qty = qty[item.code] ?: 0,
                    )
                }
                AfmState.showToast("Прийнято: ${accepted.sumOf { qty[it.code] ?: 0 }} запчастин у ящик")
                confirmReceive = false
                Selected.receiveOrderHash = ""
                nav.reset(Screen.PARTS)
            }
        }
    }
}

@Composable
fun CheckCircle(checked: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (checked) C.accBright else C.cardHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Rounded.Check, contentDescription = "Відмічено", tint = C.onAccBright, modifier = Modifier.size(15.dp))
    }
}

// ---------- БРАК І ПОВЕРНЕННЯ ----------

@Composable
fun DefectsScreen(nav: NavState) {
    DsScreen(
        title = "Брак і повернення",
        onBack = { nav.back() },
        bottomBar = {
            PillButton(
                "Сформувати повернення",
                icon = Icons.Rounded.Receipt,
                enabled = PartsState.openDefects.isNotEmpty() || PartsState.openReturns.isNotEmpty(),
                onClick = { nav.go(Screen.RETURN_ACT) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        val open = PartsState.openDefects
        val ret = PartsState.openReturns
        InfoRow {
            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(
                "${PartsState.openDefectsCount + PartsState.openReturnsCount} шт на повернення · ${fmtUah(PartsState.openDefectsSumUah + PartsState.openReturnsSumUah)}",
                fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright,
            )
        }

        // ---------- група 1: не використано (просто повертаємо) ----------
        SectionHead("Не використано · повертаємо як є")
        if (ret.isEmpty()) {
            Note("порожньо — відмічається в картці позиції: «На повернення»")
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                ret.forEachIndexed { i, r ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(r.stamp.takeBeforeWord(), fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.width(64.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("не використано · ${r.who}", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                        }
                        Badge("${r.qty} шт", C.blueBg, C.blueTx)
                    }
                    if (i < ret.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            TotalCard("Не використано", "${PartsState.openReturnsCount} шт", fmtUah(PartsState.openReturnsSumUah))
        }

        // ---------- група 2: брак ----------
        SectionHead("Брак · по гарантії/пересорту")
        if (open.isEmpty()) {
            Note("відкритого браку немає — все чисто\n(брак відмічається в картці позиції: Взяв → брак)")
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                open.forEachIndexed { i, d ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(d.stamp.takeBeforeWord(), fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.width(64.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                d.reason + (if (d.comment.isNotBlank()) " · «${d.comment}»" else "") + " · ${d.who}",
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Badge("${d.qty} шт", C.amberBg, C.amber)
                    }
                    if (i < open.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            TotalCard("Брак", "${PartsState.openDefectsCount} шт", fmtUah(PartsState.openDefectsSumUah))
        }

        Note("розділ GSM додамо, коли з'явиться постачальник GSM")

        if (PartsState.acts.isNotEmpty()) {
            SectionHead("Акти повернення (внутрішні)")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                PartsState.acts.forEachIndexed { i, act ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("акт №${act.num} · ${act.month}", fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                            Text("${act.stamp} · ${act.items.size} позицій", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                        }
                        Badge(fmtUah(act.totalUah), C.neuBg, C.neuTx)
                    }
                    if (i < PartsState.acts.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            Note("факт повернення на сайті afm.com.ua адмін підтверджує вручну")
        }
    }
}

private fun String.takeBeforeWord(): String = substringBefore(" ")

// ---------- МІСЯЧНИЙ АКТ ПОВЕРНЕННЯ (брак + не використано) ----------

@Composable
fun ReturnActScreen(nav: NavState) {
    val open = PartsState.openDefects
    val ret = PartsState.openReturns
    val viewedD = remember { mutableStateMapOf<Int, Boolean>() }   // брак: переглянуто
    val viewedR = remember { mutableStateMapOf<Int, Boolean>() }   // не використано: переглянуто
    val qtyD = remember { mutableStateMapOf<Int, Int>() }          // брак: скільки в акт
    val qtyR = remember { mutableStateMapOf<Int, Int>() }
    var comment by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var created by remember { mutableStateOf<ReturnAct?>(null) }

    val selD = open.filter { viewedD[it.id] == true }
    val selR = ret.filter { viewedR[it.id] == true }
    val totalSum = selD.sumOf { d -> d.priceUah * (qtyD[d.id] ?: d.qty) } + selR.sumOf { r -> r.priceUah * (qtyR[r.id] ?: r.qty) }
    val totalQty = selD.sumOf { qtyD[it.id] ?: it.qty } + selR.sumOf { qtyR[it.id] ?: it.qty }

    DsScreen(
        title = "Повернення",
        onBack = { nav.back() },
        bottomBar = {
            if (created == null) {
                PillButton(
                    "Сформувати повернення",
                    icon = Icons.Rounded.Check,
                    enabled = totalQty > 0,
                    onClick = { confirm = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                PillButton("Готово", icon = Icons.Rounded.Check, onClick = { nav.reset(Screen.PARTS) }, modifier = Modifier.fillMaxWidth())
            }
        },
    ) {
        val act = created
        if (act != null) {
            // ---------- сформований акт ----------
            InfoRow {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = C.green, modifier = Modifier.size(15.dp))
                Text("акт №${act.num} сформовано · ${act.stamp}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.green)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
                Text("ПОВЕРНЕННЯ · ${act.month.uppercase()}", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                act.items.forEachIndexed { i, it ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${it.qty} шт", fontFamily = monoFamily(), fontSize = 12.sp, color = C.bodyTx, modifier = Modifier.width(52.dp))
                        Text(it.name, fontFamily = nunitoFamily(), fontSize = 12.5.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(fmtUah(it.sumUah), fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.accBright)
                            Badge(it.kind, if (it.kind == "брак") C.amberBg else C.blueBg, if (it.kind == "брак") C.amber else C.blueTx)
                        }
                    }
                    if (i < act.items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar).padding(top = 6.dp))
                }
                Text("разом: ${fmtUah(act.totalUah)}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.onBg, modifier = Modifier.padding(top = 10.dp))
                if (act.comment.isNotBlank()) Text("коментар: ${act.comment}", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 4.dp))
            }
            Note("відправте брак постачальнику і підтвердьте акт на сайті afm.com.ua")
            return@DsScreen
        }

        if (open.isEmpty() && ret.isEmpty()) {
            Note("немає позицій на повернення")
            return@DsScreen
        }

        InfoRow {
            Icon(Icons.Rounded.Undo, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(
                "${currentMonthLabel()} · пройдіть по кожній позиції: перегляньте і відмітьте галочкою, степером — скільки",
                fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
            )
        }

        // ---------- група «не використано» ----------
        if (ret.isNotEmpty()) {
            SectionHead("Не використано · повертаємо як є")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                ret.forEachIndexed { i, r ->
                    val v = viewedR[r.id] == true
                    val rq = qtyR[r.id] ?: r.qty
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CheckCircle(v) { viewedR[r.id] = !v }
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "не використано · ${r.stamp.takeBeforeWord()} · ${r.who}",
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StepQty(rq, onMinus = { if (rq > 1) qtyR[r.id] = rq - 1 }, onPlus = { if (rq < r.qty) qtyR[r.id] = rq + 1 })
                                Text("з ${r.qty}", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                            }
                            Text(fmtUah(r.priceUah * rq), fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    if (i < ret.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            TotalCard("Не використано", "${selR.sumOf { qtyR[it.id] ?: it.qty }} шт", fmtUah(selR.sumOf { r -> r.priceUah * (qtyR[r.id] ?: r.qty) }))
        }

        // ---------- група «брак» ----------
        if (open.isNotEmpty()) {
            SectionHead("Брак")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                open.forEachIndexed { i, d ->
                    val v = viewedD[d.id] == true
                    val rq = qtyD[d.id] ?: d.qty
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CheckCircle(v) { viewedD[d.id] = !v }
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${d.reason} · ${d.stamp.takeBeforeWord()} · брак ${d.qty} шт",
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StepQty(rq, onMinus = { if (rq > 1) qtyD[d.id] = rq - 1 }, onPlus = { if (rq < d.qty) qtyD[d.id] = rq + 1 })
                                Text("з ${d.qty}", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                            }
                            Text(fmtUah(d.priceUah * rq), fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    if (i < open.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            TotalCard("Брак", "${selD.sumOf { qtyD[it.id] ?: it.qty }} шт", fmtUah(selD.sumOf { d -> d.priceUah * (qtyD[d.id] ?: d.qty) }))
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(12.dp)) {
            InputField("Коментар до акта (не обовʼязково)", comment, { comment = it }, placeholder = "напр. «повернення дисплеїв за листопад»", singleLine = false)
        }
        TotalCard("Разом", "$totalQty шт", fmtUah(totalSum))
    }

    if (confirm) {
        val dRows = selD.map { it to (qtyD[it.id] ?: it.qty) }
        val rRows = selR.map { it to (qtyR[it.id] ?: it.qty) }
        AlertDialogConfirm(
            title = "Сформувати акт повернення?",
            text = "${dRows.size + rRows.size} позицій, $totalQty шт підуть у акт " +
                "(брак: ${dRows.sumOf { it.second }}, не використано: ${rRows.sumOf { it.second }}).\n" +
                "Акт — внутрішній документ; на сайті afm.com.ua підтвердьте вручну.",
            confirmLabel = "Сформувати",
            onCancel = { confirm = false },
        ) {
            created = PartsState.createReturnAct(dRows, rRows, comment.trim(), AppState.currentUser)
            confirm = false
            created?.let { AfmState.showToast("Акт №${it.num} сформовано") }
        }
    }
}

// ---------- СФОРМУВАТИ МІСЯЦЬ (залишки по розділах) ----------

@Composable
fun MonthFormScreen(nav: NavState) {
    DsScreen(
        title = "Сформувати місяць",
        onBack = { nav.back() },
    ) {
        InfoRow {
            Icon(Icons.Rounded.Receipt, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(
                "${currentMonthLabel()} · усе, що залишилося в ящику, по розділах",
                fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
            )
        }

        val afmItems = PartsState.items.filter { it.rootCategory.isNotBlank() }.sortedBy { it.name }
        val otherItems = PartsState.items.filter { it.rootCategory.isBlank() }.sortedBy { it.name }

        // ---------- розділ AFM ----------
        SectionHead("AFM · afm.com.ua")
        if (afmItems.isEmpty()) {
            Note("порожньо — приймайте поставки через AFM → Прийом поставки")
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                afmItems.forEachIndexed { i, p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                p.rootCategory + (if (p.category.isNotBlank()) " → ${p.category}" else ""),
                                fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${p.inBox} шт", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = C.onBg)
                            Text(fmtUah(p.priceUah * p.inBox), fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    if (i < afmItems.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            Tile(
                "РАЗОМ AFM",
                "${afmItems.sumOf { it.inBox }} шт",
                sub = "${afmItems.size} позицій · ${fmtUah(afmItems.sumOf { it.priceUah * it.inBox })}",
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // ---------- розділ GSM (заготовка) ----------
        SectionHead("GSM")
        Note("розділ GSM додамо, коли з'явиться постачальник GSM")

        // ---------- інше ----------
        if (otherItems.isNotEmpty()) {
            SectionHead("Інше")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                otherItems.forEachIndexed { i, p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${p.inBox} шт", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = C.onBg)
                            Text(fmtUah(p.priceUah * p.inBox), fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                    if (i < otherItems.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }

        TotalCard(
            "Разом у ящику",
            "${PartsState.totalInBox + PartsState.totalTaken} шт · ${PartsState.totalPositions} позицій",
            fmtUah(PartsState.items.sumOf { it.priceUah * it.inBox }),
        )
        Note("кількість включає резерв майстрів («на руках») · брак у ящик не входить")
    }
}

// ---------- ОБЛІК ЯЩИКА (деталізація плиток) ----------

@Composable
fun BoxLedgerScreen(nav: NavState) {
    DsScreen(
        title = "Ящик · облік",
        onBack = { nav.back() },
    ) {
        InfoRow {
            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(
                "${PartsState.totalPositions} позицій · ${PartsState.totalInBox} шт у ящику · ${PartsState.totalTaken} взято · " +
                    "${PartsState.totalUsed} використано · ${PartsState.openDefectsCount} брак",
                fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright,
            )
        }

        // ---------- хто що взяв ----------
        val takenByUser = PartsState.items
            .flatMap { p -> p.taken.map { Triple(it.user, p, it.qty) } }
            .groupBy({ it.first }, { it.second to it.third })
        if (takenByUser.isNotEmpty()) {
            SectionHead("Взято на руках у майстрів")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                takenByUser.forEach { (user, parts) ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(user, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg, modifier = Modifier.weight(1f))
                            Badge("${parts.sumOf { it.second }} шт", C.blueBg, C.blueTx)
                        }
                        parts.forEach { (p, qty) ->
                            Text(
                                "· ${p.name} — $qty шт",
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.bodyTx,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        // ---------- використано (журнал) ----------
        if (PartsState.usedLog.isNotEmpty()) {
            SectionHead("Використано · списано на ремонти")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                PartsState.usedLog.forEachIndexed { i, e ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                e.stamp + " · " + e.user + if (e.ticket.isNotBlank()) " · талон №${e.ticket}" else " · без талона",
                                fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Badge("${e.qty} шт", C.neuBg, C.neuTx)
                    }
                    if (i < PartsState.usedLog.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }

        // ---------- брак ----------
        if (PartsState.openDefects.isNotEmpty()) {
            SectionHead("Брак на повернення")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                PartsState.openDefects.forEachIndexed { i, d ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(d.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${d.reason}${if (d.comment.isNotBlank()) " · «${d.comment}»" else ""} · ${d.stamp.takeBeforeWord()} · ${d.who}",
                                fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Badge("${d.qty} шт", C.amberBg, C.amber)
                    }
                    if (i < PartsState.openDefects.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            TotalCard("Брак", "${PartsState.openDefectsCount} шт", fmtUah(PartsState.openDefectsSumUah))
        }

        // ---------- на повернення без браку ----------
        if (PartsState.openReturns.isNotEmpty()) {
            SectionHead("На повернення · не використано")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                PartsState.openReturns.forEachIndexed { i, r ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = C.onBg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                r.stamp.takeBeforeWord() + " · " + r.who,
                                fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Badge("${r.qty} шт", C.blueBg, C.blueTx)
                    }
                    if (i < PartsState.openReturns.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            TotalCard("Не використано", "${PartsState.openReturnsCount} шт", fmtUah(PartsState.openReturnsSumUah))
        }

        Note("натисніть на плитку на сторінці «Запчастини», щоб відкрити цей облік")
    }
}

// ---------- спільні діалоги ----------

@Composable
fun AlertDialogConfirm(title: String, text: String, confirmLabel: String, onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text(title, fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
        text = { Text(text, fontFamily = nunitoFamily(), fontSize = 13.5.sp) },
        confirmButton = { DialogTextBtn(confirmLabel, accent = true) { onConfirm() } },
        dismissButton = { DialogTextBtn("Скасувати") { onCancel() } },
    )
}
