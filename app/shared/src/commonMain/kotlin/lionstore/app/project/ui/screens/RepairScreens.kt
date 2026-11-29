package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import lionstore.app.project.NavState
import lionstore.app.project.afm.AfmState
import lionstore.app.project.ui.AppState
import lionstore.app.project.ui.C
import lionstore.app.project.ui.CommentComposer
import lionstore.app.project.ui.Demo
import lionstore.app.project.ui.DropdownChip
import lionstore.app.project.ui.DropdownField
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.FloatingNavBar
import lionstore.app.project.ui.HistoryEntry
import lionstore.app.project.ui.HistoryItem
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
import lionstore.app.project.ui.StatusBadge
import lionstore.app.project.ui.Ticket
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.initialsOf
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nowStamp
import lionstore.app.project.ui.nunitoFamily
import lionstore.app.project.ui.parseStampDate
import lionstore.app.project.ui.plural
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.stampShort
import lionstore.app.project.ui.ticketShareText
import lionstore.app.project.ui.today
import lionstore.app.project.ui.uah

// ---------- спільна картка талона у списках ----------

@Composable
fun TicketCard(
    num: String, date: String, model: String, desc: String,
    status: Status, onClick: () -> Unit,
) {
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
                "#$num · $date",
                fontFamily = monoFamily(), fontSize = 12.5.sp, color = C.muted,
                modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            StatusBadge(status)
        }
        Text(
            model,
            fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp,
            color = C.onBg, modifier = Modifier.padding(top = 5.dp), maxLines = 1,
        )
        Text(desc, fontFamily = nunitoFamily(), fontSize = 12.5.sp, color = C.bodyTx, modifier = Modifier.padding(top = 2.dp), maxLines = 1)
    }
}

// ---------- РЕМОНТ (список) ----------

/** «Усі талони» — з завершеними; «Усі активні» — без завершених. */
private val repairStatusFilters: List<Pair<String, (Ticket) -> Boolean>> = listOf(
    "Усі талони" to { true },
    "Усі активні" to { it.status != Status.DONE },
    "На узгодженні" to { it.status == Status.AGREED },
    "В процесі" to { it.status == Status.IN_PROGRESS },
    "Чекає запчастин" to { it.status == Status.WAIT_PARTS },
    "Готові до видачі" to { it.status == Status.READY },
    "Прострочені" to { it.effectiveStatus == Status.OVERDUE },
    "Завершені" to { it.status == Status.DONE },
)

