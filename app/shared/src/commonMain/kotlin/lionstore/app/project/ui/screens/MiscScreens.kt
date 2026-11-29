package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lionstore.app.project.NavState
import lionstore.app.project.afm.AfmState
import lionstore.app.project.ui.AppState
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Chip
import lionstore.app.project.ui.Demo
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.FloatingNavBar
import lionstore.app.project.ui.HistoryItem
import lionstore.app.project.ui.IconGhostBtn
import lionstore.app.project.ui.InfoRow
import lionstore.app.project.ui.initialsOf
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.Pill2Button
import lionstore.app.project.ui.PillButton
import lionstore.app.project.ui.Selected
import lionstore.app.project.ui.RoundIconBtn
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.FormField
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SearchBar
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.Segmented
import lionstore.app.project.ui.Status
import lionstore.app.project.ui.StatusBadge
import lionstore.app.project.ui.Palette
import lionstore.app.project.ui.ThemeMode
import lionstore.app.project.ui.ThemeState
import lionstore.app.project.ui.Tile
import lionstore.app.project.ui.TotalCard
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nunitoFamily

// ---------- ВХІД ----------

@Composable
fun LoginScreen(nav: NavState) {
    var phone by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    // сесія пристрою: акаунт уже підтверджений раніше — входимо одразу, без підтвердження
    LaunchedEffect(ServerState.loggedIn) {
        if (ServerState.loggedIn) nav.reset(Screen.REPAIR)
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1.2f))
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(C.accDark),
            contentAlignment = Alignment.Center,
        ) {
            Text("LS", fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 22.sp, color = C.accBright)
        }
        Text(
            "LionStore",
            fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 22.sp,
            color = C.onBg, modifier = Modifier.padding(top = 18.dp),
        )
        Text(
            "Вхід за номером телефона акаунта.\nНомер звіряється з базою команди.",
            fontFamily = nunitoFamily(), fontSize = 14.sp, color = C.bodyTx,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        // номер: префікс «+38» показано одразу — користувач вводить з нуля (ТЗ 30.11)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 26.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(C.card)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("+38", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = C.onBg)
            Box(Modifier.weight(1f)) {
                if (phone.isEmpty()) {
                    Text("067 123 45 67", fontFamily = monoFamily(), fontSize = 14.sp, color = C.muted)
                }
                BasicTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() || c == ' ' || c == '-' } },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = monoFamily(), fontSize = 14.5.sp, color = C.onBg),
                    cursorBrush = SolidColor(C.accBright),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        error?.let {
            Text(
                it,
                fontFamily = monoFamily(), fontSize = 12.sp, color = C.red,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
        }
        PillButton(
            "Увійти",
            icon = Icons.Rounded.Send,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            onClick = {
                error = null
                ServerState.loginWithPhone(phone) { msg -> error = msg }
            },
        )
        Text(
            "акаунт створює адмін у «Команда» · вхід запам'ятовується\nна пристрої до виходу з акаунта або вимкнення доступу",
            fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
        )
        Spacer(Modifier.weight(1f))
        Text(
            "v0.17.0 · ФОП Степанюк К.С.",
            fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
            modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
            textAlign = TextAlign.Center,
        )
    }
}

// ---------- СТАТИСТИКА ----------

@Composable
fun StatsScreen(nav: NavState) {
    var period by remember { mutableIntStateOf(1) }
    val bars = listOf(0.56f, 0.70f, 0.49f, 0.78f, 0.64f, 0.86f, 0.73f)
    val days = listOf("пн", "вт", "ср", "чт", "пт", "сб", "нд")
    DsScreen(
        title = "Статистика · Магазин",
        onBack = { nav.back() },
    ) {
        Segmented(listOf("День", "Тиждень", "Місяць"), period) { period = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("ВИТОРГ (ТИЖДЕНЬ)", "78 340 ₴", "учора: 12 450 ₴", modifier = Modifier.weight(1f))
            Tile("СЕРЕДНІЙ ЧЕК", "690 ₴", "114 продажів", modifier = Modifier.weight(1f))
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
            Text("ВИТОРГ ПО ДНЯХ · ТИС. ₴", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = C.muted)
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp).height(92.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                bars.forEachIndexed { i, h ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .height((92 * h).dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(if (i >= 5) C.accBright else C.accDark)
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                days.forEach {
                    Text(
                        it, fontFamily = monoFamily(), fontSize = 10.sp, color = C.muted,
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            PayBar("Готівка", 0.42f, "32 760 ₴", C.accDark)
            PayBar("Карта", 0.58f, "45 580 ₴", C.accBright)
        }
        SectionHead("Хто продавав")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            HistoryItem("", "Оля", trailing = { Badge("45 200 ₴", C.blueBg, C.blueTx) })
            HistoryItem("", "Максим", trailing = { Badge("33 140 ₴", C.blueBg, C.blueTx) })
        }
    }
}

@Composable
fun PayBar(label: String, frac: Float, value: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = C.bodyTx, modifier = Modifier.width(74.dp))
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(100)).background(C.cardHigh)) {
            Box(Modifier.fillMaxWidth(frac).height(8.dp).clip(RoundedCornerShape(100)).background(color))
        }
        Text(value, fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted)
    }
}

