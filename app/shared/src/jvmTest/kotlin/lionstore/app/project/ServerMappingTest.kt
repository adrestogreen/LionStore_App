package lionstore.app.project

import lionstore.app.project.ui.Status
import lionstore.app.project.ui.botDateToUi
import lionstore.app.project.ui.botEstimatedToInt
import lionstore.app.project.ui.orderStatusFromBot
import lionstore.app.project.ui.orderStatusToBot
import lionstore.app.project.ui.parseStampDate
import lionstore.app.project.ui.repairStatusFromBot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Мапінг формату бота lionstore_v5 → моделі UI (ТЗ 2.3).
 * Реальні формати з живої бази: дата «22.11.2026», час «16.43.56» (крапками).
 */
class ServerMappingTest {

    @Test
    fun `бот-дата і час мапляться в UI формат`() {
        assertEquals("22.11.26 16:43", botDateToUi("22.11.2026", "16.43.56"))
    }

    @Test
    fun `botDateToUi не ламає вже UI-формат`() {
        assertEquals("12.11.26 10:24", botDateToUi("12.11.26", "10:24"))
    }

    @Test
    fun `parseStampDate бере 4-значний рік бота і 2-значний UI`() {
        assertEquals(2026, parseStampDate("22.11.2026 16.43.56").year)
        assertEquals(2026, parseStampDate("12.11.26 10:24").year)
        assertEquals(22, parseStampDate("22.11.2026").dayOfMonth)
    }

    @Test
    fun `статуси ремонтів 1-в-1 з ботом`() {
        assertEquals(Status.AGREED, repairStatusFromBot("Активний", "На узгодженні"))
        assertEquals(Status.IN_PROGRESS, repairStatusFromBot("Активний", "В процесі"))
        assertEquals(Status.WAIT_PARTS, repairStatusFromBot("Активний", "Чекає запчастин"))
        assertEquals(Status.READY, repairStatusFromBot("Активний", "Готовий до видачі"))
        assertEquals(Status.DONE, repairStatusFromBot("Неактивний", "Завершений"))
    }

    @Test
    fun `скасований бот-талон не показується в застосунку`() {
        assertNull(repairStatusFromBot("Скасований", "В процесі"))
        assertNull(orderStatusFromBot("Скасований", "Нове замовлення"))
    }

    @Test
    fun `статуси замовлень мапляться обидва боки`() {
        assertEquals(Status.ORDER_NEW, orderStatusFromBot("Активний", "Нове замовлення"))
        assertEquals(Status.ORDERED, orderStatusFromBot("Активний", "Замовлення створене"))
        assertEquals(Status.ORDER_READY, orderStatusFromBot("Активний", "Готове до видачі"))
        assertEquals(Status.ORDER_DONE, orderStatusFromBot("Неактивний", "Завершено"))
        assertEquals("Нове замовлення", orderStatusToBot(Status.ORDER_NEW))
        assertEquals("Замовлення створене", orderStatusToBot(Status.ORDERED))
        assertEquals("Готове до видачі", orderStatusToBot(Status.ORDER_READY))
        assertEquals("Завершено", orderStatusToBot(Status.ORDER_DONE))
    }

    @Test
    fun `орієнтовна ціна-текст бота парситься у число для плитки`() {
        assertEquals(250, botEstimatedToInt("250-350"))
        assertEquals(500, botEstimatedToInt("500"))
        assertEquals(0, botEstimatedToInt(""))
        assertEquals(0, botEstimatedToInt(null))
        assertEquals(0, botEstimatedToInt("уточнюється"))
    }
}