@Composable
fun RepairListScreen(nav: NavState) {
    var query by remember { mutableStateOf("") }
    var statusIdx by remember { mutableIntStateOf(1) } // дефолт — «Усі активні» (завершені — окремим фільтром)
    var execIdx by remember { mutableIntStateOf(0) }

    // жива база: при вході в розділ підтягуємо свіжі дані з сервера
    // Рефреш — раз на сесію (init і так синкить на старті), а не на кожне відкриття екрана:
    // кожен рефреш — це ~7 HTTP-запитів і перечитування всієї бази
    LaunchedEffect(Unit) {
        if (!ServerState.demoMode && ServerState.lastSync == null && !ServerState.syncing) ServerState.refresh()
    }

    // виконавці — канонічний список з бази (/workers): поточний акаунт першим, поняття «Я» немає
    val execOptions = remember(ServerState.workers, AppState.currentUser) {
        listOf(AppState.userFirstName, "Усі виконавці") + ServerState.workers.filter { it != AppState.userFirstName }
    }
    val execSel = execIdx.coerceIn(0, execOptions.lastIndex)
    val execName = when (execSel) {
        0 -> AppState.userFirstName // за замовчуванням — тільки талони поточного акаунта
        1 -> null                   // усі виконавці
        else -> execOptions[execSel]
    }

    val q = query.trim().lowercase()
    val visible = ServerState.tickets.filter { t ->
        val haystack = "${t.num} ${t.model} ${t.client} ${t.phone} ${t.effectiveStatus.label}".lowercase()
        val qOk = q.isEmpty() ||
            haystack.contains(q) ||
            (q.isNotEmpty() && q.all { it.isDigit() } && t.phone.filter { it.isDigit() }.contains(q))
        val stOk = repairStatusFilters[statusIdx].second(t)
        val exOk = execName == null || t.master == execName
        qOk && stOk && exOk
    }

    DsScreen(
        title = "Ремонт",
        navBar = { FloatingNavBar(Screen.REPAIR) { nav.reset(it) } },
        fab = {
            RoundIconBtn(
                Icons.Rounded.Add, "Новий талон",
                bg = C.accBright, tint = C.onAccBright, size = 56.dp,
                onClick = { Selected.editTicket = false; nav.go(Screen.NEW_TICKET) },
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
        // Ліниве рендерення: тисячі талонів не компонуються одразу, а тільки видимі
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
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = C.red, modifier = Modifier.size(17.dp))
                        Text(err, fontFamily = monoFamily(), fontSize = 12.5.sp, color = C.red, modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
            item(key = "search") { SearchBar(query, { query = it }, "Пошук: номер · ПІБ · телефон · модель") }
            item(key = "chips") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownChip("Статус", repairStatusFilters.map { it.first }, statusIdx) { statusIdx = it }
                    DropdownChip("", execOptions, execSel) { execIdx = it }
                }
            }
            item(key = "info") {
                InfoRow {
                    Text("знайдено: ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    Text("${visible.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
                    Text(" ${plural(visible.size, "талон", "талони", "талонів")}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    if (ServerState.demoMode) {
                        Text("  · демо-дані", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.amber)
                    }
                }
            }
            items(visible, key = { "t${it.num}" }) { t ->
                TicketCard(
                    t.num, t.dateTime, t.model,
                    "${t.client} · майстер ${t.master}", t.effectiveStatus,
                    onClick = {
                        Selected.ticket = ServerState.tickets.indexOfFirst { it.num == t.num }.coerceAtLeast(0)
                        nav.go(Screen.TICKET_DETAILS)
                    },
                )
            }
            if (visible.isEmpty()) item(key = "empty") { Note("Нічого не знайдено — змініть пошук або фільтри") }
        }
    }
}

// ---------- ТАЛОН · ДЕТАЛІ ----------

@Composable
fun TicketDetailsScreen(nav: NavState) {
    val t = ServerState.tickets[Selected.ticket]
    val clipboard = LocalClipboardManager.current
    var showComment by remember { mutableStateOf(false) }
    var showEarnings by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    DsScreen(
        title = "Талон #${t.num}",
        onBack = { nav.back() },
        // Видалення — у правому верхньому кутку: подалі від робочих дій, щоб не натрапити випадково
        trailing = {
            RoundIconBtn(
                Icons.Rounded.Delete, "Видалити талон",
                bg = C.redBg, tint = C.red, onClick = { confirmDelete = true },
            )
        },
        bottomBar = {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    "Редагувати", icon = Icons.Rounded.Edit,
                    modifier = Modifier.weight(1f),
                    onClick = { Selected.editTicket = true; nav.go(Screen.NEW_TICKET) },
                )
                RoundIconBtn(Icons.Rounded.Savings, "В записник заробітку", onClick = { showEarnings = true })
                RoundIconBtn(Icons.Rounded.Comment, "Надіслати коментар", onClick = { showComment = true })
                RoundIconBtn(Icons.Rounded.ContentCopy, "Копіювати талон", onClick = {
                    clipboard.setText(AnnotatedString(ticketShareText(t)))
                    AfmState.showToast("Скопійовано — встав у месенджер")
                })
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(10.dp)) {
            Text(t.model, fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = C.onBg)
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("створено ${t.dateTime}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted, modifier = Modifier.weight(1f))
                StatusBadge(t.effectiveStatus)
            }
            if (t.orderRef != null) {
                Text(
                    "з замовлення ${t.orderRef} →",
                    fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright,
                    modifier = Modifier.padding(top = 5.dp),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Tile("КЛІЄНТ", t.client, modifier = Modifier.weight(1f).fillMaxHeight(), maxLines = 3)
            Tile("ТЕЛЕФОН", t.phone, modifier = Modifier.weight(1f).fillMaxHeight(), maxLines = 1, valueSize = 15.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("ВИКОНАВЕЦЬ", t.master, modifier = Modifier.weight(1f))
            Tile("ФІНАЛЬНА ЦІНА", if (t.finalPrice > 0) uah(t.finalPrice) else "—", modifier = Modifier.weight(1f))
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.cardHigh).padding(horizontal = 11.dp, vertical = 7.dp)) {
            Text("ОПИС НЕСПРАВНОСТІ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
            Text(
                t.problem.ifBlank { "—" },
                fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.bodyTx,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.cardHigh).padding(horizontal = 11.dp, vertical = 7.dp)) {
            Text("ОРІЄНТОВНА ВАРТІСТЬ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
            Text(
                t.orientCost.ifBlank { "—" },
                fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.bodyTx,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.cardHigh).padding(horizontal = 11.dp, vertical = 7.dp)) {
            Text("ТЕРМІН РЕМОНТУ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
            Text(
                t.dueDate,
                fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.onBg,
                modifier = Modifier.padding(top = 3.dp),
            )
            val sub = when {
                t.status == Status.DONE -> "талон завершений · строк 90 днів з дня прийому"
                t.daysToDue < 0 -> "прострочено на ${-t.daysToDue} дн. · строк 90 днів з дня прийому"
                t.daysToDue == 0L -> "останній день строку"
                else -> "залишилось ${t.daysToDue} дн. · строк 90 днів з дня прийому"
            }
            Text(
                sub,
                fontFamily = monoFamily(), fontSize = 11.sp,
                color = if (t.status != Status.DONE && t.daysToDue < 0) C.red else C.muted,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        SectionHead("Історія змін")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            if (t.history.isEmpty()) {
                Text("Ще немає записів", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(6.dp))
            }
            t.history.asReversed().forEach { h ->
                HistoryItem(stampShort(h.time), h.text)
            }
        }
        SectionHead("Коментарі (${t.comments.size})")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            if (t.comments.isEmpty()) {
                Text("Ще немає коментарів", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(6.dp))
            }
            t.comments.forEach { c ->
                CommentRow(initialsOf(c.author), c.author, c.text, c.time)
            }
        }
    }
    if (showComment) {
        CommentComposer(
            onSend = { ServerState.addTicketComment(t.num, it); showComment = false },
            onDismiss = { showComment = false },
        )
    }
    if (showEarnings) {
        EarningsEntryDialog(
            ticketNum = t.num,
            initialUser = if (ServerState.demoMode)
                Demo.team.firstOrNull { it.name.substringBefore(" ") == t.master }?.name ?: AppState.currentUser
            else t.master,
            onDone = { showEarnings = false },
        )
    }
    if (confirmDelete) {
        AlertDialogConfirm(
            title = "Видалити талон #${t.num}?",
            text = "${t.model}\n\nТалон буде скасований у базі (сумісно з ботом) і зникне зі списків. Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { confirmDelete = false },
        ) {
            confirmDelete = false
            ServerState.deleteTicket(
                t.num,
                onDone = { nav.back() },
                onFail = { msg -> ServerState.raiseError(msg) },
            )
        }
    }
}

@Composable
fun CommentRow(initials: String, name: String, text: String, time: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(C.accDark),
            contentAlignment = Alignment.Center,
        ) {
            Text(initials, fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = C.accBright)
        }
        Column {
            Text(name, fontFamily = monoFamily(), fontSize = 11.sp, color = C.accBright)
            Text(text, fontFamily = nunitoFamily(), fontSize = 13.sp, color = C.bodyTx, modifier = Modifier.padding(top = 2.dp))
            if (time != null) {
                Text(time, fontFamily = monoFamily(), fontSize = 10.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

@Composable
fun Avatar(initials: String, size: Int = 26) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(C.accDark),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = if (size > 30) 14.sp else 9.5.sp, color = C.accBright)
    }
}

// ---------- НОВИЙ ТАЛОН (створення / редагування) ----------

@Composable
fun NewTicketScreen(nav: NavState) {
    val editing = Selected.editTicket
    val src = if (editing) ServerState.tickets.getOrNull(Selected.ticket) else null

    var model by remember { mutableStateOf(src?.model ?: "") }
    var problem by remember { mutableStateOf(src?.problem ?: "") }
    var client by remember { mutableStateOf(src?.client ?: "") }
    var phone by remember { mutableStateOf(src?.phone ?: "") }
    var orientCost by remember { mutableStateOf(src?.orientCost ?: "") }
    var finalPrice by remember { mutableStateOf(src?.finalPrice?.takeIf { it > 0 }?.toString() ?: "") }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val masters = if (ServerState.demoMode)
        Demo.team.map { it.name.substringBefore(" ") }
    else ServerState.workers.ifEmpty { listOf(AppState.userFirstName) }
    var execIdx by remember { mutableStateOf(masters.indexOf(src?.master ?: AppState.userFirstName).coerceAtLeast(0)) }

    // при створенні — без «Завершений» і без «Прострочено» (прострочено ставиться тільки автоматично)
    val statusOptions = if (editing)
        listOf("На узгодженні", "В процесі", "Чекає запчастин", "Готовий до видачі", "Завершений")
    else
        listOf("На узгодженні", "В процесі", "Чекає запчастин", "Готовий до видачі")
    val statusValues = if (editing)
        listOf(Status.AGREED, Status.IN_PROGRESS, Status.WAIT_PARTS, Status.READY, Status.DONE)
    else
        listOf(Status.AGREED, Status.IN_PROGRESS, Status.WAIT_PARTS, Status.READY)
    var statusIdx by remember {
        mutableStateOf(
            if (editing) {
                val i = src?.status?.let { statusValues.indexOf(it) } ?: -1
                if (i >= 0) i else 1 // OVERDUE/інші → «В процесі»
            } else 0
        )
    }
    var askEarnings by remember { mutableStateOf(false) }
    var savedNum by remember { mutableStateOf("") }

    DsScreen(
        title = if (editing) "Редагувати талон #${src?.num}" else "Новий талон",
        onBack = { nav.back() },
        bottomBar = {
            PillButton(
                if (saving) "зберігаю…" else if (editing) "Зберегти зміни" else "Створити талон",
                icon = Icons.Rounded.Check,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (saving) return@PillButton
                    val newStatus = statusValues[statusIdx]
                    val oldStatus = src?.status
                    saving = true
                    saveError = null
                    ServerState.saveTicket(
                        editing = editing, num = src?.num,
                        model = model, problem = problem, client = client, phone = phone,
                        master = masters[execIdx], status = newStatus,
                        orientCost = orientCost, finalPrice = finalPrice.toIntOrNull() ?: 0,
                        onDone = { idx ->
                            saving = false
                            Selected.ticket = idx
                            if (newStatus == Status.DONE && oldStatus != Status.DONE) {
                                // талон завершено — одразу пропонуємо записати заробіток у журнал
                                savedNum = ServerState.tickets.getOrNull(idx)?.num ?: ""
                                askEarnings = true
                            } else {
                                nav.back()
                            }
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
            InputField("МОДЕЛЬ ТЕХНІКИ", model, { model = it }, placeholder = "Наприклад: iPhone 13 Pro")
            InputField("ОПИС НЕСПРАВНОСТІ", problem, { problem = it }, placeholder = "Що з технікою, що вже перевірено…", singleLine = false)
            InputField("КЛІЄНТ (ПІБ)", client, { client = it }, placeholder = "Прізвище Імʼя По батькові")
            InputField("ТЕЛЕФОН", phone, { phone = it }, placeholder = "+380 67 555 12 30")
            DropdownField("ВИКОНАВЕЦЬ", masters, execIdx) { execIdx = it }
            DropdownField("СТАТУС РЕМОНТУ", statusOptions, statusIdx) { statusIdx = it }
            InputField(
                "ОРІЄНТОВНА ВАРТІСТЬ", orientCost, { orientCost = it },
                placeholder = "Що озвучували клієнту під час прийому — будь-який текст…",
                singleLine = false,
            )
            if (editing) {
                InputField("ФІНАЛЬНА ЦІНА (₴)", finalPrice, { finalPrice = it }, placeholder = "0 — поки не вказано", numeric = true)
            }
        }
        saveError?.let { Note("⚠ помилка збереження: $it") }
        Note(
            "орієнтовна вартість — довільний текст · фінальну ціну задає виконавець при редагуванні · " +
                "термін ремонту — 90 днів від дати прийому",
        )
    }
    if (askEarnings) {
        EarningsEntryDialog(
            ticketNum = savedNum,
            initialUser = AppState.currentUser,
            onDone = { askEarnings = false; nav.back() },
        )
    }
}

// ---------- ВИСЯКИ (реальні, з даних) ----------

@Composable
fun HangsScreen(nav: NavState) {
    // прострочені + активні з дедлайном ≤ 14 днів; замовлення — старше 14 днів (ТЗ 5.3)
    val overdue = ServerState.tickets.filter { it.effectiveStatus == Status.OVERDUE }
    val nearDue = ServerState.tickets
        .filter {
            it.effectiveStatus != Status.DONE && it.effectiveStatus != Status.OVERDUE && it.daysToDue in 0..14
        }
        .sortedBy { it.daysToDue }
    val staleOrders = ServerState.orders.filter { o ->
        o.status != Status.ORDER_DONE && (
            runCatching { parseStampDate(o.dateTime) }.getOrNull()?.let { created ->
                today().toEpochDays() - created.toEpochDays() > 14
            } == true
            )
    }

    DsScreen(title = "Висяки", onBack = { nav.back() }) {
        InfoRow {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(
                "талонів на контролі: ${overdue.size + nearDue.size} · замовлень старше 14 дн.: ${staleOrders.size}",
                fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
            )
        }
        if (overdue.isEmpty() && nearDue.isEmpty() && staleOrders.isEmpty()) {
            Note("все під контролем — висяків немає")
        }
        overdue.forEach { t ->
            TicketCard(
                t.num, t.dateTime, t.model,
                "${t.client} · прострочено на ${-t.daysToDue} дн. · майстер ${t.master}",
                Status.OVERDUE,
                onClick = {
                    Selected.ticket = ServerState.tickets.indexOfFirst { it.num == t.num }.coerceAtLeast(0)
                    nav.go(Screen.TICKET_DETAILS)
                },
            )
        }
        nearDue.forEach { t ->
            TicketCard(
                t.num, t.dateTime, t.model,
                "${t.client} · дедлайн через ${t.daysToDue} дн. · майстер ${t.master}",
                Status.IN_PROGRESS,
                onClick = {
                    Selected.ticket = ServerState.tickets.indexOfFirst { it.num == t.num }.coerceAtLeast(0)
                    nav.go(Screen.TICKET_DETAILS)
                },
            )
        }
        staleOrders.forEach { o ->
            OrderCard(
                o.num, o.dateTime, o.title,
                "${o.client} · замовлення без руху понад 14 днів",
                Status.EXPECTED,
                onClick = {
                    Selected.order = ServerState.orders.indexOfFirst { it.num == o.num }.coerceAtLeast(0)
                    nav.go(Screen.ORDER_DETAILS)
                },
            )
        }
        Note("дедлайн талона — 90 днів з дня прийому · замовлення — 14 днів (ТЗ 5.3)")
    }
}
