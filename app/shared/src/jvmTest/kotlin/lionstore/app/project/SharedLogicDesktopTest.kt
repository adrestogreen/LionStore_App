package lionstore.app.project

import lionstore.app.project.afm.InventoryState
import lionstore.app.project.ui.Status
import lionstore.app.project.ui.ShopOrder
import lionstore.app.project.ui.Ticket
import lionstore.app.project.ui.buildClients
import lionstore.app.project.ui.phoneKey
import lionstore.app.project.ui.ticketShareText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedLogicDesktopTest {

    @Test
    fun example() {
        assertEquals(3, 1 + 2)
    }

    @Test
    fun `текст для месенджера — дата повним роком, назва, клієнт, номер, опис`() {
        val t = Ticket(
            num = "2663", dateTime = "23.11.2026 00.26.35", model = "Mi Band 10",
            client = "Діма", phone = "+380671234567", master = "Юрій", status = Status.AGREED,
            problem = "Гарантія\nЗаміна дисплея",
        )
        assertEquals(
            "Талон #2663 · 23.11.2026\n" +
                "Модель: Mi Band 10\n" +
                "Клієнт: Діма\n" +
                "Телефон: +380671234567\n" +
                "\n" +
                "Опис:\nГарантія\nЗаміна дисплея",
            ticketShareText(t),
        )
    }

    @Test
    fun `текст для месенджера без телефону і опису — без порожніх блоків, 2-значний рік теж ок`() {
        val t = Ticket(
            num = "12", dateTime = "12.11.26 10:24", model = "iPhone 12",
            client = "Оля", phone = "", master = "Юрій", status = Status.AGREED,
        )
        val text = ticketShareText(t)
        assertEquals("Талон #12 · 12.11.2026\nМодель: iPhone 12\nКлієнт: Оля", text)
        assertFalse(text.contains("Телефон"))
        assertFalse(text.contains("Опис"))
    }

    // ---------- клієнти ----------

    @Test
    fun `телефон — ключ обєднання, форматування не важливе, без телефону — фолбек на імʼя`() {
        assertEquals(phoneKey("+380 67 555 12 30", "Оля"), phoneKey("380675551230", "Оля"))
        assertEquals("ім:оля", phoneKey("", " Оля "))
        assertEquals("380675551230", phoneKey("+380 67 555 12 30", ""))
    }

    private fun ticket(num: String, client: String, phone: String, when_: String) = Ticket(
        num = num, dateTime = when_, model = "iPhone", client = client, phone = phone,
        master = "Юрій", status = Status.AGREED,
    )

    private fun order(num: String, client: String, phone: String, when_: String) = ShopOrder(
        num = num, dateTime = when_, title = "дисплей", client = client, phone = phone,
        status = Status.ORDERED,
    )

    @Test
    fun `клієнти об'єднуються за телефоном з талонів і замовлень`() {
        val clients = buildClients(
            listOf(
                ticket("2418", "Олена К.", "+380 67 555 12 30", "12.11.26 10:24"),
                ticket("2421", "Іван М.", "380502227108", "13.11.26 12:00"),
            ),
            listOf(
                order("З-1042", "Олена Ковальчук", "+380675551230", "13.11.26 15:30"),
                order("З-1043", "Петро Б.", "", "14.11.26 09:00"),
            ),
        )
        assertEquals(3, clients.size)
        // найсвіжіший — вгорі
        assertEquals("Петро Б.", clients.first().name)
        val olena = clients.first { it.name.contains("Олена") }
        assertEquals(1, olena.tickets.size)
        assertEquals(1, olena.orders.size)
        assertEquals("+380675551230", olena.phone) // найсвіжіший телефон
        val petro = clients.first { it.name == "Петро Б." }
        assertEquals(0, petro.tickets.size)
        assertEquals(1, petro.orders.size)
    }

    // ---------- інвентаризація ----------

    @Test
    fun `інвентаризація — товар має кількість, поставка додає її в журнал`() {
        val s = InventoryState.addSection("Тест-розділ")
        val c = InventoryState.addCategory(s.id, "Тест-категорія")
        val item = InventoryState.addItem(c.id, "Чохол", isService = false, price = "250", qty = 3)
        assertEquals(3, item.qty)

        InventoryState.receiveDelivery(item.id, 5, "постачальник")
        assertEquals(8, InventoryState.itemById(item.id)!!.qty)
        assertEquals(1, InventoryState.deliveriesOf(item.id).size)
        assertEquals(5, InventoryState.deliveriesOf(item.id).first().qty)

        InventoryState.receiveDelivery(item.id, 0) // нуль ігнорується
        assertEquals(8, InventoryState.itemById(item.id)!!.qty)

        InventoryState.removeSection(s.id)
        assertTrue(InventoryState.sections.none { it.id == s.id })
        assertNull(InventoryState.itemById(item.id))
        assertTrue(InventoryState.deliveries.none { it.itemId == item.id })
    }

    @Test
    fun `інвентаризація — послуга без кількості, поставки не застосовуються`() {
        val s = InventoryState.addSection("Тест-послуги")
        val c = InventoryState.addCategory(s.id, "Тест-категорія послуг")
        val svc = InventoryState.addItem(c.id, "Чистка вірусів", isService = true, qty = 7)
        assertTrue(svc.isService)
        assertEquals(0, svc.qty)
        InventoryState.receiveDelivery(svc.id, 4)
        assertEquals(0, InventoryState.itemById(svc.id)!!.qty)
        assertTrue(InventoryState.deliveriesOf(svc.id).isEmpty())
        InventoryState.removeSection(s.id)
        InventoryState.drainPendingOps()
    }

    @Test
    fun `дельта-синк — дії залишають брудні записи, drain повертає операції і чистить`() {
        InventoryState.drainPendingOps() // залишки попередніх тестів — скинути
        val s = InventoryState.addSection("Дельта-розділ")
        val c = InventoryState.addCategory(s.id, "Дельта-категорія")
        val ops = InventoryState.drainPendingOps()
        assertTrue(ops.isNotEmpty())
        val raw = ops.joinToString(" ") { it.toString() }
        assertTrue(raw.contains("inv_sections"))
        assertTrue(raw.contains("inv_categories"))
        assertTrue(raw.contains("\"meta\""))
        assertTrue(InventoryState.drainPendingOps().isEmpty()) // після drain — чисто
        InventoryState.removeSection(s.id)
        val delOps = InventoryState.drainPendingOps()
        assertTrue(delOps.joinToString(" ") { it.toString() }.contains("\"delete\""))
        InventoryState.drainPendingOps()
    }
}
