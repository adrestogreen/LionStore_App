package lionstore.app.project.afm

import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.request.headers
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * HTTP-клієнт AFM (Ktor). Один на весь застосунок — одна сесія afm.com.ua
 * на команду (ТЗ 6.10). Cookie-джар ручне, щоб сесію можна було зберегти у файл.
 *
 * УВАГА: замовлення та повернення через цей клієнт — РЕАЛЬНІ дії робочого акаунта.
 */
class AfmClient(private val http: HttpClient) {

    companion object {
        const val BASE = "https://afm.com.ua"
        const val UA =
            "Mozilla/5.0 (Linux; Android 13; SM-S916B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        /** Пауза між серією запитів — rate-limit, без агресивного паралелізму (спекація, §4). */
        private const val MIN_GAP_MS = 350L
    }

    private val cookies = LinkedHashMap<String, String>()
    private val mutex = Mutex()
    private var lastCall = 0L

    fun savedCookies(): String = cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }

    fun hasSessionCookie(): Boolean = cookies.containsKey("cstauth")

    fun restoreCookies(raw: String) {
        raw.split(";").forEach { part ->
            val p = part.trim()
            if (p.isEmpty()) return@forEach
            val kv = p.split("=", limit = 2)
            if (kv.size == 2) cookies[kv[0].trim()] = kv[1].trim()
        }
    }

    // ---------- автентифікація ----------

    suspend fun login(login: String, password: String): AfmResult<Unit> {
        val body = """{"login":${jsonStr(login)},"password":${jsonStr(password)},"lang":"uk-ua","w":1080}"""
        return postJson("$BASE/do-login", body).mapJsonEl { el ->
            if (el.obj()?.str("status") == "success") JsonMapped.Val(Unit)
            else JsonMapped.Fail(el.obj()?.str("message") ?: "Неправильний логін або пароль")
        }
    }

    // ---------- сесія / стан ----------

    suspend fun notifications(): AfmResult<AfmSessionInfo> =
        get("$BASE/notifications?w=1080").mapJson { el ->
            JsonMapped.Val(AfmSessionInfo(online = el.getInt("online") ?: 0, cartCount = el.getInt("product_count") ?: 0))
        }

    suspend fun sessionHeader(): AfmResult<AfmSessionInfo> =
        getHtml("$BASE/customer/basket").map { parseSessionHeader(it) }

    // ---------- пошук ----------

    /** Живий пошук сайту (потрібна сесія; головний шлях пошуку). */
    suspend fun search(query: String, page: Int = 1): AfmResult<AfmSearchPage> =
        get("$BASE/search?query=${query.encodeURLParameter()}&xhr=true&page=$page").mapJson { el ->
            JsonMapped.Val(
                AfmSearchPage(
                    cards = parseSearchFragment(el.obj()?.str("products") ?: ""),
                    haveMore = el.obj()?.str("have_more") == "true",
                )
            )
        }

    // ---------- кошик ----------

    suspend fun basketItems(): AfmResult<List<AfmCartItem>> =
        getHtml("$BASE/customer/basket").map { parseBasketHtml(it) }

    suspend fun addToBasket(code: String, quantity: Int): AfmResult<Int> =
        postJson("$BASE/customer/basket/add", """{"code":${jsonStr(code)},"quantity":$quantity}""").mapJsonEl { el ->
            el.obj()?.obj("data")?.str("quantity")?.toIntOrNull()?.let { JsonMapped.Val(it) }
                ?: JsonMapped.Val(quantity)
        }

    suspend fun saveBasket(items: List<AfmCartItem>): AfmResult<Unit> {
        val body = items.joinToString(",", "[", "]") {
            """{"code":${jsonStr(it.code)},"quantity":${it.quantity}}"""
        }
        return postJson("$BASE/customer/basket/save", body).mapEl { }
    }

    suspend fun deleteBasket(codes: List<String>): AfmResult<Unit> {
        val body = codes.joinToString(",", "[", "]") { jsonStr(it) }
        return postJson("$BASE/customer/basket/delete", body).mapEl { }
    }

    /** Підтвердження замовлення — РЕАЛЬНА дія з робочого акаунта. */
    suspend fun placeOrder(comment: String, items: List<AfmCartItem>): AfmResult<Unit> {
        val products = items.joinToString(",", "[", "]") {
            """{"code":${jsonStr(it.code)},"quantity":${it.quantity}}"""
        }
        val body = """{"comment":${jsonStr(comment)},"products":$products}"""
        return postJson("$BASE/customer/basket/order", body).mapEl { }
    }

    // ---------- замовлення ----------

    suspend fun orders(): AfmResult<List<AfmOrderSummary>> =
        getHtml("$BASE/customer/orders").map { parseOrdersHtml(it) }

    suspend fun order(hash: String): AfmResult<AfmOrder> =
        getHtml("$BASE/customer/orders/$hash").map { parseOrderPageHtml(it).copy(hash = hash) }

    // ---------- прайс ----------

    enum class PriceKind(val fileName: String) {
        INSTOCK("afm.com.ua-instock.yml"),
        ALL("afm.com.ua-all.yml"),
    }

    /** Завантаження прайса; 304 → Ok(null) — кеш ще валідний. */
    suspend fun priceFile(kind: PriceKind, etag: String?, lastModified: String?): AfmResult<PriceDownload?> = throttle {
        val res = http.get("$BASE/price-files/${kind.fileName}") {
            browserHeaders()
            if (etag != null) headers.append(HttpHeaders.IfNoneMatch, etag)
            if (lastModified != null) headers.append(HttpHeaders.IfModifiedSince, lastModified)
        }
        captureCookies(res)
        when {
            res.status == HttpStatusCode.NotModified -> AfmResult.Ok(null)
            res.status.isSuccess() -> AfmResult.Ok(
                PriceDownload(decodeAfmBody(res.bodyAsBytes()), res.headers[HttpHeaders.ETag], res.headers[HttpHeaders.LastModified])
            )
            else -> AfmResult.Err("Прайс: HTTP ${res.status.value}")
        }
    }

    // ---------- модуль браку (резерв на майбутнє, ТЗ 6.7 — UI не використовує) ----------

    suspend fun defectiveLatest(): AfmResult<List<DefectiveRow>> =
        getHtml("$BASE/customer/defective-goods/latest").map { parseDefectiveLatest(it) }

    suspend fun defectiveSave(comment: String, rows: List<DefectiveRow>): AfmResult<Unit> {
        val products = rows.joinToString(",", "[", "]") {
            """{"code":${jsonStr(it.code)},"quantity":${it.quantity},"comment":""}"""
        }
        val body = """{"comment":${jsonStr(comment)},"products":$products}"""
        return postJson("$BASE/customer/defective-goods/save", body).mapEl { }
    }

    // ---------- внутрішнє ----------

    /**
     * Заголовки браузера + сесійна кукі. ОБОВ'ЯЗКОВО extension на HttpRequestBuilder —
     * всередині звичайного методу `headers {}` не має receiver і Cookie не додається.
     */
    private fun HttpRequestBuilder.browserHeaders() {
        headers {
            append(HttpHeaders.UserAgent, UA)
            append(HttpHeaders.Accept, "application/json, text/html, */*")
            append(HttpHeaders.AcceptLanguage, "uk-UA,uk;q=0.9")
            append("Referer", "$BASE/")
            if (cookies.isNotEmpty()) append(HttpHeaders.Cookie, savedCookies())
        }
    }

    private suspend fun <T> throttle(block: suspend () -> AfmResult<T>): AfmResult<T> = mutex.withLock {
        val now = Clock.System.now().toEpochMilliseconds()
        val wait = MIN_GAP_MS - (now - lastCall)
        if (wait > 0) delay(wait)
        lastCall = Clock.System.now().toEpochMilliseconds()
        block()
    }

    private suspend fun getHtml(url: String): AfmResult<String> = throttle {
        val res = http.get(url) { browserHeaders() }
        captureCookies(res)
        when {
            isAuthRedirect(res) -> AfmResult.Err("Сесія AFM завершилась", authFailed = true)
            res.status.isSuccess() -> AfmResult.Ok(decodeAfmBody(res.bodyAsBytes()))
            else -> AfmResult.Err("HTTP ${res.status.value}: ${url.substringAfterLast('/')}")
        }
    }

    private suspend fun get(url: String): AfmResult<String> = getHtml(url)

    private suspend fun postJson(url: String, body: String): AfmResult<JsonElement> = throttle {
        val res = http.post(url) {
            browserHeaders()
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        captureCookies(res)
        when {
            isAuthRedirect(res) -> AfmResult.Err("Сесія AFM завершилась", authFailed = true)
            !res.status.isSuccess() -> AfmResult.Err("HTTP ${res.status.value}")
            else -> {
                val text = res.bodyAsText()
                runCatching { AfmResult.Ok(Json.parseToJsonElement(text)) }
                    .getOrElse { AfmResult.Err("Некоректна відповідь AFM") }
            }
        }
    }

    private fun isAuthRedirect(res: HttpResponse): Boolean {
        if (res.status == HttpStatusCode.Unauthorized) return true
        val loc = res.headers[HttpHeaders.Location] ?: return false
        return loc.contains("/login")
    }

    private fun captureCookies(res: HttpResponse) {
        res.headers.getAll(HttpHeaders.SetCookie)?.forEach { raw ->
            val kv = raw.split(";").firstOrNull() ?: return@forEach
            val p = kv.split("=", limit = 2)
            if (p.size == 2) cookies[p[0].trim()] = p[1].trim()
        }
    }

    private inline fun <T> AfmResult<String>.map(f: (String) -> T): AfmResult<T> = when (this) {
        is AfmResult.Ok -> AfmResult.Ok(f(value))
        is AfmResult.Err -> this
    }

    private inline fun <T> AfmResult<JsonElement>.mapEl(f: (JsonElement) -> T): AfmResult<T> = when (this) {
        is AfmResult.Ok -> AfmResult.Ok(f(value))
        is AfmResult.Err -> this
    }

    private inline fun <T> AfmResult<String>.mapJson(f: (JsonElement) -> JsonMapped<T>): AfmResult<T> = when (this) {
        is AfmResult.Ok -> runCatching {
            when (val r = f(Json.parseToJsonElement(value))) {
                is JsonMapped.Val -> AfmResult.Ok(r.v)
                is JsonMapped.Fail -> AfmResult.Err(r.msg)
            }
        }.getOrElse { AfmResult.Err("Некоректна відповідь AFM") }
        is AfmResult.Err -> this
    }

    private inline fun <T> AfmResult<JsonElement>.mapJsonEl(f: (JsonElement) -> JsonMapped<T>): AfmResult<T> = when (this) {
        is AfmResult.Ok -> runCatching {
            when (val r = f(value)) {
                is JsonMapped.Val -> AfmResult.Ok(r.v)
                is JsonMapped.Fail -> AfmResult.Err(r.msg)
            }
        }.getOrElse { AfmResult.Err("Некоректна відповідь AFM") }
        is AfmResult.Err -> this
    }
}

/** Тіло завантаженого прайса + кеш-заголовки для наступного запиту. */
class PriceDownload(val body: String, val etag: String?, val lastModified: String?)

/** Сторінка живого пошуку AFM: картки + ознака «є ще». */
data class AfmSearchPage(val cards: List<SearchCard>, val haveMore: Boolean)

/** Проміжний результат mapJson: або значення, або помилка з повідомленням AFM. */
internal sealed interface JsonMapped<out T> {
    data class Val<T>(val v: T) : JsonMapped<T>
    data class Fail(val msg: String) : JsonMapped<Nothing>
}

internal fun JsonElement.obj(): JsonObject? = this as? JsonObject

internal fun JsonElement.obj(key: String): JsonObject? = (this as? JsonObject)?.get(key) as? JsonObject

internal fun JsonElement.str(key: String): String? = ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.content

internal fun JsonElement.getInt(key: String): Int? =
    ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.content?.trim()?.toDoubleOrNull()?.toInt()

private fun jsonStr(s: String): String {
    val escaped = s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")
    return "\"$escaped\""
}
