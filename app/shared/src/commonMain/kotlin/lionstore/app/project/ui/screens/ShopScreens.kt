package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lionstore.app.project.NavState
import lionstore.app.project.afm.AfmState
import lionstore.app.project.afm.CartState
import lionstore.app.project.afm.CatalogSection
import lionstore.app.project.afm.CatalogState
import lionstore.app.project.afm.ReceiptState
import lionstore.app.project.server.TeamMember
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Chip
import lionstore.app.project.ui.Demo
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.FloatingNavBar
import lionstore.app.project.ui.HistoryItem
import lionstore.app.project.ui.IconGhostBtn
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.Pill2Button
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.Selected
import lionstore.app.project.ui.RoundIconBtn
import lionstore.app.project.ui.FormField
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SearchBar
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.Segmented
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.Status
import lionstore.app.project.ui.StatusBadge
import lionstore.app.project.ui.StepQty
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.TotalCard
import lionstore.app.project.ui.initialsOf
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nunitoFamily
import lionstore.app.project.ui.parseStampDate
import lionstore.app.project.ui.plural
import lionstore.app.project.ui.stampShort
import lionstore.app.project.ui.uah

// ---------- МАГАЗИН (каталог товарів: розділи → категорії → товари) ----------

@Composable
fun ShopListScreen(nav: NavState) {
    var query by remember { mutableStateOf("") }
    var showAddSection by remember { mutableStateOf(false) }
    // пошук і сітка розділів — поза LazyColumn (remember недоступний у LazyListScope)
    val results = remember(query, CatalogState.dataVersion) { CatalogState.searchItems(query) }
    val sectionRows = CatalogState.sections.chunked(2)
    DsScreen(
        title = "Магазин",
        navBar = { FloatingNavBar(Screen.SHOP) { nav.reset(it) } },
        trailing = {
            IconGhostBtn(Icons.Rounded.TrendingUp, "Продажі і статистика") { nav.go(Screen.SALES) }
            Pill2Button("Клієнти", Icons.Rounded.People, ghost = true) { nav.go(Screen.CLIENTS) }
        },
        // кошик — завжди праворуч знизу над навбаром (ТЗ 30.11); цифра — коли щось обрано
        fab = {
            Row(
                Modifier
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(C.accBright)
                    .clickable { nav.go(Screen.SALE) }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Icon(Icons.Rounded.ShoppingCart, contentDescription = "Кошик", tint = C.onAccBright, modifier = Modifier.size(22.dp))
                if (CartState.itemsCount > 0) {
                    Text(
                        "${CartState.itemsCount}",
                        fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = C.onAccBright,
                    )
                }
            }
        },
        bottomBar = {
            PillButton("Створити розділ", icon = Icons.Rounded.Add, onClick = { showAddSection = true })
        },
        scrollable = false,
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "search") { SearchBar(query, { query = it }, "Пошук товарів: назва · бренд · характеристика") }
            if (query.isNotBlank()) {
                // глобальний пошук по каталогу (назва, бренд, значення характеристик, примітка) — лінивий список
                item(key = "info") {
                    InfoRow {
                        Text("знайдено: ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                        Text("${results.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
                        Text(" ${plural(results.size, "товар", "товари", "товарів")}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    }
                }
                items(results, key = { "s${it.id}" }) { item ->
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
                if (results.isEmpty()) item(key = "empty") { Note("Нічого не знайдено — спробуйте інше слово") }
            } else {
                item(key = "pills") {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Pill2Button("Склад", Icons.Rounded.Inventory2, ghost = true, modifier = Modifier.weight(1f)) { nav.go(Screen.INVENTORY) }
                        Pill2Button("Послуги", Icons.Rounded.Build, ghost = true, modifier = Modifier.weight(1f)) { nav.go(Screen.SERVICES) }
                        Pill2Button("Продажі", Icons.Rounded.Receipt, ghost = true, modifier = Modifier.weight(1f)) { nav.go(Screen.SALES) }
                    }
                }
                item(key = "info") {
                    InfoRow {
                        Text("${CatalogState.sections.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
                        Text(" ${plural(CatalogState.sections.size, "розділ", "розділи", "розділів")} · ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                        Text("${CatalogState.items.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
                        Text(" ${plural(CatalogState.items.size, "товар", "товари", "товарів")}", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
                    }
                }
                // сітка розділів (2 у ряд) — як у каталогах: картка з назвою та іконкою типу
                items(sectionRows.size, key = { "sr$it" }) { idx ->
                    val row = sectionRows[idx]
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { s ->
                            CatalogSectionCard(s, Modifier.weight(1f)) {
                                Selected.catSection = s.id
                                Selected.catFilters = emptyMap()
                                Selected.catPriceMin = null
                                Selected.catPriceMax = null
                                nav.go(Screen.SHOP_SECTION)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (CatalogState.sections.isEmpty()) item(key = "empty") { Note("розділів ще немає — створіть перший кнопкою внизу") }
                item(key = "note") { Note("розділ → категорії → товари · характеристики розділу стають фільтрами") }
            }
        }
    }
    if (showAddSection) {
        ShopNameInputDialog(
            title = "Новий розділ каталогу",
            label = "Назва розділу",
            placeholder = "напр. Зарядні пристрої",
            onDismiss = { showAddSection = false },
        ) {
            CatalogState.addSection(it)
            showAddSection = false
        }
    }
}

/** Картка розділу у сітці каталогу: назва + кількість + іконка за типом розділу (без фото — ТЗ 30.11). */
@Composable
private fun CatalogSectionCard(s: CatalogSection, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .heightIn(min = 108.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(C.card)
            .clickable(onClick = onClick)
            .padding(13.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                s.name,
                fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = C.onBg,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${CatalogState.itemCount(s.id)} ${plural(CatalogState.itemCount(s.id), "товар", "товари", "товарів")}",
                fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Icon(catalogIcon(s), contentDescription = null, tint = C.accIco, modifier = Modifier.size(34.dp))
        }
    }
}

// ---------- КЛІЄНТИ ----------

@Composable
fun ClientsScreen(nav: NavState) {
    var query by remember { mutableStateOf("") }
    val clients = ServerState.clientRecords()
    val visible = if (query.isBlank()) clients else clients.filter {
        it.name.contains(query, ignoreCase = true) || it.phone.contains(query, ignoreCase = true)
    }
    DsScreen(
        title = "Клієнти",
        onBack = { nav.back() },
        trailing = {
            IconGhostBtn(Icons.Rounded.Refresh, "Оновити базу клієнтів") {
                ServerState.refreshClients(onFail = { msg -> AfmState.showToast("Не вдалося оновити клієнтів: $msg") })
            }
        },
        scrollable = false,
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "search") { SearchBar(query, { query = it }, "Пошук: імʼя · телефон") }
            item(key = "info") {
                InfoRow {
                    Text("${clients.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
                    Text(
                        if (ServerState.demoMode) " ${plural(clients.size, "клієнт", "клієнти", "клієнтів")} · демо: рахунок на льоту"
                        else " ${plural(clients.size, "клієнт", "клієнти", "клієнтів")}",
                        fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
                    )
                }
            }
            items(visible) { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(C.card)
                        .clickable {
                            Selected.client = clients.indexOf(c).coerceAtLeast(0)
                            nav.go(Screen.CLIENT_DETAILS)
                        }
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Avatar(initialsOf(c.name))
                    Column(Modifier.weight(1f)) {
                        Text(c.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg)
                        Text(
                            c.phone.ifBlank { "телефон не вказано" },
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "${c.tickets.size} ${plural(c.tickets.size, "талон", "талони", "талонів")}",
                            fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                        )
                        Text(
                            "${c.orders.size} ${plural(c.orders.size, "замовлення", "замовлення", "замовлень")}",
                            fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(18.dp))
                }
            }
            if (visible.isEmpty()) {
                item(key = "empty") {
                    Note(
                        if (clients.isEmpty()) "Поки немає клієнтів — створіть перший талон або замовлення"
                        else "Нічого не знайдено — змініть пошук",
                    )
                }
            } else {
                item(key = "note") { Note("клієнти обʼєднуються за номером телефону · останні звернення — вгорі") }
            }
        }
    }
}

// ---------- КЛІЄНТ (картка) ----------

@Composable
fun ClientDetailsScreen(nav: NavState) {
    val client = ServerState.clientRecords().getOrNull(Selected.client)
    DsScreen(
        title = "Клієнт",
        onBack = { nav.back() },
    ) {
        if (client == null) {
            Note("Клієнта не знайдено")
            return@DsScreen
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(C.card)
                .padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(initialsOf(client.name), size = 44)
            Column(Modifier.weight(1f)) {
                Text(client.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = C.onBg)
                Text(
                    client.phone.ifBlank { "телефон не вказано" },
                    fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        InfoRow {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text("талони ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
            Text("${client.tickets.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
            Text(" · замовлення ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
            Text("${client.orders.size}", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
        }
        SectionHead("Історія звернень")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            // талони + замовлення клієнта, найсвіжіші вгорі (рахуються один раз на клієнта)
            val history = remember(client) {
                buildList {
                    client.tickets.forEachIndexed { i, t -> add(Triple(t.dateTime, true, i)) }
                    client.orders.forEachIndexed { i, o -> add(Triple(o.dateTime, false, i)) }
                }.sortedByDescending { runCatching { parseStampDate(it.first).toEpochDays() }.getOrDefault(0L) }
            }
            if (history.isEmpty()) {
                Text("Ще немає звернень", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(6.dp))
            }
            history.forEach { (stamp, isTicket, idx) ->
                Box(Modifier.fillMaxWidth().clickable {
                    if (isTicket) {
                        Selected.ticket = ServerState.tickets.indexOfFirst { it === client.tickets[idx] }.coerceAtLeast(0)
                        nav.go(Screen.TICKET_DETAILS)
                    } else {
                        Selected.order = ServerState.orders.indexOfFirst { it === client.orders[idx] }.coerceAtLeast(0)
                        nav.go(Screen.ORDER_DETAILS)
                    }
                }) {
                    if (isTicket) {
                        val t = client.tickets[idx]
                        HistoryItem(
                            stampShort(stamp), "Талон #${t.num} · ${t.model}",
                            trailing = { StatusBadge(t.effectiveStatus) },
                        )
                    } else {
                        val o = client.orders[idx]
                        HistoryItem(
                            stampShort(stamp), "Замовлення #${o.num} · ${o.title}",
                            trailing = { StatusBadge(o.status) },
                        )
                    }
                }
            }
        }
        // покупки з чеків магазину — прив'язка за телефоном (ТЗ 30.11)
        val purchases = ReceiptState.receiptsOfPhone(client.phone)
        SectionHead("Покупки (${purchases.size})")
        if (purchases.isEmpty()) {
            Note("покупок поки немає — зʼявляться після продажів з цим номером")
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                purchases.forEachIndexed { i, r ->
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
                    if (i < purchases.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
            Note("тап по чеку — деталі: ціни, гарантії до дати, продавці, оплата")
        }
    }
}

// ---------- ГАРАНТІЯ (перевірка) ----------

@Composable
fun WarrantyCheckScreen(nav: NavState) {
    DsScreen(
        title = "Перевірка гарантії",
        onBack = { nav.back() },
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Створити гарантійний ремонт", icon = Icons.Rounded.Build, onClick = { nav.go(Screen.NEW_TICKET) })
                Note("створить звичайний талон з посиланням на гарантію")
            }
        },
    ) {
        SearchBar("", { }, "3567891023456")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("чек #1024 · 15.05.2026", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted, modifier = Modifier.weight(1f))
                Badge("Гарантія діє", C.greenBg, C.green)
            }
            Text("iPhone 13 Pro", fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = C.onBg, modifier = Modifier.padding(top = 8.dp))
            Text("Олена Ковальчук · +380 67 555 12 30", fontFamily = nunitoFamily(), fontSize = 13.sp, color = C.bodyTx, modifier = Modifier.padding(top = 3.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("ТЕРМІН", "12 міс", "до 15.05.2027", modifier = Modifier.weight(1f))
            Tile("ЗАЛИШИЛОСЬ", "181 день", "", modifier = Modifier.weight(1f))
        }
        SectionHead("Останні перевірки")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            HistoryItem("15.11", "iPhone 12 · Олена К.", trailing = { Badge("діє", C.greenBg, C.green) })
            HistoryItem("14.11", "JBL Flip 6 · Дмитро С.", trailing = { Badge("прострочений", C.redBg, C.red) })
        }
    }
}

// ---------- ГАРАНТІЙНІ (список) ----------

@Composable
fun WarrantyListScreen(nav: NavState) {
    DsScreen(title = "Гарантійні", onBack = { nav.back() }) {
        SearchBar("", { }, "Пошук: серійник · телефон · №")
        InfoRow {
            Icon(Icons.Rounded.Build, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text("41 гарантійний талон · створюються з чека автоматично", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            Demo.warranties.forEachIndexed { i, w ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(w.date, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.width(70.dp))
                    Column(Modifier.weight(1f)) {
                        Text(w.device, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                        val snLine = buildString {
                            if (w.sn.isNotEmpty()) append(w.sn)
                            if (w.until.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append(w.until)
                                if (w.left.isNotEmpty()) append(" · ${w.left}")
                            }
                        }
                        if (snLine.isNotEmpty()) Text(snLine, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                    Badge(if (w.active) "діє" else "прострочений", if (w.active) C.greenBg else C.redBg, if (w.active) C.green else C.red)
                }
                if (i < Demo.warranties.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        Note("терміни: 3 / 6 / 12 / 24 міс · гарантійний ремонт = звичайний талон з посиланням")
    }
}

// ---------- ЗАКУПКИ ----------

@Composable
fun PurchasesScreen(nav: NavState) {
    DsScreen(
        title = "Закупки",
        onBack = { nav.back() },
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Нова закупка", icon = Icons.Rounded.Add, onClick = { nav.go(Screen.NEW_PURCHASE) })
                Note("постачальник, кількість, ціна закупки — залишок оновиться")
            }
        },
    ) {
        InfoRow {
            Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text("5 позицій нижче порога", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            Demo.purchases.forEachIndexed { i, (name, info, badge) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(C.rowIcoBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = C.accIco, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(info, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                    }
                    val (bg, tx) = when (i) {
                        0 -> C.amberBg to C.amber
                        1 -> C.blueBg to C.blueTx
                        2 -> C.redBg to C.red
                        else -> C.neuBg to C.neuTx
                    }
                    Badge(badge, bg, tx)
                }
                if (i < Demo.purchases.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(C.amberBg)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text("Скло iPhone 13: 8 шт/міс — беріть 10", fontFamily = monoFamily(), fontWeight = FontWeight.Medium, fontSize = 13.sp, color = C.amber)
        }
        Note("підказки від статистики продажів за останні місяці")
    }
}

// ---------- НОВА ЗАКУПКА ----------

@Composable
fun NewPurchaseScreen(nav: NavState) {
    var supplier by remember { mutableIntStateOf(2) }
    DsScreen(
        title = "Нова закупка",
        onBack = { nav.back() },
        bottomBar = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Додати закупку", icon = Icons.Rounded.Check, onClick = { nav.back() })
                Note("залишок оновиться автоматично · закупка піде у витрати")
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FormField("НАЗВА", "Зарядка 20W iPhone")
            Column {
                Text("ПОСТАЧАЛЬНИК", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Chip("AFM", supplier == 0) { supplier = 0 }
                    Chip("GSM Forsage", supplier == 1) { supplier = 1 }
                    Chip("AKS", selected = supplier == 2) { supplier = 2 }
                    Chip("Інше", supplier == 3) { supplier = 3 }
                }
            }
            Column {
                Text("КІЛЬКІСТЬ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(C.cardHigh)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StepQty(5)
                }
            }
            FormField("ЦІНА ЗА ОДИНИЦЮ", "180 ₴")
            FormField("КОМЕНТАР (НЕ ОБОВ'ЯЗКОВО)", "", "напр. для закладу запчастин")
        }
        TotalCard("Разом", null, "900 ₴")
    }
}

// ---------- КОМАНДА (колекція team) ----------

/** Діалог нового акаунта команди: імʼя і телефон (роль правиться тільки в базі MongoDB). */
@Composable
private fun TeamMemberDialog(onDismiss: () -> Unit, onAdd: (name: String, role: String, phone: String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text("Новий акаунт", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                InputField("Імʼя", name, { name = it }, "Імʼя Прізвище")
                InputField("Телефон", phone, { phone = it }, "+380…")
            }
        },
        confirmButton = {
            DialogTextBtn("Додати", accent = true, enabled = name.isNotBlank()) {
                if (name.isNotBlank()) onAdd(name, "", phone)
            }
        },
        dismissButton = { DialogTextBtn("Скасувати") { onDismiss() } },
    )
}

@Composable
fun TeamScreen(nav: NavState) {
    var showAdd by remember { mutableStateOf(false) }
    var memberToDelete by remember { mutableStateOf<TeamMember?>(null) }
    DsScreen(
        title = "Команда",
        onBack = { nav.back() },
        bottomBar = {
            PillButton("Додати акаунта", icon = Icons.Rounded.Add, onClick = { showAdd = true })
        },
    ) {
        val active = ServerState.team.count { it.active }
        InfoRow {
            Icon(Icons.Rounded.Settings, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text("${ServerState.team.size} акаунтів · ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
            Text("$active активних", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright)
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            ServerState.team.forEachIndexed { i, m ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { memberToDelete = m },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Avatar(initialsOf(m.name))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                        Text(
                            m.phone.ifBlank { "телефон не вказано" },
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    IconGhostBtn(
                        if (m.active) Icons.Rounded.Check else Icons.Rounded.Close,
                        if (m.active) "Вимкнути акаунта" else "Увімкнути акаунта",
                    ) { ServerState.toggleTeamActive(m) }
                    Badge(if (m.active) "активний" else "вимкнений", if (m.active) C.greenBg else C.neuBg, if (m.active) C.green else C.neuTx)
                }
                if (i < ServerState.team.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        if (ServerState.team.isEmpty()) Note("Команда порожня — додайте перший акаунт")
        Note("тап по рядку — видалити · іконка — увімкнути/вимкнути · зміни одразу в базі")
    }
    if (showAdd) {
        TeamMemberDialog(
            onDismiss = { showAdd = false },
        ) { n, r, p ->
            ServerState.addTeamMember(n, r, p)
            showAdd = false
        }
    }
    memberToDelete?.let { m ->
        AlertDialogConfirm(
            title = "Видалити акаунта ${m.name}?",
            text = "Акаунт зникне з колекції team у базі. Дію не можна відмінити.",
            confirmLabel = "Видалити",
            onCancel = { memberToDelete = null },
        ) {
            ServerState.removeTeamMember(m)
            memberToDelete = null
        }
    }
}
