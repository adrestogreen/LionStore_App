package lionstore.app.project.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.time.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

// ---------- навігація ----------

enum class Screen {
    LOGIN,
    REPAIR, TICKET_DETAILS, NEW_TICKET, HANGS,
    PARTS, AFM, AFM_SEARCH, RECEIVE, AFM_CART, DEFECTS, PART_DETAILS, RETURN_ACT, AFM_ORDERS, AFM_ORDER_DETAILS, MONTH_FORM, BOX_LEDGER,
    ORDERS, ORDER_DETAILS, NEW_ORDER,
    SHOP, SALE, CLIENTS, CLIENT_DETAILS, WARRANTY_CHECK, WARRANTY_LIST, SHOP_SECTION, SHOP_ITEM, SHOP_FILTERS, SERVICES, SALES, RECEIPT,
    INVENTORY, INV_SECTION, INV_CATEGORY, INV_ITEM,
    PURCHASES, NEW_PURCHASE,
    TEAM, STATS, NOTEBOOK, EARNINGS,
    SETTINGS,
}

// ---------- демо-дані ----------

@kotlinx.serialization.Serializable
data class Comment(val text: String, val author: String, val time: String)

/** Запис історії змін талона/замовлення: час «12.11.26 10:24» + текст дії. */
@kotlinx.serialization.Serializable
data class HistoryEntry(val time: String, val text: String)

fun initialsOf(name: String): String =
    name.split(" ").take(2).map { it.firstOrNull()?.uppercase() ?: "" }.joinToString("")

/** «2418» → 25 → «2 500 ₴» */
fun uah(n: Int): String {
    val digits = n.toString().trimStart('-').reversed().chunked(3).joinToString(" ").reversed()
    return (if (n < 0) "-" else "") + digits + " ₴"
}

/** 1 → «талон», 2 → «талони», 5 → «талонів» */
fun plural(n: Int, one: String, few: String, many: String): String = when {
    n % 10 == 1 && n % 100 != 11 -> one
    n % 10 in 2..4 && (n % 100 < 12 || n % 100 > 14) -> few
    else -> many
}

/** «18.11.26 14:32» → «18.11 · 14:32» */
fun stampShort(stamp: String): String {
    val d = stamp.substringBefore(" ").split(".")
    val t = stamp.substringAfter(" ", "")
    return if (t.isEmpty() || d.size < 2) stamp else "${d[0]}.${d[1]} · $t"
}

/** Текст талона для копіювання в буфер (надіслати в месенджер): дата, назва, клієнт, номер, опис. */
fun ticketShareText(t: Ticket): String {
    val d = parseStampDate(t.dateTime)
    fun p2(n: Int) = n.toString().padStart(2, '0')
    return buildString {
        append("Талон #${t.num} · ${p2(d.dayOfMonth)}.${p2(d.monthNumber)}.${d.year}")
        append("\nМодель: ${t.model.ifBlank { "—" }}")
        append("\nКлієнт: ${t.client.ifBlank { "—" }}")
        if (t.phone.isNotBlank()) append("\nТелефон: ${t.phone}")
        if (t.problem.isNotBlank()) append("\n\nОпис:\n${t.problem}")
    }
}

// ---------- клієнти (база формується сама з талонів і замовлень) ----------

/** Телефон → ключ обʼєднання клієнтів: лише цифри; без телефону — фолбек на імʼя. */
fun phoneKey(phone: String, name: String): String =
    phone.filter { it.isDigit() }.ifBlank { "ім:${name.trim().lowercase()}" }

/** Останні 9 цифр номера — щоб «0671234567» і «+380 67 123 45 67» збіглися як один номер. */
fun phoneLast9(phone: String): String = phone.filter { it.isDigit() }.takeLast(9)

private fun stampEpochDay(stamp: String): Long =
    runCatching { parseStampDate(stamp).toEpochDays() }.getOrDefault(0L)

/** Клієнт бази: усі талони й замовлення одного телефону. */
data class ClientRecord(
    val name: String,
    val phone: String,
    val tickets: List<Ticket>,
    val orders: List<ShopOrder>,
) {
    /** День останнього звернення (для сортування; 0 — немає розпізнаних дат). */
    val lastEpochDay: Long = maxOf(
        tickets.maxOfOrNull { stampEpochDay(it.dateTime) } ?: 0L,
        orders.maxOfOrNull { stampEpochDay(it.dateTime) } ?: 0L,
    )
}

