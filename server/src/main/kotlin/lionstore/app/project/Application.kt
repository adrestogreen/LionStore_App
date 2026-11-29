package lionstore.app.project

import com.mongodb.ConnectionString
import com.mongodb.MongoClientSettings
import com.mongodb.client.MongoClient
import com.mongodb.client.MongoClients
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.bson.BsonDocument
import org.bson.BsonInt32
import java.util.concurrent.TimeUnit

/**
 * LionStore CRM — сервер (Ktor, ТЗ 2.2). Конфіг з оточення
 * (systemd читає /opt/lionstore/config.env):
 *   PORT       — HTTP-порт, дефолт 8080
 *   MONGO_URI  — рядок підключення MongoDB Atlas
 *   MONGO_DB   — імʼя бази (дефолт repair_service — спільна з ботом, ТЗ 2.3)
 *   API_KEY    — ключ доступу (заголовок X-API-Key); без нього — лише / і /health
 */

private val STARTED = System.currentTimeMillis()
private const val VERSION = "1.0.0"

private var repo: Repo? = null
private var mongoStatus = "не налаштовано (MONGO_URI порожній)"
private var dbName = "repair_service"
private var apiKey: String? = null

@Serializable
data class RepairList(val items: List<RepairDto>, val total: Long)

@Serializable
data class OrderList(val items: List<OrderDto>, val total: Long)

@Serializable
data class WarrantyList(val items: List<WarrantyDto>, val total: Long)

