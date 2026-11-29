package lionstore.app.project.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- бейджі статусів ----------

enum class Status(val label: String) {
    AGREED("На узгодженні"),
    IN_PROGRESS("В процесі"),
    WAIT_PARTS("Чекає запчастин"),
    READY("Готовий до видачі"),
    DONE("Завершений"),
    OVERDUE("Прострочено"),
    EXPECTED("Очікується"),
    // статуси замовлень: новий → замовлено → готове → завершене
    ORDER_NEW("Новий"),
    ORDERED("Замовлено"),
    ORDER_READY("Готове"),
    ORDER_DONE("Завершене"),
}

@Composable
fun StatusBadge(status: Status) {
    // кольори беремо на дзвінку — інакше після зміни теми бейджі лишалися у старій палітрі
    val (bg, tx) = when (status) {
        Status.AGREED, Status.DONE, Status.ORDER_DONE -> C.neuBg to C.neuTx
        Status.IN_PROGRESS, Status.ORDERED -> C.blueBg to C.blueTx
        Status.WAIT_PARTS, Status.EXPECTED, Status.ORDER_NEW -> C.amberBg to C.amber
        Status.READY, Status.ORDER_READY -> C.greenBg to C.green
        Status.OVERDUE -> C.redBg to C.red
    }
    Badge(status.label, bg, tx)
}

@Composable
fun Badge(text: String, bg: Color, tx: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text,
            fontFamily = monoFamily(), fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp, color = tx, maxLines = 1
        )
    }
}

// ---------- кнопки ----------

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    filled: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    val bg = if (filled) C.accBright else C.cardHigh
    val tx = if (filled) C.onAccBright else C.onBg
    Row(
        modifier
            .height(46.dp)
            .clip(RoundedCornerShape(100))
            .background(if (enabled) bg else bg.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        icon?.let {
            Icon(it, contentDescription = null, tint = if (enabled) tx else tx.copy(alpha = 0.5f), modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(text, fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = if (enabled) tx else tx.copy(alpha = 0.5f))
    }
}

@Composable
fun Pill2Button(
    text: String,
    icon: ImageVector,
    ghost: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Row(
        modifier
            .height(44.dp)
            .clip(RoundedCornerShape(100))
            .background(if (ghost) C.cardHigh else C.accDark)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (ghost) C.onBg else C.accIco, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = if (ghost) C.onBg else C.accIco)
    }
}

@Composable
fun RoundIconBtn(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    bg: Color = C.accDark,
    tint: Color = C.accIco,
    size: Dp = 46.dp,
    onClick: () -> Unit = {},
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size / 2 - 3.dp))
    }
}

@Composable
fun IconGhostBtn(icon: ImageVector, label: String, dot: Boolean = false, onClick: () -> Unit = {}) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = C.muted, modifier = Modifier.size(21.dp))
        if (dot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 9.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(C.amber)
            )
        }
    }
}

// ---------- верхня панель / каркас ----------

@Composable
fun DsTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (onBack != null) {
            IconGhostBtn(Icons.Rounded.ChevronRight, "Назад", onClick = onBack)
        }
        Text(
            title,
            fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold,
            fontSize = 16.5.sp, color = C.onBg, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke(this)
        if (trailing == null && onBack != null) Spacer(Modifier.width(40.dp))
    }
}

@Composable
fun DsScreen(
    title: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    navBar: (@Composable () -> Unit)? = null,
    fab: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    /**
     * false — контент керує скролом сам (LazyColumn для довгих списків: тисячі
     * карток не компонуються одразу, а тільки видимі — без цього перехід на
     * розділ з 2000+ записів повільний). Скрол/Padding тоді робить екран.
     */
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (title != null) DsTopBar(title, onBack, trailing)
            if (scrollable) {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(
                            bottom = when {
                                navBar != null && bottomBar != null -> 176.dp
                                navBar != null -> 92.dp
                                bottomBar != null -> 108.dp
                                else -> 16.dp
                            }
                        ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content,
                )
            } else {
                Column(Modifier.weight(1f)) { content() }
            }
        }
        fab?.let {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    // навбар плаває над системною панеллю — FAB теж має піднятися на інсет,
                    // інакше панель частково закриває кнопку
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = if (navBar != null) 92.dp else 30.dp)
            ) { it() }
        }
        bottomBar?.let {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(C.bg)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .padding(bottom = if (navBar != null) 88.dp else 0.dp)
            ) { it() }
        }
        navBar?.let {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).navigationBarsPadding()) { it() }
        }
    }
}

// ---------- плаваюча навігація (5 розділів) ----------

fun navLabel(s: Screen): String = when (s) {
    Screen.REPAIR -> "Ремонт"
    Screen.PARTS -> "Запчастини"
    Screen.ORDERS -> "Замовлення"
    Screen.SHOP -> "Магазин"
    Screen.EARNINGS -> "Заробіток"
    Screen.SETTINGS -> "Налаштування"
    else -> ""
}