/** База клієнтів: талони + замовлення, обʼєднані за телефоном (або імʼям, якщо телефону немає). */
fun buildClients(tickets: List<Ticket>, orders: List<ShopOrder>): List<ClientRecord> {
    val ticketKeys = tickets.groupBy { phoneKey(it.phone, it.client) }
    val orderKeys = orders.groupBy { phoneKey(it.phone, it.client) }
    return (ticketKeys.keys + orderKeys.keys).map { key ->
        val ts = ticketKeys[key].orEmpty()
        val os = orderKeys[key].orEmpty()
        val newestTicket = ts.maxByOrNull { stampEpochDay(it.dateTime) }
        val newestOrder = os.maxByOrNull { stampEpochDay(it.dateTime) }
        val ticketNewer = newestTicket != null &&
            (newestOrder == null || stampEpochDay(newestTicket.dateTime) >= stampEpochDay(newestOrder.dateTime))
        // дані з найсвіжішого запису мають пріоритет
        val name = when {
            ticketNewer -> newestTicket!!.client
            newestOrder != null -> newestOrder.client
            else -> ""
        }.takeIf { it.isNotBlank() }
            ?: ts.lastOrNull { it.client.isNotBlank() }?.client
            ?: os.lastOrNull { it.client.isNotBlank() }?.client
            ?: "—"
        val phone = when {
            ticketNewer -> newestTicket!!.phone
            newestOrder != null -> newestOrder.phone
            else -> ""
        }.takeIf { it.isNotBlank() }
            ?: ts.lastOrNull { it.phone.isNotBlank() }?.phone.orEmpty()
        ClientRecord(name, phone, ts, os)
    }.sortedByDescending { it.lastEpochDay }
}

/** Поточний акаунт — встановлюється входом за телефоном (ServerState.loginWithPhone). */
object AppState {
    var currentUser by mutableStateOf("Юрій Коломієць")
    var currentPhone by mutableStateOf("")
    val userFirstName: String get() = currentUser.substringBefore(" ")
    val userInitials: String get() = initialsOf(currentUser)
}

// ---------- дати ----------

/** «12.11.26 10:24» або бот-формат «22.11.2026 16.43.56» → LocalDate — тільки дата, роздільники будь-які. */
fun parseStampDate(stamp: String): LocalDate {
    val p = stamp.substringBefore(" ").split(".")
    val y = p[2]
    val year = if (y.length >= 4) y.toInt() else 2000 + y.toInt()
    return LocalDate(year, p[1].toInt(), p[0].toInt())
}

fun fmtDate(d: LocalDate): String {
    fun p2(n: Int) = n.toString().padStart(2, '0')
    return "${p2(d.dayOfMonth)}.${p2(d.monthNumber)}.${p2(d.year % 100)}"
}

@OptIn(kotlin.time.ExperimentalTime::class)
fun today(): LocalDate =
    Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

const val REPAIR_TERM_DAYS = 90 // термін ремонту по закону

data class Ticket(
    val num: String,
    val dateTime: String,
    val model: String,
    val client: String,
    val phone: String,
    val master: String,
    val status: Status,
    val orderRef: String? = null,
    val orientCost: String = "", // орієнтовна вартість — довільний текст, озвучений клієнту
    val finalPrice: Int = 0,     // фінальна ціна — задає користувач при редагуванні
    val problem: String = "",
    val comments: List<Comment> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
) {
    /** Термін ремонту: дата прийому + 90 днів (по закону). */
    val dueDate: String
        get() = fmtDate(parseStampDate(dateTime).plus(DatePeriod(days = REPAIR_TERM_DAYS)))

    /** Авто-«Прострочено»: строк минув, а талон ще не завершений. */
    val isOverdueNow: Boolean
        get() = status != Status.DONE && status != Status.OVERDUE &&
            today().toEpochDays() > parseStampDate(dateTime).plus(DatePeriod(days = REPAIR_TERM_DAYS)).toEpochDays()

    val effectiveStatus: Status get() = if (isOverdueNow) Status.OVERDUE else status

    /** Днів до кінця строку (відʼємне — прострочено). */
    val daysToDue: Long
        get() = parseStampDate(dateTime).plus(DatePeriod(days = REPAIR_TERM_DAYS)).toEpochDays() - today().toEpochDays()

    val isMine: Boolean get() = master == AppState.userFirstName
}

