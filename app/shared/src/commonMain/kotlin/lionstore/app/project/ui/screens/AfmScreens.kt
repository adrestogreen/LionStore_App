package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lionstore.app.project.NavState
import lionstore.app.project.afm.AfmProduct
import lionstore.app.project.afm.AfmState
import lionstore.app.project.afm.AFM_FREE_DELIVERY_USD
import lionstore.app.project.afm.fmtUah
import lionstore.app.project.afm.fmtUsd
import lionstore.app.project.afm.usdFromUah
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Chip
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.IconGhostBtn
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.Pill2Button
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SearchBar
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.StepQty
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.TotalCard
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nunitoFamily

// ---------- спільні елементи AFM-оболонки ----------

/**
 * Скільки карток результатів малюємо за раз: прайс AFM — десятки тисяч позицій,
 * і неконтрольована колонка карток вешала застосунок (ANR).
 * Далі — уточнити запит або обрати розділ.
 */
const val SEARCH_RENDER_LIMIT = 120

/** Одноразові повідомлення AFM: toast (зелений) і помилка (червона). */
@Composable
fun AfmFeedback() {
    val toast = AfmState.toast
    if (toast != null) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(C.greenBg)
                .clickable { AfmState.clearToast() }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = C.green, modifier = Modifier.size(17.dp))
            Text(toast, fontFamily = monoFamily(), fontSize = 12.5.sp, color = C.green)
        }
    }
    val err = AfmState.error
    if (err != null) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(C.redBg)
                .clickable { AfmState.clearError() }
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = C.red, modifier = Modifier.size(17.dp))
            Text(err, fontFamily = monoFamily(), fontSize = 12.5.sp, color = C.red, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun AfmMenuRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(C.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(C.rowIcoBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = C.accIco, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg)
            Text(sub, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(18.dp))
    }
}

// ---------- AFM · ОБОЛОНКА КЕРУВАННЯ ----------

@Composable
fun AfmHomeScreen(nav: NavState) {
    DsScreen(
        title = "AFM · керування",
        onBack = { nav.back() },
    ) {
        AfmFeedback()

        if (!AfmState.networkAvailable) {
            Note("AFM-оболонка недоступна у веб-версії (CORS). Використовуйте застосунок Android або Desktop.")
            return@DsScreen
        }

        if (AfmState.demo) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.amberBg).padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("ДЕМО: усі дії локальні — акаунт AFM не чіпається", fontFamily = monoFamily(), fontSize = 12.sp, color = C.amber)
            }
        }

        if (!AfmState.loggedIn) {
            Note("AFM не підключено — логін і пароль вводяться один раз\nу Налаштуваннях → «Дані AFM», далі вхід автоматичний")
            Pill2Button("Демо-режим (безпечний тест)", Icons.Rounded.Sync, ghost = true, modifier = Modifier.fillMaxWidth()) {
                AfmState.enterDemo()
            }
        } else {
            // ---------- баланс (курс і кошик прибрали — зайва інформація) ----------
            Tile(
                "БАЛАНС AFM",
                AfmState.balanceUsd?.let { fmtUsd(it) } ?: "—",
                sub = if (AfmState.rateUsd > 0) "курс ${AfmState.rateUsd} ₴/$" else null,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // ---------- меню ----------
        AfmMenuRow(Icons.Rounded.Search, "Пошук деталей", "пошук по сайту AFM · ціни $/₴") { nav.go(Screen.AFM_SEARCH) }
        AfmMenuRow(Icons.Rounded.ShoppingCart, "Кошик", "дзеркало спільного кошика · оформлення") { nav.go(Screen.AFM_CART) }
        AfmMenuRow(Icons.Rounded.Receipt, "Замовлення", "сформовані замовлення з акаунта") { nav.go(Screen.AFM_ORDERS) }
        AfmMenuRow(Icons.Rounded.Inventory2, "Прийом поставки", "посилка прийшла → запчастини в ящик") { nav.go(Screen.RECEIVE) }
        AfmMenuRow(Icons.Rounded.Undo, "Брак і повернення", "список браку · місячний акт повернення") { nav.go(Screen.DEFECTS) }

        // ---------- синхронізація ----------
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
            Text("СИНХРОНІЗАЦІЯ", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
            SyncRow("прайс", AfmState.lastPriceSync)
            SyncRow("кошик", AfmState.lastCartSync)
            SyncRow("замовлення", AfmState.lastOrdersSync)
            Pill2Button(
                if (AfmState.busy != null) "синхронізую…" else "Синхронізувати зараз",
                Icons.Rounded.Refresh,
                ghost = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { AfmState.syncAll() }
        }
        Note("прайс оновлюється не частіше ніж раз на годину")
    }
}

@Composable
private fun SyncRow(label: String, stamp: String?, extra: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$label · ", fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
        Text(stamp ?: "ще не синхронізовано", fontFamily = monoFamily(), fontWeight = FontWeight.Medium, fontSize = 11.5.sp, color = if (stamp != null) C.accBright else C.amber)
        if (extra != null) {
            Text("  ($extra)", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted)
        }
    }
}