// ---------- ЗАПИСНИК ----------

@Composable
fun NotebookScreen(nav: NavState) {
    var period by remember { mutableIntStateOf(1) }
    DsScreen(
        title = "Записник",
        onBack = { nav.back() },
        trailing = { IconGhostBtn(Icons.Rounded.Schedule, "Записник приватний") },
        bottomBar = {
            PillButton("Додати запис", icon = Icons.Rounded.Add, onClick = {})
        },
    ) {
        Segmented(listOf("Тиждень", "Місяць", "Рік"), period) { period = it }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val (gl, gv, gs) = Demo.notebookStats
            Tile(gl, gv, gs, modifier = Modifier.weight(1f))
            val (gl2, gv2, gs2) = Demo.salesTurnover
            Tile(gl2, gv2, gs2, modifier = Modifier.weight(1f))
        }
        SectionHead("Записи · листопад")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(8.dp)) {
            Demo.notebook.forEachIndexed { i, n ->
                HistoryItem(n.date, n.title, trailing = { Badge(n.amount, C.blueBg, C.blueTx) })
                if (i < Demo.notebook.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(C.outlineVar))
            }
        }
        Note("видно тільки вам · адмін — лише в режимі «повний функціонал» · зарплата не рахується")
    }
}

// ---------- НАЛАШТУВАННЯ ----------

private fun ThemeMode.icon(): ImageVector = when (this) {
    ThemeMode.LIGHT -> Icons.Rounded.LightMode
    ThemeMode.DARK -> Icons.Rounded.DarkMode
    ThemeMode.AMOLED -> Icons.Rounded.Contrast
}