data class ShopOrder(
    val num: String,
    val dateTime: String,
    val title: String,
    val client: String,
    val phone: String,
    val orient: Int = 0,
    val status: Status,
    val desc: String = "",
    val finalPrice: Int = 0,
    val comments: List<Comment> = emptyList(),
)

/** Запис у журналі заробітку: виконавець сам фіксує свій чистий заробіток з талона. */
@kotlinx.serialization.Serializable
data class EarnEntry(
    val user: String,
    val ticketNum: String? = null,
    val amount: Int = 0,
    val time: String,
)

data class ProductRow(
    val code: String, val category: String, val name: String,
    val desc: String, val price: String, val badge: String,
    val badgeBg: androidx.compose.ui.graphics.Color, val badgeTx: androidx.compose.ui.graphics.Color,
)

data class MemberRow(
    val name: String, val initials: String, val role: String,
    val phone: String, val active: Boolean,
)

data class WarrantyRow(
    val date: String, val device: String, val owner: String,
    val sn: String, val until: String, val left: String, val active: Boolean,
)

data class NotebookRow(val date: String, val title: String, val amount: String)

object Demo {
    val tickets = mutableStateListOf(
        Ticket(
            "2418", "12.11.26 10:24", "iPhone 12 Pro", "Олена Ковальчук", "+380 67 555 12 30", "Юрій",
            Status.IN_PROGRESS, "#O1042",
            "орієнтовно 2 500 ₴: дисплей 1 500 + робота 1 000",
            problem = "Після падіння: скло тріснуло, зображення є, корпус без пошкоджень. Згода на ремонт від 15.11.",
            comments = listOf(
                Comment("Просила подзвонити перед видачею.", "Оля Мороз", "12.11.26 13:05"),
                Comment("Взяв дисплей з коробки, 1 шт.", "Максим Ткачук", "13.11.26 09:41"),
            ),
            history = listOf(
                HistoryEntry("12.11.26 10:24", "Створено Юрієм"),
                HistoryEntry("13.11.26 14:02", "Статус: На узгодженні → В процесі"),
            ),
        ),
        Ticket(
            "2417", "11.11.26 15:47", "Samsung Galaxy A54", "Іван Мельник", "+380 50 222 71 08", "Максим",
            Status.WAIT_PARTS, null,
            "≈ 1 950 ₴ (АКБ та розʼєм живлення)",
            problem = "Не тримається заряд; заміна АКБ та розʼєму живлення.",
            history = listOf(HistoryEntry("11.11.26 15:47", "Створено Максимом")),
        ),
        Ticket(
            "2416", "10.11.26 12:02", "Redmi Note 13", "Тетяна Шевченко", "+380 93 222 11 09", "Оля",
            Status.READY, null,
            "≈ 1 300 ₴ (модуль камери)",
            finalPrice = 1300,
            problem = "Розбите скло камери; заміна модуля камери.",
            history = listOf(
                HistoryEntry("10.11.26 12:02", "Створено Олею"),
                HistoryEntry("12.11.26 09:30", "Статус: В процесі → Готовий до видачі"),
            ),
        ),
        Ticket(
            "2414", "08.11.26 17:21", "Honor 90", "Марія Ткаченко", "+380 93 444 55 66", "Юрій",
            Status.OVERDUE, null,
            "уточнюється після діагностики",
            problem = "Не вмикається після оновлення; потрібна перепрошивка, клієнт чекає на дзвінок.",
            history = listOf(
                HistoryEntry("08.11.26 17:21", "Створено Юрієм"),
                HistoryEntry("09.11.26 11:15", "Статус: На узгодженні → В процесі"),
            ),
        ),
        Ticket(
            "2413", "05.11.26 09:57", "MacBook Pro 14\"", "Сергій Гнатюк", "+380 63 900 21 34", "Максим",
            Status.DONE, null,
            "≈ 4 700 ₴ (чистка + клавіатура)",
            finalPrice = 4700,
            problem = "Залитий кавою; чистка та заміна клавіатури.",
            history = listOf(
                HistoryEntry("05.11.26 09:57", "Створено Максимом"),
                HistoryEntry("07.11.26 16:44", "Статус: Готовий до видачі → Завершений"),
            ),
        ),
        Ticket(
            "2412", "15.11.26 11:10", "iPad Air 4", "Оксана Поліщук", "+380 95 222 33 44", "Юрій",
            Status.AGREED, null,
            "≈ 600 ₴ діагностика + ремонт динаміка",
            problem = "Треск динаміка; діагностика за погодженням.",
            history = listOf(HistoryEntry("15.11.26 11:10", "Створено Юрієм")),
        ),
    )

