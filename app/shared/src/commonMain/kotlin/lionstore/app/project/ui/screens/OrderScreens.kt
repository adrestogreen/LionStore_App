package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import lionstore.app.project.NavState
import lionstore.app.project.ui.AppState
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Chip
import lionstore.app.project.ui.CommentComposer
import lionstore.app.project.ui.Demo
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.DropdownField
import lionstore.app.project.ui.FloatingNavBar
import lionstore.app.project.ui.HistoryEntry
import lionstore.app.project.ui.IconGhostBtn
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.RoundIconBtn
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SearchBar
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.Selected
import lionstore.app.project.ui.Status
import lionstore.app.project.ui.Ticket
import lionstore.app.project.ui.StatusBadge
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.initialsOf
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nowStamp
import lionstore.app.project.ui.nunitoFamily
import lionstore.app.project.ui.plural
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.stampShort
import lionstore.app.project.ui.uah

// ---------- ЗАМОВЛЕННЯ (список) ----------

@Composable
fun OrdersListScreen(nav: NavState) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) } // 0 Усі · 1 Нові · 2 Замовлені · 3 Готові · 4 Завершені

    // Рефреш — раз на сесію (init і так синкить на старті), не на кожне відкриття екрана
    LaunchedEffect(Unit) {
        if (!ServerState.demoMode && ServerState.lastSync == null && !ServerState.syncing) ServerState.refresh()
    }

    val q = query.trim().lowercase()
    val visible = ServerState.orders.filter { o ->
        val haystack = "${o.num} ${o.title} ${o.client} ${o.phone}".lowercase()
        val qOk = q.isEmpty() ||
            haystack.contains(q) ||
            (q.isNotEmpty() && q.all { it.isDigit() } && o.phone.filter { it.isDigit() }.contains(q))
        val stOk = when (filter) {
            1 -> o.status == Status.ORDER_NEW
            2 -> o.status == Status.ORDERED
            3 -> o.status == Status.ORDER_READY
            4 -> o.status == Status.ORDER_DONE
            else -> true
        }
        qOk && stOk
    }

    DsScreen(
        title = "Замовлення",
        navBar = { FloatingNavBar(Screen.ORDERS) { nav.reset(it) } },
        fab = {
            RoundIconBtn(
                Icons.Rounded.Add, "Нове замовлення",
                bg = C.accBright, tint = C.onAccBright, size = 56.dp,
                onClick = { Selected.editOrder = false; nav.go(Screen.NEW_ORDER) },
            )
        },
        trailing = {
            if (!ServerState.demoMode) {
                IconGhostBtn(Icons.Rounded.Refresh, "Оновити з сервера") { ServerState.refresh() }
            }
            IconGhostBtn(Icons.Rounded.TrendingUp, "Статистика розділу") { nav.go(Screen.STATS) }
        },
        scrollable = false,
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ServerState.error?.let { err ->
                item(key = "error") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(C.redBg)
                            .clickable { ServerState.clearError() }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(err, fontFamily = monoFamily(), fontSize = 12.5.sp, color = C.red, modifier = Modifier.weight(1f))
                    }
                }
            }
            item(key = "search") { SearchBar(query, { query = it }, "Пошук замовлень") }
            item(key = "chips") {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Chip("Усі", selected = filter == 0) { filter = 0 }
                    Chip("Нові", selected = filter == 1) { filter = 1 }
                    Chip("Замовлені", selected = filter == 2) { filter = 2 }
                    Chip("Готові", selected = filter == 3) { filter = 3 }
                    Chip("Завершені", selected = filter == 4) { filter = 4 }
                }
            }
            item(key = "info") {
                InfoRow {
                    Text("знайдено: ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    Text("${visible.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
                    Text(" ${plural(visible.size, "замовлення", "замовлення", "замовлень")}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    if (ServerState.demoMode) {
                        Text("  · демо-дані", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.amber)
                    } else if (ServerState.lastSync != null) {
                        Text("  · синк ${stampShort(ServerState.lastSync!!)}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    }
                }
            }
            items(visible, key = { "o${it.num}" }) { o ->
                OrderCard(
                    o.num, o.dateTime, o.title,
                    o.client + if (o.orient > 0) " · ${uah(o.orient)}" else "",
                    o.status,
                    onClick = { Selected.order = ServerState.orders.indexOfFirst { it.num == o.num }.coerceAtLeast(0); nav.go(Screen.ORDER_DETAILS) },
                )
            }
            if (visible.isEmpty()) item(key = "empty") { Note("Нічого не знайдено — змініть пошук або фільтр") }
        }
    }
}

@Composable
fun OrderCard(num: String, date: String, title: String, desc: String, status: Status, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(C.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.heightIn(min = 22.dp).clip(CircleShape).background(C.accDark).padding(horizontal = 7.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(num, fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 10.sp, color = C.accBright, maxLines = 1)
            }
            Text(
                "#O$num · $date",
                fontFamily = monoFamily(), fontSize = 12.5.sp, color = C.muted,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            StatusBadge(status)
        }
        Text(title, fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = C.onBg, modifier = Modifier.padding(top = 5.dp), maxLines = 1)
        Text(desc, fontFamily = nunitoFamily(), fontSize = 12.5.sp, color = C.bodyTx, modifier = Modifier.padding(top = 2.dp), maxLines = 1)
    }
}

// ---------- НОВЕ ЗАМОВЛЕННЯ (створення / редагування) ----------

@Composable
fun NewOrderScreen(nav: NavState) {
    val editing = Selected.editOrder
    val src = if (editing) ServerState.orders.getOrNull(Selected.order) else null

    var title by remember { mutableStateOf(src?.title ?: "") }
    var desc by remember { mutableStateOf(src?.desc ?: "") }
    var client by remember { mutableStateOf(src?.client ?: "") }
    var phone by remember { mutableStateOf(src?.phone ?: "") }
    var orient by remember { mutableStateOf(src?.orient?.takeIf { it > 0 }?.toString() ?: "") }
    var finalPrice by remember { mutableStateOf(src?.finalPrice?.takeIf { it > 0 }?.toString() ?: "") }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    // при створенні статус «новий» присвоюється автоматично; змінювати можна при редагуванні
    val statusOptions = listOf("Новий", "Замовлено", "Готове", "Завершене")
    val statusValues = listOf(Status.ORDER_NEW, Status.ORDERED, Status.ORDER_READY, Status.ORDER_DONE)
    var statusIdx by remember { mutableStateOf(statusValues.indexOf(src?.status).coerceAtLeast(0)) }

    DsScreen(
        title = if (editing) "Редагувати замовлення" else "Нове замовлення",
        onBack = { nav.back() },
        bottomBar = {
            PillButton(
                if (saving) "зберігаю…" else if (editing) "Зберегти зміни" else "Створити замовлення",
                icon = Icons.Rounded.Check,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (saving) return@PillButton
                    saving = true
                    saveError = null
                    ServerState.saveOrder(
                        editing = editing, num = src?.num,
                        title = title, desc = desc, client = client, phone = phone,
                        status = if (editing) statusValues[statusIdx] else Status.ORDER_NEW,
                        orient = orient.toIntOrNull() ?: 0, finalPrice = finalPrice.toIntOrNull() ?: 0,
                        onDone = { idx ->
                            saving = false
                            Selected.order = idx
                            nav.back()
                        },
                        onFail = { msg ->
                            saving = false
                            saveError = msg
                        },
                    )
                },
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InputField("НАЗВА", title, { title = it }, placeholder = "Наприклад: Захисне скло iPhone 13")
            InputField("ОПИС", desc, { desc = it }, placeholder = "Деталі замовлення…", singleLine = false)
            InputField("КЛІЄНТ (ПІБ)", client, { client = it }, placeholder = "Прізвище Імʼя По батькові")
            InputField("ТЕЛЕФОН", phone, { phone = it }, placeholder = "+380 50 111 22 33")
            if (editing) {
                DropdownField("СТАТУС ЗАМОВЛЕННЯ", statusOptions, statusIdx) { statusIdx = it }
            }
            InputField("ОРІЄНТОВНА ЦІНА (₴)", orient, { orient = it }, placeholder = "0", numeric = true)
            InputField("ФІНАЛЬНА ЦІНА (₴)", finalPrice, { finalPrice = it }, placeholder = "0", numeric = true)
        }
        saveError?.let { Note("⚠ помилка збереження: $it") }
        Note("статус «новий» присвоюється автоматично · фінальна ціна 0 ₴ — поки не вказано явно · орієнтовна видна у списку")
    }
}

// ---------- ДЕТАЛІ ЗАМОВЛЕННЯ ----------

@Composable
fun OrderDetailsScreen(nav: NavState) {
    val o = ServerState.orders[Selected.order]
    var showComment by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var converting by remember { mutableStateOf(false) }
    DsScreen(
        title = "Замовлення #O${o.num}",
        onBack = { nav.back() },
        bottomBar = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    "Редагувати",
                    modifier = Modifier.weight(1f),
                    onClick = { Selected.editOrder = true; nav.go(Screen.NEW_ORDER) },
                )
                RoundIconBtn(Icons.Rounded.Build, "Конвертувати в талон", size = 42.dp, onClick = {
                    if (converting) return@RoundIconBtn
                    converting = true
                    // конвертація — логіка бота: клієнт з замовлення, виконавець — поточний користувач (правиться в талоні)
                    ServerState.convertOrder(
                        o.num, AppState.userFirstName,
                        onDone = { idx ->
                            converting = false
                            Selected.ticket = idx
                            nav.go(Screen.TICKET_DETAILS)
                        },
                        onFail = { msg ->
                            converting = false
                            ServerState.raiseError(msg)
                        },
                    )
                })
                RoundIconBtn(Icons.Rounded.Print, "Друк замовлення", size = 42.dp, onClick = {})
                RoundIconBtn(Icons.Rounded.Delete, "Видалити замовлення", size = 42.dp, onClick = { confirmDelete = true })
                RoundIconBtn(Icons.Rounded.Comment, "Створити коментар", size = 42.dp, onClick = { showComment = true })
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(10.dp)) {
            Text(o.title, fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = C.onBg)
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("створено ${o.dateTime}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted, modifier = Modifier.weight(1f))
                StatusBadge(o.status)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Tile("КЛІЄНТ", o.client, modifier = Modifier.weight(1f).fillMaxHeight(), maxLines = 3)
            Tile("ТЕЛЕФОН", o.phone, modifier = Modifier.weight(1f).fillMaxHeight(), maxLines = 1, valueSize = 15.sp)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.cardHigh).padding(horizontal = 11.dp, vertical = 7.dp)) {
            Text("ОПИС", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
            Text(
                o.desc.ifBlank { "—" },
                fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.bodyTx,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Tile("ФІНАЛЬНА ЦІНА", uah(o.finalPrice), modifier = Modifier.fillMaxWidth())
        SectionHead("Коментарі (${o.comments.size})")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            if (o.comments.isEmpty()) {
                Text("Ще немає коментарів", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(6.dp))
            }
            o.comments.forEach { c ->
                CommentRow(initialsOf(c.author), c.author, c.text, c.time)
            }
        }
    }
    if (showComment) {
        CommentComposer(
            onSend = { ServerState.addOrderComment(o.num, it); showComment = false },
            onDismiss = { showComment = false },
        )
    }
    if (confirmDelete) {
        AlertDialogConfirm(
            title = "Видалити замовлення #O${o.num}?",
            text = "${o.title}\n\nЗамовлення буде скасоване у базі (сумісно з ботом) і зникне зі списків. Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { confirmDelete = false },
        ) {
            confirmDelete = false
            ServerState.deleteOrder(
                o.num,
                onDone = { nav.back() },
                onFail = { msg -> ServerState.raiseError(msg) },
            )
        }
    }
}