@Composable
fun FloatingNavBar(current: Screen, modifier: Modifier = Modifier, onSelect: (Screen) -> Unit) {
    val items = listOf(
        Screen.REPAIR to Icons.Rounded.Build,
        Screen.PARTS to Icons.Rounded.Inventory2,
        Screen.ORDERS to Icons.Rounded.Receipt,
        Screen.SHOP to Icons.Rounded.ShoppingCart,
        Screen.EARNINGS to Icons.Rounded.Savings,
        Screen.SETTINGS to Icons.Rounded.Settings,
    )
    Row(
        modifier
            .clip(RoundedCornerShape(100))
            .background(C.card)
            .padding(horizontal = 6.dp)
            .height(54.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (screen, icon) ->
            val active = screen == current
            Box(
                Modifier
                    .size(width = 48.dp, height = 44.dp)
                    .clip(RoundedCornerShape(100))
                    .background(if (active) C.accDark else Color.Transparent)
                    .clickable { onSelect(screen) }
                    .semantics { contentDescription = navLabel(screen) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (active) C.accBright else C.muted, modifier = Modifier.size(21.dp))
            }
        }
    }
}

// ---------- дрібні компоненти ----------

@Composable
fun SearchBar(query: String, onQuery: (String) -> Unit, placeholder: String, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(100))
            .background(C.card)
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.Search, contentDescription = null,
            tint = C.muted, modifier = Modifier.padding(start = 16.dp).size(19.dp)
        )
        Spacer(Modifier.width(11.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, fontFamily = monoFamily(), fontSize = 13.sp, color = C.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(fontFamily = monoFamily(), fontSize = 13.5.sp, color = C.onBg),
                modifier = Modifier.fillMaxWidth(),
                cursorBrush = SolidColor(C.accBright),
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, chevron: Boolean = false, onClick: () -> Unit = {}) {
    Row(
        Modifier
            .clip(RoundedCornerShape(100))
            .background(if (selected) C.accDark else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp)
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, fontFamily = monoFamily(), fontWeight = FontWeight.Medium, fontSize = 12.5.sp, color = if (selected) C.accIco else C.onBg)
        if (chevron) Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = if (selected) C.accIco else C.onBg, modifier = Modifier.size(13.dp))
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(100))
            .background(C.accDark)
            .padding(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(100))
                    .background(if (i == selected) C.accBright else Color.Transparent)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontFamily = monoFamily(),
                    fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 12.5.sp,
                    color = if (i == selected) C.onAccBright else C.segTx,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun InfoRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(C.card)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun MetaText(text: String, color: Color = C.muted, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, fontFamily = monoFamily(), fontWeight = FontWeight.Medium, fontSize = 11.5.sp, color = color)
}

