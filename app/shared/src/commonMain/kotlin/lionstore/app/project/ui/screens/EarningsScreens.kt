package lionstore.app.project.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lionstore.app.project.NavState
import lionstore.app.project.ui.AppState
import lionstore.app.project.ui.Badge
import lionstore.app.project.ui.C
import lionstore.app.project.ui.Demo
import lionstore.app.project.ui.DropdownField
import lionstore.app.project.ui.DsScreen
import lionstore.app.project.ui.EarnEntry
import lionstore.app.project.ui.FloatingNavBar
import lionstore.app.project.ui.HistoryItem
import lionstore.app.project.ui.InputField
import lionstore.app.project.ui.Note
import lionstore.app.project.ui.RoundIconBtn
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.SectionHead
import lionstore.app.project.ui.TotalCard
import lionstore.app.project.ui.monoFamily
import lionstore.app.project.ui.nowStamp
import lionstore.app.project.ui.plural
import lionstore.app.project.ui.stampShort
import lionstore.app.project.ui.uah

// ---------- ЗАРОБІТОК (журнал записів користувачів) ----------

@Composable
fun EarningsListScreen(nav: NavState) {
    var showAdd by remember { mutableStateOf(false) }
    val total = ServerState.earnings.sumOf { it.amount }
    DsScreen(
        title = "Заробіток",
        navBar = { FloatingNavBar(Screen.EARNINGS) { nav.reset(it) } },
        fab = {
            RoundIconBtn(
                Icons.Rounded.Add, "Додати запис у журнал",
                bg = C.accBright, tint = C.onAccBright, size = 56.dp,
                onClick = { showAdd = true },
            )
        },
        scrollable = false,
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "total") {
                TotalCard(
                    "Разом у журналі",
                    "${ServerState.earnings.size} ${plural(ServerState.earnings.size, "запис", "записи", "записів")}",
                    uah(total),
                )
            }
            item(key = "head") { SectionHead("Записи") }
            itemsIndexed(ServerState.earnings, key = { i, _ -> "e$i" }) { _, e ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(C.card)
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                ) {
                    HistoryItem(
                        stampShort(e.time),
                        e.user + (e.ticketNum?.let { " · #$it" } ?: ""),
                        trailing = { Badge(uah(e.amount), C.greenBg, C.green) },
                    )
                }
            }
            if (ServerState.earnings.isEmpty()) {
                item(key = "empty") {
                    Text("Журнал порожній", fontFamily = monoFamily(), fontSize = 11.sp, color = C.muted)
                }
            }
            item(key = "note") {
                Note(
                    "виконавець сам фіксує свій чистий заробіток з талона · " +
                        "на один талон може бути кілька записів — по одному на кожного виконавця",
                )
            }
        }
    }
    if (showAdd) {
        EarningsEntryDialog(ticketNum = null, initialUser = null, onDone = { showAdd = false })
    }
}

/** Діалог запису в журнал: виконавець + талон + сума. «Додати» лишає діалог відкритим для наступного запису. */
@Composable
fun EarningsEntryDialog(ticketNum: String?, initialUser: String?, onDone: () -> Unit) {
    // демо — команда з Demo.team (повні імена); сервер — живий список майстрів з бази
    val users = if (ServerState.demoMode) Demo.team.filter { it.active }.map { it.name } else ServerState.workers
    var userIdx by remember { mutableStateOf(users.indexOf(initialUser ?: AppState.currentUser).coerceAtLeast(0)) }
    var ticket by remember { mutableStateOf(ticketNum ?: "") }
    var amount by remember { mutableStateOf("") }
    val amountVal = amount.toIntOrNull() ?: 0
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = C.card,
        titleContentColor = C.onBg,
        textContentColor = C.bodyTx,
        title = {
            Text("Запис у журнал заробітку", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DropdownField("ВИКОНАВЕЦЬ", users, userIdx) { userIdx = it }
                InputField("ТАЛОН (№)", ticket, { ticket = it }, placeholder = "номер талона — можна порожньо")
                InputField("СУМА (₴)", amount, { amount = it }, placeholder = "0", numeric = true)
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    onClick = {
                        ServerState.addEarnings(
                            EarnEntry(
                                users.getOrNull(userIdx) ?: AppState.currentUser,
                                ticket.trim().takeIf { it.isNotEmpty() },
                                amountVal,
                                nowStamp(),
                            ),
                        )
                        amount = ""
                    },
                    enabled = amountVal > 0,
                ) {
                    Text("Додати", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.accBright)
                }
                TextButton(onClick = onDone) {
                    Text("Готово", fontFamily = monoFamily(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.muted)
                }
            }
        },
    )
}