    val orders = mutableStateListOf(
        ShopOrder("1042", "13.11.26 14:05", "Дисплей для iPhone 12", "Петро Бондаренко", "+380 50 111 22 33",
            2800, Status.ORDERED, "Клієнт чекає дисплей; техніку принесе після отримання деталі. Передоплата не бралася."),
        ShopOrder("1041", "12.11.26 11:32", "Чохол MagSafe Samsung S24", "Петро Бондаренко", "+380 50 111 22 33",
            450, Status.ORDER_NEW, "Деталь замовлена через AFM.",
            0, listOf(Comment("Очікуємо 16.11.", "Максим Ткачук", "12.11.26 11:40"))),
        ShopOrder("1040", "10.11.26 09:18", "Захисне скло iPhone 13", "Андрій Кравець", "+380 99 111 22 33",
            150, Status.ORDER_READY, "Треба узгодити ціну з клієнтом.", 150),
        ShopOrder("1039", "08.11.26 16:44", "АКБ iPhone 12", "Оксана Поліщук", "+380 95 222 33 44",
            620, Status.ORDER_DONE, "Заміна акумулятора, оригінал.", 620),
    )

    val earnings = mutableStateListOf(
        EarnEntry("Юрій Коломієць", "2418", 700, "17.11.26 18:12"),
        EarnEntry("Максим Ткачук", "2413", 850, "16.11.26 19:40"),
        EarnEntry("Оля Мороз", "2416", 200, "15.11.26 12:03"),
        EarnEntry("Андрій Кравець", "2414", 300, "14.11.26 17:20"),
    )

    val hangTickets = listOf(
        Triple("2414", "Honor 90", "Марія Ткаченко · без руху 10 днів"),
        Triple("2402", "Samsung TV UE43", "Дмитро Савенко · без руху 8 днів"),
    )
    val hangOrders = listOf(Triple("O1038", "Дисплей Galaxy S21", "Петро Бондаренко · без руху 15 днів"))

    val products = listOf(
        ProductRow("1042", "кабелі", "USB-C кабель Baseus 1м", "Швидка зарядка 100W", "120 ₴", "24 шт", C.blueBg, C.blueTx),
        ProductRow("3105", "зарядні станції", "Зарядна станція PowerOak 60Ah", "600W · 60 000 mAh", "3 450 ₴", "3 шт", C.amberBg, C.amber),
        ProductRow("4210", "захисні скла", "Скло для iPhone 15 Pro", "Full cover 9H, з рамкою", "90 ₴", "41 шт", C.neuBg, C.neuTx),
    )

    val warranties = listOf(
        WarrantyRow("15.05", "iPhone 13 Pro · Олена К.", "SN 3567…3456", "", "до 15.05.2027", "181 день", true),
        WarrantyRow("02.09", "JBL Flip 6 · Дмитро С.", "SN 8841…2210", "", "до 02.09.2026", "", false),
        WarrantyRow("10.01", "Samsung A54 · Іван М.", "SN 5512…8834", "", "до 10.01.2027", "56 днів", true),
    )

    val purchases = listOf(
        Triple("Дисплей Samsung A54", "залишок 1 · поріг 2 · норма 5", "докупити 4"),
        Triple("Скло iPhone 15 Pro", "залишок 9 · норма 15", "докупити 6"),
        Triple("Дисплей iPhone 12 Pro", "залишок 0 · норма 2", "докупити 2"),
        Triple("Чохол MagSafe Samsung S24", "залишок 6 · норма 8", "докупити 2"),
        Triple("Зарядка 20W iPhone", "залишок 4 · норма 10", "докупити 6"),
        Triple("Плівка iPhone 13 Pro", "залишок 12 · норма 15", "докупити 3"),
    )