@Composable
fun SettingsScreen(nav: NavState) {
    var confirmLogout by remember { mutableStateOf(false) }
    // ---------- Дані AFM: логін/пароль зберігаються в памʼяті телефона ----------
    var afmLogin by remember { mutableStateOf(AfmState.loginName) }
    var afmPass by remember { mutableStateOf("") }
    DsScreen(
        title = "Налаштування",
        navBar = { FloatingNavBar(Screen.SETTINGS) { nav.reset(it) } },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(C.card)
                .clickable { confirmLogout = true }
                .padding(11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Avatar(AppState.userInitials, size = 44)
            Column(Modifier.weight(1f)) {
                Text(AppState.currentUser, fontFamily = nunitoFamily(), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = C.onBg)
                Text(
                    AppState.currentPhone.ifBlank { "акаунт · вхід за номером телефону" },
                    fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp),
                )
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(19.dp))
        }
        Note("тап по акаунту — вихід: наступний вхід за номером телефону")
        SectionHead("Вигляд")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(horizontal = 13.dp, vertical = 9.dp)) {
            Text("Тема", fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.onBg)
            Row(
                Modifier.fillMaxWidth().padding(top = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ThemeMode.entries.forEach { m ->
                    val active = ThemeState.mode == m
                    Column(
                        Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) C.accDark else Color.Transparent)
                            .clickable { ThemeState.setThemeMode(m) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(m.icon(), contentDescription = null, tint = if (active) C.accIco else C.muted, modifier = Modifier.size(18.dp))
                        Text(m.label, fontFamily = monoFamily(), fontSize = 11.sp, color = if (active) C.accIco else C.muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Text(
                "Палітра · ${ThemeState.palette.label}",
                fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.onBg, modifier = Modifier.padding(top = 10.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Palette.entries.forEach { p ->
                    Box(
                        Modifier
                            .size(27.dp)
                            .clip(CircleShape)
                            .background(p.swatch)
                            .clickable { ThemeState.setThemePalette(p) }
                            .semantics { },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (ThemeState.palette == p) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        SectionHead("Команда")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(2.dp)) {
            SettingsRow(Icons.Rounded.Settings, "Акаунти та майстри", "${ServerState.team.count { it.active }} активних акаунтів", true) { nav.go(Screen.TEAM) }
            SettingsRow(Icons.Rounded.Computer, "Друк-агент (ПК)", "чекі та гарантійні талони", true, value = "онлайн", valueColor = C.green)
        }
        SectionHead("Сервер LionStore · CRM")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = if (!ServerState.demoMode && ServerState.connectionOk != false) C.green else C.muted, modifier = Modifier.size(15.dp))
                Text(
                    when {
                        ServerState.demoMode -> "демо-дані · сервер не підключено"
                        ServerState.connectionOk == true -> "підключено · ${ServerState.baseUrl}"
                        ServerState.connectionOk == false -> "помилка підключення"
                        else -> "підключаємося…"
                    },
                    fontFamily = monoFamily(), fontSize = 11.5.sp,
                    color = if (!ServerState.demoMode && ServerState.connectionOk == true) C.green else C.muted,
                )
            }
            ServerState.error?.let {
                Text(it, fontFamily = monoFamily(), fontSize = 11.sp, color = C.red, modifier = Modifier.padding(top = 6.dp))
            }
            var serverUrl by remember { mutableStateOf(ServerState.baseUrl.ifEmpty { "http://92.5.161.19:8080" }) }
            var serverKey by remember { mutableStateOf("") }
            InputField("Адреса сервера", serverUrl, { serverUrl = it }, placeholder = "http://92.5.161.19:8080", modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            InputField(
                "API-ключ (опційно)", serverKey, { serverKey = it },
                placeholder = "вбудований у застосунок · поле можна лишити порожнім",
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
            PillButton(
                if (ServerState.syncing) "синхронізую…" else "Зберегти і підключитися",
                icon = Icons.Rounded.Cloud,
                enabled = serverUrl.isNotBlank() && !ServerState.syncing,
                onClick = { ServerState.connect(serverUrl, serverKey.ifBlank { ServerState.apiKey }) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Text(
                "ключ вбудований у застосунок · тимчасовий захід — далі власна система входу",
                fontFamily = monoFamily(), fontSize = 9.5.sp, color = C.muted,
                modifier = Modifier.padding(top = 8.dp),
            )
            Pill2Button("Скинути (вбудований сервер)", Icons.Rounded.Sync, ghost = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                ServerState.disconnect()
            }
        }
        SectionHead("Дані AFM · afm.com.ua")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = if (AfmState.loggedIn) C.green else C.muted, modifier = Modifier.size(15.dp))
                Text(
                    when {
                        AfmState.demo -> "демо-режим · акаунт не підключено"
                        AfmState.loggedIn -> "підключено · ${AfmState.loginName}"
                        else -> "не підключено"
                    },
                    fontFamily = monoFamily(), fontSize = 11.5.sp,
                    color = if (AfmState.loggedIn && !AfmState.demo) C.green else C.muted,
                )
            }
            InputField("Логін", afmLogin, { afmLogin = it }, placeholder = "логін afm.com.ua", modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            InputField("Пароль", afmPass, { afmPass = it }, placeholder = if (AfmState.loggedIn) "•••••••• (збережено)" else "••••••••", modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            PillButton(
                if (AfmState.busy == "login") "входимо…" else "Зберегти і увійти",
                icon = Icons.Rounded.Cloud,
                enabled = afmLogin.isNotBlank() && afmPass.isNotBlank() && AfmState.busy == null,
                onClick = { AfmState.login(afmLogin.trim(), afmPass) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
            Text(
                "логін і пароль зберігаються в памʼяті телефона — наступні входи автоматичні",
                fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (AfmState.loggedIn) {
                Pill2Button("Вийти з акаунта", Icons.Rounded.Close, ghost = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    AfmState.logout()
                    afmLogin = ""
                    afmPass = ""
                }
            } else {
                Pill2Button("Демо-режим (безпечний тест)", Icons.Rounded.Sync, ghost = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    AfmState.enterDemo()
                }
            }
        }
        SectionHead("Про додаток")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).padding(2.dp)) {
            SettingsRow(Icons.Rounded.Schedule, "Версія", "", false, value = "0.17.0")
        }
    }
    if (confirmLogout) {
        AlertDialogConfirm(
            title = "Вийти з акаунта ${AppState.currentUser}?",
            text = "Сесію на пристрої буде стерто. Наступний вхід — за номером телефону акаунта.",
            confirmLabel = "Вийти",
            onCancel = { confirmLogout = false },
        ) {
            confirmLogout = false
            ServerState.logout()
            nav.reset(Screen.LOGIN)
        }
    }
}

@Composable
fun SettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    name: String,
    sub: String,
    clickable: Boolean,
    value: String? = null,
    valueColor: Color = C.muted,
    onClick: () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp, horizontal = 11.dp)
            .then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(C.rowIcoBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = C.accIco, modifier = Modifier.size(17.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(name, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = C.onBg)
            if (sub.isNotEmpty()) Text(sub, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
        }
        if (value != null) Text(value, fontFamily = monoFamily(), fontSize = 12.5.sp, color = valueColor)
        if (clickable && value == null) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = C.muted, modifier = Modifier.size(18.dp))
    }
}
