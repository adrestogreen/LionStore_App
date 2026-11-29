package lionstore.app.project

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.unit.dp
import lionstore.app.project.afm.AfmState
import lionstore.app.project.ui.C
import lionstore.app.project.ui.LionStoreTheme
import lionstore.app.project.ui.Screen
import lionstore.app.project.ui.ServerState
import lionstore.app.project.ui.screens.AfmCartScreen
import lionstore.app.project.ui.screens.AfmHomeScreen
import lionstore.app.project.ui.screens.AfmOrderDetailsScreen
import lionstore.app.project.ui.screens.AfmOrdersScreen
import lionstore.app.project.ui.screens.AfmSearchScreen
import lionstore.app.project.ui.screens.CatalogFiltersScreen
import lionstore.app.project.ui.screens.CatalogItemScreen
import lionstore.app.project.ui.screens.CatalogSectionScreen
import lionstore.app.project.ui.screens.ClientsScreen
import lionstore.app.project.ui.screens.ClientDetailsScreen
import lionstore.app.project.ui.screens.DefectsScreen
import lionstore.app.project.ui.screens.EarningsListScreen
import lionstore.app.project.ui.screens.HangsScreen
import lionstore.app.project.ui.screens.InvCategoryScreen
import lionstore.app.project.ui.screens.InventoryScreen
import lionstore.app.project.ui.screens.InvItemScreen
import lionstore.app.project.ui.screens.InvSectionScreen
import lionstore.app.project.ui.screens.LoginScreen
import lionstore.app.project.ui.screens.MonthFormScreen
import lionstore.app.project.ui.screens.BoxLedgerScreen
import lionstore.app.project.ui.screens.NewOrderScreen
import lionstore.app.project.ui.screens.NewPurchaseScreen
import lionstore.app.project.ui.screens.NewTicketScreen
import lionstore.app.project.ui.screens.NotebookScreen
import lionstore.app.project.ui.screens.OrderDetailsScreen
import lionstore.app.project.ui.screens.OrdersListScreen
import lionstore.app.project.ui.screens.PartsScreen
import lionstore.app.project.ui.screens.PartDetailsScreen
import lionstore.app.project.ui.screens.PurchasesScreen
import lionstore.app.project.ui.screens.RepairListScreen
import lionstore.app.project.ui.screens.ReceiveScreen
import lionstore.app.project.ui.screens.ReceiptDetailsScreen
import lionstore.app.project.ui.screens.ReturnActScreen
import lionstore.app.project.ui.screens.CartScreen
import lionstore.app.project.ui.screens.SalesHistoryScreen
import lionstore.app.project.ui.screens.ServicesScreen
import lionstore.app.project.ui.screens.SettingsScreen
import lionstore.app.project.ui.screens.ShopListScreen
import lionstore.app.project.ui.screens.StatsScreen
import lionstore.app.project.ui.screens.TeamScreen
import lionstore.app.project.ui.screens.TicketDetailsScreen
import lionstore.app.project.ui.screens.WarrantyCheckScreen
import lionstore.app.project.ui.screens.WarrantyListScreen

class NavState {
    val stack = mutableStateListOf(Screen.LOGIN)
    val current: Screen get() = stack.last()
    val loggedIn: Boolean get() = stack.first() != Screen.LOGIN

    fun go(s: Screen) {
        if (stack.last() != s) stack.add(s)
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.size - 1)
    }

    fun reset(s: Screen) {
        stack.clear()
        stack.add(s)
    }
}

/** Системний «Назад» (жест з краю екрана / кнопка): у стосі — навігація назад, у корені — згортання. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun BackNavHandler(nav: NavState) {
    BackHandler {
        if (nav.stack.size > 1) nav.back() else minimizeApp()
    }
}

@Composable
fun App() {
    LionStoreTheme {
        val nav = remember { NavState() }
        BackNavHandler(nav)
        // ініціалізація AFM/ящика запчастин і серверного клієнта (ідемпотентна; на Android ще й з MainActivity)
        remember { AfmState.init(); ServerState.init() }
        // сесію анульовано (акаунт вимкнено/видалено в базі) — повертаємо на екран входу
        if (!ServerState.loggedIn && nav.stack.first() != Screen.LOGIN) nav.reset(Screen.LOGIN)
        Surface(modifier = Modifier.fillMaxSize(), color = C.bg) {
            Box(
                Modifier.fillMaxSize().background(C.bg),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    Modifier
                        .widthIn(max = 430.dp)
                        .fillMaxSize()
                ) {
                    when (nav.current) {
                        Screen.LOGIN -> LoginScreen(nav)
                        Screen.REPAIR -> RepairListScreen(nav)
                        Screen.TICKET_DETAILS -> TicketDetailsScreen(nav)
                        Screen.NEW_TICKET -> NewTicketScreen(nav)
                        Screen.HANGS -> HangsScreen(nav)
                        Screen.PARTS -> PartsScreen(nav)
                        Screen.AFM -> AfmHomeScreen(nav)
                        Screen.AFM_SEARCH -> AfmSearchScreen(nav)
                        Screen.RECEIVE -> ReceiveScreen(nav)
                        Screen.AFM_CART -> AfmCartScreen(nav)
                        Screen.AFM_ORDERS -> AfmOrdersScreen(nav)
                        Screen.AFM_ORDER_DETAILS -> AfmOrderDetailsScreen(nav)
                        Screen.PART_DETAILS -> PartDetailsScreen(nav)
                        Screen.DEFECTS -> DefectsScreen(nav)
                        Screen.RETURN_ACT -> ReturnActScreen(nav)
                        Screen.MONTH_FORM -> MonthFormScreen(nav)
                        Screen.BOX_LEDGER -> BoxLedgerScreen(nav)
                        Screen.ORDERS -> OrdersListScreen(nav)
                        Screen.ORDER_DETAILS -> OrderDetailsScreen(nav)
                        Screen.NEW_ORDER -> NewOrderScreen(nav)
                        Screen.SHOP -> ShopListScreen(nav)
                        Screen.SHOP_SECTION -> CatalogSectionScreen(nav)
                        Screen.SHOP_ITEM -> CatalogItemScreen(nav)
                        Screen.SHOP_FILTERS -> CatalogFiltersScreen(nav)
                        Screen.SERVICES -> ServicesScreen(nav)
                        Screen.SALE -> CartScreen(nav)
                        Screen.SALES -> SalesHistoryScreen(nav)
                        Screen.RECEIPT -> ReceiptDetailsScreen(nav)
                        Screen.CLIENTS -> ClientsScreen(nav)
                        Screen.CLIENT_DETAILS -> ClientDetailsScreen(nav)
                        Screen.WARRANTY_CHECK -> WarrantyCheckScreen(nav)
                        Screen.WARRANTY_LIST -> WarrantyListScreen(nav)
                        Screen.INVENTORY -> InventoryScreen(nav)
                        Screen.INV_SECTION -> InvSectionScreen(nav)
                        Screen.INV_CATEGORY -> InvCategoryScreen(nav)
                        Screen.INV_ITEM -> InvItemScreen(nav)
                        Screen.PURCHASES -> PurchasesScreen(nav)
                        Screen.NEW_PURCHASE -> NewPurchaseScreen(nav)
                        Screen.TEAM -> TeamScreen(nav)
                        Screen.STATS -> StatsScreen(nav)
                        Screen.NOTEBOOK -> NotebookScreen(nav)
                        Screen.EARNINGS -> EarningsListScreen(nav)
                        Screen.SETTINGS -> SettingsScreen(nav)
                    }
                }
            }
        }
    }
}