// ---------- AFM · ПОШУК (живий сайт AFM + кеш прайса як фолбек) ----------

/** Рядок цін картки: «$62.40 │ 2 611 ₴ │ 89813993» — вертикальні риски між блоками. */
private fun searchPriceLine(uah: Double, rate: Double, code: String): String {
    val usd = usdFromUah(uah, rate)
    return buildList {
        if (usd != null && uah > 0) add(fmtUsd(usd))
        if (uah > 0) add(fmtUah(uah))
        add(code)
    }.joinToString(" │ ")
}

@Composable
fun AfmSearchScreen(nav: NavState) {
    var query by remember { mutableStateOf("") }
    var rootIdx by remember { mutableIntStateOf(0) }   // 0 — усі кореневі
    var subIdx by remember { mutableIntStateOf(-1) }   // -1 — без розділу
    var qtyFor by remember { mutableStateOf<AfmProduct?>(null) }
    var qty by remember { mutableIntStateOf(1) }

    val roots = remember(AfmState.catalog) { AfmState.rootCategories() }
    val subs = remember(AfmState.catalog, rootIdx) {
        if (rootIdx == 0) emptyList() else AfmState.subCategories(roots.getOrNull(rootIdx - 1)?.id)
    }
    // локальні результати: фолбек офлайн/демо + перегляд категорій без запиту.
    // фільтрування великого прайса робимо у фоновому потоці — у головному фризило/вбивало застосунок
    var localResults by remember { mutableStateOf<List<AfmProduct>>(emptyList()) }
    var localTotal by remember { mutableIntStateOf(0) }
    LaunchedEffect(query, rootIdx, subIdx, AfmState.catalog) {
        val q = query
        val catId = if (subIdx >= 0) subs.getOrNull(subIdx)?.id else roots.getOrNull(rootIdx - 1)?.id
        kotlinx.coroutines.delay(220) // пауза після зупинки друку
        if (q != query) return@LaunchedEffect
        val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            AfmState.searchCatalog(q, catId)
        }
        localTotal = r.size
        localResults = r.take(SEARCH_RENDER_LIMIT)
    }

    // живий пошук сайту AFM — через 400 мс після того, як зупинився друк
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            AfmState.clearLiveSearch()
        } else {
            kotlinx.coroutines.delay(400)
            if (q == query.trim()) AfmState.searchLive(q)
        }
    }
    val liveActive = AfmState.liveSearchQuery == query.trim() && query.trim().isNotEmpty()
    val liveShown = liveActive && (AfmState.liveSearchBusy || AfmState.liveResults.isNotEmpty() || AfmState.liveSearchFailed)
    val results: List<AfmProduct> =
        if (liveShown && !AfmState.liveSearchFailed) AfmState.liveResults.take(SEARCH_RENDER_LIMIT) else localResults

    DsScreen(
        title = "Пошук AFM",
        onBack = { nav.back() },
        trailing = {
            IconGhostBtn(Icons.Rounded.Refresh, "Оновити прайс") { AfmState.loadPrice(force = true) }
        },
        bottomBar = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Pill2Button("Кошик (${AfmState.cart.size})", Icons.Rounded.ShoppingCart, modifier = Modifier.weight(1f)) {
                    nav.go(Screen.AFM_CART)
                }
            }
        },
    ) {
        AfmFeedback()
        val cat = AfmState.catalog

        SearchBar(query, { query = it }, "напр. iphone 12 дисплей · захисне скло note 12")

        // кореневі категорії (перегляд кешу прайса — для офлайн/демо)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Chip("Все", selected = rootIdx == 0) { rootIdx = 0; subIdx = -1 }
            roots.forEachIndexed { i, r ->
                Chip(r.name, selected = rootIdx == i + 1) { rootIdx = i + 1; subIdx = -1 }
            }
        }
        // розділи другого рівня
        if (subs.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Chip("усі розділи", selected = subIdx == -1) { subIdx = -1 }
                subs.forEachIndexed { i, s ->
                    Chip(s.name, selected = subIdx == i) { subIdx = i }
                }
            }
        }

        if (cat == null) {
            if (AfmState.priceLoading) {
                Note("завантаження прайса AFM (~3 МБ)…")
            } else {
                Note("прайс недоступний — натисніть ⟳ щоб завантажити ще раз")
            }
        } else {
            InfoRow {
                Text(
                    when {
                        AfmState.liveSearchBusy -> "шукаю на сайті AFM…"
                        liveShown && AfmState.liveSearchFailed -> "сайт AFM недоступний — пошук по кешу прайса"
                        liveShown -> "знайдено ${results.size}"
                        localTotal > SEARCH_RENDER_LIMIT -> "знайдено $localTotal (в кеші прайса) · показано перші $SEARCH_RENDER_LIMIT"
                        else -> "знайдено ${results.size} (в кеші прайса)"
                    },
                    fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp,
                    color = if (AfmState.liveSearchBusy) C.muted else C.accBright,
                )
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                results.forEachIndexed { i, p ->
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
                            // назва — повністю, переносимо на скільки треба рядків
                            Text(p.name.trim(), fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                            Text(
                                searchPriceLine(p.priceUah, AfmState.rateUsd, p.code),
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Box(
                            Modifier.size(32.dp).clip(CircleShape).background(C.cardHigh).clickable {
                                qty = 1; qtyFor = p
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Додати в кошик", tint = C.onBg, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (i < results.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
                if (results.isEmpty() && !AfmState.liveSearchBusy) {
                    Text(
                        "нічого не знайдено — спробуйте інше слово",
                        fontFamily = monoFamily(), fontSize = 12.sp, color = C.muted,
                        modifier = Modifier.padding(vertical = 16.dp).fillMaxWidth(),
                    )
                }
            }
        }
    }

    // діалот вибору кількості
    qtyFor?.let { product ->
        AlertDialog(
            onDismissRequest = { qtyFor = null },
            containerColor = C.card,
            titleContentColor = C.onBg,
            textContentColor = C.bodyTx,
            title = {
                Text(product.name.trim(), fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            },
            text = {
                Column {
                    Text(
                        searchPriceLine(product.priceUah, AfmState.rateUsd, product.code),
                        fontFamily = monoFamily(), fontSize = 12.5.sp, color = C.accBright,
                    )
                    Row(
                        Modifier.padding(top = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text("Кількість:", fontFamily = monoFamily(), fontSize = 13.sp, color = C.bodyTx)
                        StepQty(qty, onMinus = { if (qty > 1) qty-- }, onPlus = { if (qty < 99) qty++ })
                    }
                }
            },
            confirmButton = {
                DialogTextBtn("В кошик", accent = true) {
                    AfmState.addToCart(product, qty)
                    qtyFor = null
                }
            },
            dismissButton = { DialogTextBtn("Скасувати") { qtyFor = null } },
        )
    }
}

@Composable
internal fun DialogTextBtn(text: String, accent: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        color = when {
            !enabled -> C.muted.copy(alpha = 0.5f)
            accent -> C.accBright
            else -> C.muted
        },
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

// ---------- AFM · КОШИК ----------

@Composable
fun AfmCartScreen(nav: NavState) {
    var comment by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }

    DsScreen(
        title = "Кошик AFM",
        onBack = { nav.back() },
        trailing = { IconGhostBtn(Icons.Rounded.Refresh, "Оновити кошик") { AfmState.refreshCart() } },
    ) {
        AfmFeedback()
        InfoRow {
            Icon(Icons.Rounded.ShoppingCart, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(
                "${AfmState.cart.size} позицій · " + (AfmState.cartSumUsd?.let { "${fmtUsd(it)} · " } ?: "") + "${fmtUah(AfmState.cartSumUah)}",
                fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright,
            )
        }

        val left = AfmState.freeDeliveryLeftUsd
        if (AfmState.cart.isNotEmpty() && AfmState.cartSumUsd != null) {
            InfoRow {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = if (left == null) C.green else C.amber, modifier = Modifier.size(14.dp))
                Text(
                    if (left == null) "безкоштовна доставка — кошик > ${fmtUsd(AFM_FREE_DELIVERY_USD)}"
                    else "до безкоштовної доставки лишилось ${fmtUsd(left)}",
                    fontFamily = monoFamily(), fontSize = 11.5.sp,
                    color = if (left == null) C.green else C.amber,
                )
            }
        }

        if (AfmState.cart.isEmpty()) {
            Note("кошик порожній — додайте деталі з пошуку\n(або кошик оформлено — синхронізуйтеся)")
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                AfmState.cart.forEachIndexed { i, item ->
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
                            Text(item.name.trim(), fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                            Text(
                                cartItemPriceLine(item, AfmState.rateUsd),
                                fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        StepQty(
                            item.quantity,
                            onMinus = { AfmState.setCartQty(item.code, item.quantity - 1) },
                            onPlus = { AfmState.setCartQty(item.code, item.quantity + 1) },
                        )
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).clickable { AfmState.removeFromCart(item.code) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Прибрати з кошика", tint = C.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                    if (i < AfmState.cart.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(12.dp)) {
            InputField("Коментар до замовлення (не обовʼязково)", comment, { comment = it }, placeholder = "напр. «Нова Пошта, склад №3»", singleLine = false)
        }
        TotalCard(
            "Разом",
            AfmState.cartServerSumUsd?.let { fmtUsd(it) } ?: AfmState.cartSumUsd?.let { fmtUsd(it) },
            AfmState.cartServerSumUah?.let { fmtUah(it) } ?: fmtUah(AfmState.cartSumUah),
        )
        // кнопка в потоці скролу — нічого не перекриває коментар і підсумок
        PillButton(
            "Підтвердити і відправити",
            icon = Icons.Rounded.Check,
            enabled = AfmState.cart.isNotEmpty() && AfmState.busy == null,
            onClick = { confirm = true },
            modifier = Modifier.fillMaxWidth(),
        )
        if (AfmState.busy != null) Note("робота з AFM…")
    }

    if (confirm) {
        val usd = AfmState.cartSumUsd
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = C.card,
            titleContentColor = C.onBg,
            textContentColor = C.bodyTx,
            title = { Text("Сформувати замовлення?", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
            text = {
                Text(
                    (if (AfmState.demo)
                        "ДЕМО: замовлення залишиться локальним, акаунт AFM не чіпається.\n"
                    else
                        "Замовлення буде відправлене на afm.com.ua з вашого акаунта — це РЕАЛЬНЕ замовлення.\n") +
                        "${AfmState.cart.size} позицій · " + (usd?.let { "${fmtUsd(it)} · " } ?: "") + fmtUah(AfmState.cartSumUah),
                    fontFamily = nunitoFamily(), fontSize = 13.5.sp,
                )
            },
            confirmButton = {
                DialogTextBtn("Підтвердити", accent = true) {
                    confirm = false
                    AfmState.placeOrder(comment.trim())
                }
            },
            dismissButton = { DialogTextBtn("Скасувати") { confirm = false } },
        )
    }
}

/** «$0.52 │ 24 ₴ │ разом 48 ₴» — ціна за штуку і сума по кількості, риски між блоками. */
private fun cartItemPriceLine(item: lionstore.app.project.afm.AfmCartItem, rate: Double): String {
    val usd = item.priceUsd ?: usdFromUah(item.priceUah, rate)
    return buildList {
        if (usd != null && item.priceUah > 0) add(fmtUsd(usd))
        if (item.priceUah > 0) add(fmtUah(item.priceUah))
        add("разом ${fmtUah(item.priceUah * item.quantity)}")
    }.joinToString(" │ ")
}

// ---------- AFM · ЗАМОВЛЕННЯ ----------

@Composable
fun AfmOrdersScreen(nav: NavState) {
    DsScreen(
        title = "Замовлення AFM",
        onBack = { nav.back() },
        trailing = { IconGhostBtn(Icons.Rounded.Refresh, "Оновити") { AfmState.refreshOrders() } },
    ) {
        AfmFeedback()
        InfoRow {
            Icon(Icons.Rounded.Receipt, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Text(
                "${AfmState.orderSummaries.size} замовлень" + (AfmState.lastOrdersSync?.let { " · синк $it" } ?: ""),
                fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
            )
        }
        if (AfmState.orderSummaries.isEmpty()) {
            Note("замовлень немає\n(синхронізуйтеся або оформіть кошик)")
        } else {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
                AfmState.orderSummaries.forEachIndexed { i, o ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { nav.goOrder(o.hash) }
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(C.rowIcoBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Receipt, contentDescription = null, tint = C.accIco, modifier = Modifier.size(17.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(o.num.ifEmpty { "№${o.hash.takeLast(6)}" }, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = C.onBg)
                            Text(o.date, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            o.sumUah?.let { Text(fmtUah(it), fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = C.accBright) }
                            AfmState.ordersCache[o.hash]?.let { Text("${it.items.size} поз.", fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted) }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(18.dp))
                    }
                    if (i < AfmState.orderSummaries.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
                }
            }
        }
        Note("замовлення, зроблені через сайт AFM, з'являться тут після синку")
    }
}

private fun NavState.goOrder(hash: String) {
    lionstore.app.project.ui.Selected.afmOrderHash = hash
    go(Screen.AFM_ORDER_DETAILS)
}

@Composable
fun AfmOrderDetailsScreen(nav: NavState) {
    val hash = lionstore.app.project.ui.Selected.afmOrderHash
    var order by remember(hash) { mutableStateOf(AfmState.ordersCache[hash]) }
    LaunchedEffect(hash) {
        if (order == null && hash != null) AfmState.loadOrder(hash) { order = it }
    }

    DsScreen(
        title = "Замовлення",
        onBack = { nav.back() },
        bottomBar = {
            PillButton(
                "Прийом деталей з цього замовлення",
                icon = Icons.Rounded.Inventory2,
                enabled = order != null,
                onClick = {
                    lionstore.app.project.ui.Selected.receiveOrderHash = hash ?: ""
                    nav.go(Screen.RECEIVE)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        AfmFeedback()
        if (order == null) {
            Note("завантаження замовлення…")
            return@DsScreen
        }
        val o = order!!
        InfoRow {
            Icon(Icons.Rounded.Receipt, contentDescription = null, tint = C.muted, modifier = Modifier.size(14.dp))
            Column {
                Text(
                    (o.num.ifEmpty { "№${o.hash.takeLast(6)}" }) + " · ${o.date}",
                    fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = C.accBright,
                )
                if (o.comment.isNotBlank()) {
                    Text(o.comment, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 14.dp)) {
            o.items.forEachIndexed { i, item ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    Box(
                        Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(C.rowIcoBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = C.accIco, modifier = Modifier.size(17.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(item.name.trim(), fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.onBg)
                        Text(
                            orderItemPriceLine(item, AfmState.rateUsd),
                            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Badge(if (item.isAccessory()) "аксесуар" else "запчастина", C.neuBg, C.neuTx)
                }
                if (i < o.items.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        o.sumUah?.let { TotalCard("Разом", o.sumUsd?.let { fmtUsd(it) }, fmtUah(it)) }
        Note("прийом: галочкою обираємо все, що йде в ящик — включно з аксесуарами")
    }
}

internal fun lionstore.app.project.afm.AfmOrderItem.isAccessory(): Boolean =
    lionstore.app.project.afm.isAccessoryLike(name, AfmState.rootNameOf(code))

/** «$2.88 │ 134 ₴ │ 2 шт · разом 268 ₴» — як у користувача: ціна × кількість. */
private fun orderItemPriceLine(item: lionstore.app.project.afm.AfmOrderItem, rate: Double): String {
    val usd = item.priceUsd ?: usdFromUah(item.priceUah, rate)
    return buildList {
        if (usd != null && item.priceUah > 0) add(fmtUsd(usd))
        if (item.priceUah > 0) add(fmtUah(item.priceUah))
        add("${item.quantity} шт · разом ${fmtUah(item.priceUah * item.quantity)}")
    }.joinToString(" │ ")
}