@Serializable
data class ConvertResponse(val repair: RepairDto, val order: OrderDto)

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val uri = System.getenv("MONGO_URI")?.trim().orEmpty()
    dbName = System.getenv("MONGO_DB")?.trim()?.ifBlank { null } ?: "repair_service"
    apiKey = System.getenv("API_KEY")?.trim()?.ifBlank { null }

    if (uri.isNotEmpty()) {
        try {
            val client: MongoClient = MongoClients.create(
                MongoClientSettings.builder()
                    .applyConnectionString(ConnectionString(uri))
                    // без цього перший ping при недоступному Atlas висить 30с
                    .applyToClusterSettings { b -> b.serverSelectionTimeout(3, TimeUnit.SECONDS) }
                    .build(),
            )
            client.getDatabase(dbName).runCommand(BsonDocument("ping", BsonInt32(1)))
            repo = Repo(client, dbName)
            mongoStatus = "підключено"
        } catch (e: Exception) {
            mongoStatus = "помилка: ${e.message ?: e::class.simpleName}"
        }
    }

    embeddedServer(Netty, port = port, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun errorBody(message: String): String =
    Json.encodeToString(JsonObject.serializer(), JsonObject(mapOf("error" to JsonPrimitive(message))))

// ---------- допоміжне для власних колекцій CRM ----------

private fun JsonObject.arrayField(name: String): List<JsonObject> =
    (this[name] as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()

private fun JsonObject.objField(name: String): JsonObject =
    this[name] as? JsonObject ?: JsonObject(emptyMap())

private fun JsonObject.strField(name: String): String? =
    (this[name] as? JsonPrimitive)?.content

private fun JsonObject.valuesField(name: String): List<Any> =
    (this[name] as? JsonArray)?.mapNotNull { el ->
        (el as? JsonPrimitive)?.let { Repo.jsonValue(it) }
    } ?: emptyList()

/** Параметри запиту: limit (1..5000, дефолт 100), skip, довільні рядкові. */
private fun ApplicationCall.limitParam(): Int =
    request.queryParameters["limit"]?.toIntOrNull()?.coerceIn(1, 5000) ?: 100

private fun ApplicationCall.skipParam(): Int =
    request.queryParameters["skip"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0

fun Application.module() {
    install(io.ktor.server.plugins.contentnegotiation.ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }

    // ---------- авторизація: усе, крім / і /health, вимагає X-API-Key ----------
    intercept(io.ktor.server.application.ApplicationCallPipeline.Plugins) {
        val p = call.request.path()
        if (p == "/" || p == "/health") return@intercept
        when {
            apiKey == null -> {
                call.respondText(
                    errorBody("API_KEY не налаштовано на сервері"),
                    ContentType.Application.Json, HttpStatusCode.ServiceUnavailable,
                )
                finish()
            }
            call.request.headers["X-API-Key"] != apiKey -> {
                call.respondText(errorBody("Неавторизовано"), ContentType.Application.Json, HttpStatusCode.Unauthorized)
                finish()
            }
        }
    }

    routing {
        get("/") {
            call.respondText("""{"service":"lionstore-server","version":"$VERSION"}""")
        }
        get("/health") {
            call.respond(
                JsonObject(
                    mapOf(
                        "status" to JsonPrimitive("ok"),
                        "version" to JsonPrimitive(VERSION),
                        "uptimeSeconds" to JsonPrimitive((System.currentTimeMillis() - STARTED) / 1000),
                        "mongo" to JsonPrimitive(mongoStatus),
                        "db" to JsonPrimitive(dbName),
                        "auth" to JsonPrimitive(if (apiKey != null) "api-key" else "немає ключа"),
                    ),
                ),
            )
        }

        // ==================== РЕМОНТИ ====================

        get("/repairs") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val (items, total) = r.listRepairs(
                receiptStatus = call.request.queryParameters["receipt_status"],
                repairStatus = call.request.queryParameters["repair_status"],
                worker = call.request.queryParameters["worker"],
                q = call.request.queryParameters["q"],
                limit = call.limitParam(), skip = call.skipParam(),
            )
            call.respond(RepairList(items, total))
        }

        get("/repairs/{id}") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val dto = r.getRepair(call.parameters["id"]?.toIntOrNull() ?: -1)
            if (dto == null) call.respondText(errorBody("Талон не знайдено"), ContentType.Application.Json, HttpStatusCode.NotFound)
            else call.respond(dto)
        }

        post("/repairs") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val req = call.receive<RepairRequest>()
            if (req.repairStatus !in Repo.REPAIR_STATUSES) {
                call.respondText(
                    errorBody("repair_status має бути один із: ${Repo.REPAIR_STATUSES.joinToString()}"),
                    ContentType.Application.Json, HttpStatusCode.BadRequest,
                )
                return@post
            }
            call.respond(HttpStatusCode.Created, r.createRepair(req))
        }

        put("/repairs/{id}") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@put
            }
            val u = call.receive<RepairUpdate>()
            if (u.repairStatus != null && u.repairStatus !in Repo.REPAIR_STATUSES) {
                call.respondText(
                    errorBody("repair_status має бути один із: ${Repo.REPAIR_STATUSES.joinToString()}"),
                    ContentType.Application.Json, HttpStatusCode.BadRequest,
                )
                return@put
            }
            val dto = r.updateRepair(call.parameters["id"]?.toIntOrNull() ?: -1, u)
            if (dto == null) call.respondText(errorBody("Талон не знайдено"), ContentType.Application.Json, HttpStatusCode.NotFound)
            else call.respond(dto)
        }

        post("/repairs/{id}/cancel") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val dto = r.cancelRepair(call.parameters["id"]?.toIntOrNull() ?: -1)
            if (dto == null) call.respondText(errorBody("Талон не знайдено"), ContentType.Application.Json, HttpStatusCode.NotFound)
            else call.respond(dto)
        }

        get("/workers") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            call.respond(JsonObject(mapOf("workers" to kotlinx.serialization.json.JsonArray(r.distinctWorkers().map { JsonPrimitive(it) }))))
        }

        // ==================== ЗАМОВЛЕННЯ ====================

        get("/orders") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val (items, total) = r.listOrders(
                receiptStatus = call.request.queryParameters["receipt_status"],
                orderStatus = call.request.queryParameters["order_status"],
                orderType = call.request.queryParameters["order_type"],
                q = call.request.queryParameters["q"],
                limit = call.limitParam(), skip = call.skipParam(),
            )
            call.respond(OrderList(items, total))
        }

        get("/orders/{id}") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val dto = r.getOrder(call.parameters["id"]?.toIntOrNull() ?: -1)
            if (dto == null) call.respondText(errorBody("Замовлення не знайдено"), ContentType.Application.Json, HttpStatusCode.NotFound)
            else call.respond(dto)
        }

        post("/orders") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val req = call.receive<OrderRequest>()
            if (req.orderType !in listOf("client", "workshop")) {
                call.respondText(errorBody("order_type: client або workshop"), ContentType.Application.Json, HttpStatusCode.BadRequest)
                return@post
            }
            if (req.orderStatus !in Repo.ORDER_STATUSES) {
                call.respondText(
                    errorBody("order_status має бути один із: ${Repo.ORDER_STATUSES.joinToString()}"),
                    ContentType.Application.Json, HttpStatusCode.BadRequest,
                )
                return@post
            }
            call.respond(HttpStatusCode.Created, r.createOrder(req))
        }

        put("/orders/{id}") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@put
            }
            val u = call.receive<OrderUpdate>()
            if (u.orderStatus != null && u.orderStatus !in Repo.ORDER_STATUSES) {
                call.respondText(
                    errorBody("order_status має бути один із: ${Repo.ORDER_STATUSES.joinToString()}"),
                    ContentType.Application.Json, HttpStatusCode.BadRequest,
                )
                return@put
            }
            val dto = r.updateOrder(call.parameters["id"]?.toIntOrNull() ?: -1, u)
            if (dto == null) call.respondText(errorBody("Замовлення не знайдено"), ContentType.Application.Json, HttpStatusCode.NotFound)
            else call.respond(dto)
        }

        post("/orders/{id}/cancel") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val dto = r.cancelOrder(call.parameters["id"]?.toIntOrNull() ?: -1)
            if (dto == null) call.respondText(errorBody("Замовлення не знайдено"), ContentType.Application.Json, HttpStatusCode.NotFound)
            else call.respond(dto)
        }

        post("/orders/{id}/convert") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val c = call.receive<ConvertRequest>()
            if (c.worker.isBlank()) {
                call.respondText(errorBody("Потрібен виконавець (worker)"), ContentType.Application.Json, HttpStatusCode.BadRequest)
                return@post
            }
            val result = r.convertOrder(call.parameters["id"]?.toIntOrNull() ?: -1, c)
            if (result == null) call.respondText(errorBody("Замовлення не знайдено"), ContentType.Application.Json, HttpStatusCode.NotFound)
            else call.respond(ConvertResponse(result.first, result.second))
        }

        // ==================== ГАРАНТІЙНІ ====================

        get("/warranties") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val (items, total) = r.listWarranties(
                q = call.request.queryParameters["q"],
                limit = call.limitParam(), skip = call.skipParam(),
            )
            call.respond(WarrantyList(items, total))
        }

        post("/warranties") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val req = call.receive<WarrantyRequest>()
            if (req.warrantyMonths !in listOf(3, 6, 12, 24)) {
                call.respondText(errorBody("warranty_months: 3, 6, 12 або 24"), ContentType.Application.Json, HttpStatusCode.BadRequest)
                return@post
            }
            if (req.product.isBlank() || req.model.isBlank()) {
                call.respondText(errorBody("product і model обовʼязкові"), ContentType.Application.Json, HttpStatusCode.BadRequest)
                return@post
            }
            call.respond(HttpStatusCode.Created, r.createWarranty(req))
        }

        // ==================== КЛІЄНТИ (колекція clients; дія — POST /clients/sync) ====================

        get("/clients") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val docs = r.listClients()
            call.respond(
                JsonObject(
                    mapOf(
                        "items" to JsonArray(docs.map { Json.parseToJsonElement(it.toJson()) }),
                        "total" to JsonPrimitive(docs.size.toLong()),
                    ),
                ),
            )
        }

        post("/clients/sync") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            call.respond(JsonObject(mapOf("ok" to JsonPrimitive(true), "count" to JsonPrimitive(r.syncClients()))))
        }

        // ==================== ІНВЕНТАРИЗАЦІЯ (inv_sections / inv_categories / inv_items / inv_deliveries) ====================

        get("/inventory") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            call.respond(
                JsonObject(
                    mapOf(
                        "sections" to JsonArray(r.readAll("inv_sections")),
                        "categories" to JsonArray(r.readAll("inv_categories")),
                        "items" to JsonArray(r.readAll("inv_items")),
                        "deliveries" to JsonArray(r.readAll("inv_deliveries")),
                        "meta" to r.getMeta("inventory"),
                    ),
                ),
            )
        }

        post("/inventory/sync") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val body = call.receive<JsonObject>()
            val written = listOf(
                "sections" to "inv_sections",
                "categories" to "inv_categories",
                "items" to "inv_items",
                "deliveries" to "inv_deliveries",
            ).sumOf { (field, col) -> r.replaceAll(col, body.arrayField(field)) }
            r.putMeta("inventory", body.objField("meta"))
            call.respond(JsonObject(mapOf("ok" to JsonPrimitive(true), "written" to JsonPrimitive(written))))
        }

        // ==================== КАТАЛОГ ТОВАРІВ (cat_sections / cat_categories / cat_items) ====================

        get("/catalog") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            call.respond(
                JsonObject(
                    mapOf(
                        "sections" to JsonArray(r.readAll("cat_sections")),
                        "categories" to JsonArray(r.readAll("cat_categories")),
                        "items" to JsonArray(r.readAll("cat_items")),
                        "meta" to r.getMeta("catalog"),
                    ),
                ),
            )
        }

        post("/catalog/sync") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val body = call.receive<JsonObject>()
            val written = listOf(
                "sections" to "cat_sections",
                "categories" to "cat_categories",
                "items" to "cat_items",
            ).sumOf { (field, col) -> r.replaceAll(col, body.arrayField(field)) }
            r.putMeta("catalog", body.objField("meta"))
            call.respond(JsonObject(mapOf("ok" to JsonPrimitive(true), "written" to JsonPrimitive(written))))
        }

        // ==================== ПРОДАЖІ (колекція receipts — чеки магазину) ====================

        get("/receipts") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val items = r.readAll("receipts")
            call.respond(JsonObject(mapOf("items" to JsonArray(items), "total" to JsonPrimitive(items.size.toLong()))))
        }

        post("/receipts/sync") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val written = r.replaceAll("receipts", call.receive<JsonObject>().arrayField("items"))
            call.respond(JsonObject(mapOf("ok" to JsonPrimitive(true), "written" to JsonPrimitive(written))))
        }

        // ==================== ЗАРОБІТОК (колекція earnings) ====================

        get("/earnings") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val items = r.readAll("earnings")
            call.respond(JsonObject(mapOf("items" to JsonArray(items), "total" to JsonPrimitive(items.size.toLong()))))
        }

        post("/earnings/sync") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val written = r.replaceAll("earnings", call.receive<JsonObject>().arrayField("items"))
            call.respond(JsonObject(mapOf("ok" to JsonPrimitive(true), "written" to JsonPrimitive(written))))
        }

        // ==================== КОМАНДА (колекція team) ====================

        get("/team") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            val items = r.readAll("team")
            call.respond(JsonObject(mapOf("items" to JsonArray(items), "total" to JsonPrimitive(items.size.toLong()))))
        }

        post("/team/sync") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val written = r.replaceAll("team", call.receive<JsonObject>().arrayField("items"))
            call.respond(JsonObject(mapOf("ok" to JsonPrimitive(true), "written" to JsonPrimitive(written))))
        }

        // ==================== ЯЩИК ЗАПЧАСТИН (parts_stock / parts_defects / parts_returns / parts_acts / parts_usedlog) ====================

        get("/partsbox") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@get
            }
            call.respond(
                JsonObject(
                    mapOf(
                        "stock" to JsonArray(r.readAll("parts_stock")),
                        "defects" to JsonArray(r.readAll("parts_defects")),
                        "returns" to JsonArray(r.readAll("parts_returns")),
                        "acts" to JsonArray(r.readAll("parts_acts")),
                        "used_log" to JsonArray(r.readAll("parts_usedlog")),
                        "meta" to r.getMeta("partsbox"),
                    ),
                ),
            )
        }

        post("/partsbox/sync") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val body = call.receive<JsonObject>()
            val written = listOf(
                "stock" to "parts_stock",
                "defects" to "parts_defects",
                "returns" to "parts_returns",
                "acts" to "parts_acts",
                "used_log" to "parts_usedlog",
            ).sumOf { (field, col) -> r.replaceAll(col, body.arrayField(field)) }
            r.putMeta("partsbox", body.objField("meta"))
            call.respond(JsonObject(mapOf("ok" to JsonPrimitive(true), "written" to JsonPrimitive(written))))
        }

        // ==================== ПО-ЗАПИСНИЙ СИНК (delta) ====================
        // Один запит на дію: список операцій upsert/delete/insert/meta над
        // дозволеними колекціями. Конфлікт можливий лише на тому самому записі.
        // Снапшот-ендпоінти вище лишені для першого заливу (міграції).

        post("/store/apply") {
            val r = repo ?: run {
                call.respondText(errorBody("База не підключена"), ContentType.Application.Json, HttpStatusCode.ServiceUnavailable)
                return@post
            }
            val body = call.receive<JsonObject>()
            val ops = body.arrayField("ops")
            var written = 0
            var deleted = 0
            var rejected = 0
            for (op in ops) {
                val col = op.strField("col") ?: continue
                when (op.strField("op")) {
                    "upsert" -> {
                        val match = op.strField("match")
                        if (col in Repo.STORE_UPSERT && match != null && match in Repo.STORE_FIELDS) {
                            written += r.upsertDocs(col, match, op.arrayField("items"))
                        } else rejected++
                    }
                    "insert" -> {
                        if (col in Repo.STORE_INSERT) written += r.insertDocs(col, op.arrayField("items")) else rejected++
                    }
                    "delete" -> {
                        val field = op.strField("field")
                        if (col in Repo.STORE_DELETE && field != null && field in Repo.STORE_FIELDS) {
                            deleted += r.deleteDocs(col, field, op.valuesField("values"))
                        } else rejected++
                    }
                    "meta" -> {
                        if (col in Repo.STORE_META) {
                            r.putMeta(col, op.objField("meta"))
                            written++
                        } else rejected++
                    }
                    else -> rejected++
                }
            }
            call.respond(
                JsonObject(
                    mapOf(
                        "ok" to JsonPrimitive(rejected == 0),
                        "written" to JsonPrimitive(written),
                        "deleted" to JsonPrimitive(deleted),
                        "rejected" to JsonPrimitive(rejected),
                    ),
                ),
            )
        }
    }
}