    val team = listOf(
        MemberRow("Юрій Коломієць", "ЮК", "адмін", "+380 67 123 45 67", true),
        MemberRow("Андрій Кравець", "АК", "майстер", "+380 99 111 22 33", true),
        MemberRow("Максим Ткачук", "МТ", "майстер", "+380 95 222 33 44", true),
        MemberRow("Оля Мороз", "ОМ", "майстер", "+380 96 333 44 55", true),
        MemberRow("Ігор Савчук", "ІС", "майстер", "+380 73 444 55 66", true),
        MemberRow("Богдан Лисенко", "БЛ", "майстер", "+380 68 555 66 77", false),
    )

    val notebook = listOf(
        NotebookRow("15.11", "Заміна дисплея iPhone 12", "800 ₴"),
        NotebookRow("14.11", "Прошивка Samsung A54", "400 ₴"),
        NotebookRow("13.11", "Перенос даних", "200 ₴"),
        NotebookRow("10.11", "Чистка після залиття", "500 ₴"),
    )

    val notebookStats = Triple("ЗАРОБІТОК (ЛИСТОПАД)", "4 200 ₴", "5 записів")
    val salesTurnover = Triple("ОБОРОТ ПРОДАЖІВ", "45 200 ₴", "авто з ваших чеків")

    fun nextTicketNum(): Int = (tickets.maxOfOrNull { it.num.toIntOrNull() ?: 0 } ?: 2400) + 1
    fun nextOrderNum(): Int = (orders.maxOfOrNull { it.num.toIntOrNull() ?: 0 } ?: 1000) + 1

    fun addTicketComment(idx: Int, text: String) {
        val t = tickets[idx]
        tickets[idx] = t.copy(comments = t.comments + Comment(text, AppState.currentUser, nowStamp()))
    }

    fun addOrderComment(idx: Int, text: String) {
        val o = orders[idx]
        orders[idx] = o.copy(comments = o.comments + Comment(text, AppState.currentUser, nowStamp()))
    }

    /** Новий запис заробітку — додається зверху журналу. */
    fun addEarnings(entry: EarnEntry) {
        earnings.add(0, entry)
    }
}

/** «18.11.26 14:32» — зараз, локальний час (день.місяць.рік). */
@OptIn(kotlin.time.ExperimentalTime::class)
fun nowStamp(): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    fun p2(n: Int) = n.toString().padStart(2, '0')
    return "${p2(now.dayOfMonth)}.${p2(now.monthNumber)}.${p2(now.year % 100)} ${p2(now.hour)}:${p2(now.minute)}"
}

// вибрані елементи для екранів деталей
object Selected {
    var ticket: Int = 0
    var order: Int = 0
    var client: Int = 0
    var editTicket: Boolean = false
    var editOrder: Boolean = false
    var partCode: String = ""          // код позиції ящика запчастин
    var afmOrderHash: String = ""      // замовлення AFM для перегляду
    var receiveOrderHash: String = ""  // замовлення AFM для прийому поставки
    var invSection: Int = 0            // індекс розділу інвентаризації
    var invCategory: Int = 0           // індекс категорії інвентаризації
    var invItem: Int = 0               // індекс запису інвентаризації
    var catSection: Int = 0            // id розділу каталогу товарів
    var catItem: Int = 0               // id товару каталогу
    // фільтри — у Selected, бо живуть між екранами «Розділ» ↔ «Фільтри»; зміни
    // бамплять catFiltersVersion (Selected — не compose-стан, без цього чіпи не підсвічуються)
    var catFilters: Map<String, Set<String>> = emptyMap()
        set(value) { field = value; catFiltersVersion++ }
    var catPriceMin: Int? = null
        set(value) { field = value; catFiltersVersion++ }
    var catPriceMax: Int? = null
        set(value) { field = value; catFiltersVersion++ }
    var catFiltersVersion by mutableIntStateOf(0)  // реактивний лічильник змін фільтрів
    var receiptId: Int = 0             // id чека продажу
}