@Composable
fun Tile(
    label: String, value: String, sub: String? = null, subColor: Color = C.muted,
    modifier: Modifier = Modifier, maxLines: Int = 1, valueSize: TextUnit = 17.sp,
    onClick: (() -> Unit)? = null,
) {
    val base = modifier
        .clip(RoundedCornerShape(20.dp))
        .background(C.card)
    Column(
        (if (onClick != null) base.clickable(onClick = onClick) else base)
            .padding(horizontal = 13.dp, vertical = 11.dp)
    ) {
        Text(label, fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
        Text(
            value,
            fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = valueSize,
            color = C.onBg, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (sub != null) Text(sub, fontFamily = monoFamily(), fontSize = 10.5.sp, color = subColor, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
fun HistoryItem(date: String, title: String, sub: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(date, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.width(104.dp), maxLines = 1)
        Column(Modifier.weight(1f)) {
            Text(title, fontFamily = nunitoFamily(), fontSize = 13.sp, color = C.bodyTx)
            if (sub != null) Text(sub, fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted, modifier = Modifier.padding(top = 2.dp))
        }
        trailing?.invoke()
    }
}

@Composable
fun Note(text: String) {
    Text(
        text,
        fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun SectionHead(text: String) {
    Text(
        text.uppercase(),
        fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
        color = C.muted, modifier = Modifier.padding(start = 2.dp).fillMaxWidth(),
    )
}

@Composable
fun FormField(label: String, value: String, placeholder: String? = null, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .defaultMinSize(minHeight = 44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(C.cardHigh)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (value.isEmpty()) (placeholder ?: "") else value,
                fontFamily = if (value.isEmpty()) monoFamily() else nunitoFamily(),
                fontWeight = if (value.isEmpty()) FontWeight.Medium else FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (value.isEmpty()) C.muted else C.onBg,
                modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            trailing?.invoke(this)
        }
    }
}

@Composable
fun StepQty(qty: Int, qtyColor: Color = C.onBg, onMinus: () -> Unit = {}, onPlus: () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        SmallStepBtn(Icons.Rounded.Remove, "Менше", onMinus)
        Text("$qty", fontFamily = monoFamily(), fontWeight = FontWeight.Medium, fontSize = 12.sp, color = qtyColor)
        SmallStepBtn(Icons.Rounded.Add, "Більше", onPlus)
    }
}

@Composable
fun SmallStepBtn(icon: ImageVector, label: String, onClick: () -> Unit = {}) {
    Box(
        Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(C.cardHigh)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = C.onBg, modifier = Modifier.size(14.dp))
    }
}

@Composable
fun TotalCard(label: String, sub: String?, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(C.card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontFamily = nunitoFamily(), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = C.bodyTx)
        if (sub != null) {
            Text(
                sub, fontFamily = monoFamily(), fontSize = 11.5.sp, color = C.muted,
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(
            value,
            fontFamily = monoFamily(), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = C.onBg,
            modifier = Modifier.weight(1f), textAlign = TextAlign.End,
        )
    }
}

@Composable
fun DemoCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(C.card)
            .padding(12.dp)
            .then(Modifier),
        content = content,
    )
}

// ---------- поля вводу та випадаючі списки ----------

/** Справжнє поле вводу у стилі FormField; singleLine = false — багаторядкове з переносами. */
@Composable
fun InputField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    placeholder: String? = null,
    singleLine: Boolean = true,
    numeric: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(label, fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(C.cardHigh)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
        ) {
            Box(Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder != null) {
                    Text(
                        placeholder,
                        fontFamily = monoFamily(), fontWeight = FontWeight.Medium, fontSize = 14.sp, color = C.muted,
                        maxLines = if (singleLine) 1 else 3, overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValue,
                    singleLine = singleLine,
                    textStyle = TextStyle(fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = C.onBg),
                    keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Unspecified),
                    cursorBrush = SolidColor(C.accBright),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun dropdownItems(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onClose: () -> Unit,
): @Composable ColumnScope.() -> Unit = {
    options.forEachIndexed { i, opt ->
        DropdownMenuItem(
            text = {
                Text(
                    opt,
                    fontFamily = monoFamily(),
                    fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 13.sp,
                    color = if (i == selected) C.accBright else C.onBg,
                )
            },
            onClick = { onSelect(i); onClose() },
        )
    }
}

/** Чіп-фільтр із випадаючим меню («Статус: усі активні ▾»); порожній prefix — у чіпі лише значення («Юрій ▾»). */
@Composable
fun DropdownChip(prefix: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val sel = selected.coerceIn(0, options.lastIndex.coerceAtLeast(0))
    Box {
        Chip(if (prefix.isBlank()) options[sel] else "$prefix: ${options[sel]}", selected = true, chevron = true) { open = true }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = C.cardHigh,
            shape = RoundedCornerShape(14.dp),
            content = dropdownItems(options, sel, onSelect) { open = false },
        )
    }
}

/** Поле вибору у стилі FormField із випадаючим меню (виконавець у формі талона). */
@Composable
fun DropdownField(label: String, options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Text(label, fontFamily = monoFamily(), fontSize = 10.5.sp, color = C.muted)
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(C.cardHigh)
                    .clickable { open = true }
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    options[selected],
                    fontFamily = nunitoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = C.onBg,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = C.muted, modifier = Modifier.size(16.dp))
            }
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                containerColor = C.cardHigh,
                shape = RoundedCornerShape(14.dp),
                content = dropdownItems(options, selected, onSelect) { open = false },
            )
        }
    }
}

// ---------- коментарі ----------

@Composable
private fun DialogBtn(text: String, accent: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        color = if (accent) C.accBright else C.muted,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

/** Діалог нового коментаря: багаторядкове поле → підтвердження → onSend(текст). */
@Composable
fun CommentComposer(onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = { Text("Новий коментар", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
        text = {
            Column {
                Text("від ${AppState.currentUser}", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .heightIn(min = 110.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(C.cardHigh)
                        .padding(12.dp),
                ) {
                    if (text.isEmpty()) Text("Текст коментаря…", fontFamily = nunitoFamily(), fontSize = 14.sp, color = C.muted)
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = TextStyle(fontFamily = nunitoFamily(), fontSize = 14.sp, color = C.onBg),
                        cursorBrush = SolidColor(C.accBright),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { DialogBtn("Надіслати", accent = true, enabled = text.isNotBlank()) { confirm = true } },
        dismissButton = { DialogBtn("Скасувати") { onDismiss() } },
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = C.card,
            titleContentColor = C.onBg,
            textContentColor = C.bodyTx,
            title = { Text("Надіслати коментар?", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) },
            text = { Text(if (text.length > 140) text.take(140) + "…" else text, fontFamily = nunitoFamily(), fontSize = 13.5.sp) },
            confirmButton = { DialogBtn("Підтвердити", accent = true) { onSend(text.trim()); confirm = false } },
            dismissButton = { DialogBtn("Ні") { confirm = false } },
        )
    }
}

@Suppress("unused")
private val keepDs: Dp = 0.dp
