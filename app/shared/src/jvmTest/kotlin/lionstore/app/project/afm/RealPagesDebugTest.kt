package lionstore.app.project.afm

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/** Діагностика живого ланцюга: login → basket, точно як у застосунку.
 *  Креденшели не зберігаються в коді: задаються через середовище
 *  (AFM_DEBUG_LOGIN / AFM_DEBUG_PASSWORD); без них тест пропускається. */
class RealClientDebugTest {

    @Test
    fun debugLiveChain() = runBlocking {
        val user = System.getenv("AFM_DEBUG_LOGIN") ?: return@runBlocking
        val pass = System.getenv("AFM_DEBUG_PASSWORD") ?: return@runBlocking
        val http = HttpClient(CIO) {
            followRedirects = false
            expectSuccess = false
        }
        val client = AfmClient(http)

        val login = client.login(user, pass)
        println("LOGIN: $login")
        println("COOKIES: ${client.savedCookies().take(60)}…")

        val header = client.sessionHeader()
        println("SESSION: $header")

        val items = client.basketItems()
        println("BASKET: ${if (items is AfmResult.Ok) items.value.size else items}")
        if (items is AfmResult.Ok) items.value.forEach { println("  ${it.code} x${it.quantity} ${it.priceUah} ₴ :: ${it.name.take(50)}") }

        val orders = client.orders()
        println("ORDERS: ${if (orders is AfmResult.Ok) orders.value.size else orders}")

        // сирий запит — подивитись статус і куди редірект
        val raw = http.get("https://afm.com.ua/customer/basket") {
            headers {
                append(HttpHeaders.UserAgent, AfmClient.UA)
                append(HttpHeaders.Accept, "application/json, text/html, */*")
                append(HttpHeaders.AcceptLanguage, "uk-UA,uk;q=0.9")
                append("Referer", "https://afm.com.ua/")
                append(HttpHeaders.Cookie, client.savedCookies())
            }
        }
        println("RAW basket: status=${raw.status.value} location=${raw.headers[HttpHeaders.Location]} len=${raw.bodyAsBytes().size}")
    }
}
