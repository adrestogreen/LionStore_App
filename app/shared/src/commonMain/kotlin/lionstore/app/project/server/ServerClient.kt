package lionstore.app.project.server

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import lionstore.app.project.afm.CatalogSnapshot
import lionstore.app.project.afm.InventorySnapshot
import lionstore.app.project.afm.Receipt
import lionstore.app.project.afm.PartDefect
import lionstore.app.project.afm.PartReturn
import lionstore.app.project.afm.PartStock
import lionstore.app.project.afm.ReturnAct
import lionstore.app.project.afm.UsedEntry
import lionstore.app.project.afm.createAfmHttpClient
import lionstore.app.project.ui.EarnEntry

/**
 * HTTP-клієнт сервера LionStore (Ktor на Oracle, ТЗ 2.2). DTO — у форматі бота
 * (snake_case), як повертає API. Усі виклики вимагають заголовок X-API-Key.
 */

@Serializable
data class ServerRepairDto(
    @SerialName("repair_id") val repairId: Int = 0,
    @SerialName("date_creation") val dateCreation: String = "",
    @SerialName("time_creation") val timeCreation: String = "",
    @SerialName("model_name") val modelName: String = "",
    @SerialName("repair_description") val repairDescription: String = "",
    @SerialName("client_name") val clientName: String = "",
    @SerialName("client_phone_number") val clientPhoneNumber: String = "",
    @SerialName("receipt_status") val receiptStatus: String = "",
    @SerialName("repair_status") val repairStatus: String = "",
    @SerialName("worker") val worker: String = "",
    @SerialName("price_work") val priceWork: String = "",
    @SerialName("final_price") val finalPrice: Double = 0.0,
    @SerialName("repair_period") val repairPeriod: String = "",
    @SerialName("date_ending") val dateEnding: String = "",
    @SerialName("time_ending") val timeEnding: String = "",
    @SerialName("source_order_id") val sourceOrderId: Int? = null,
)

@Serializable
data class ServerOrderDto(
    @SerialName("order_id") val orderId: Int = 0,
    @SerialName("order_type") val orderType: String = "client",
    @SerialName("order_name") val orderName: String = "",
    @SerialName("order_description") val orderDescription: String = "",
    @SerialName("order_status") val orderStatus: String = "",
    @SerialName("receipt_status") val receiptStatus: String = "",
    @SerialName("date_creation") val dateCreation: String = "",
    @SerialName("time_creation") val timeCreation: String = "",
    @SerialName("date_ending") val dateEnding: String = "",
    @SerialName("time_ending") val timeEnding: String = "",
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone") val clientPhone: String? = null,
    @SerialName("estimated_price") val estimatedPrice: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
    @SerialName("converted_repair_id") val convertedRepairId: Int? = null,
)

@Serializable
data class ServerRepairList(val items: List<ServerRepairDto> = emptyList(), val total: Long = 0)

@Serializable
data class ServerOrderList(val items: List<ServerOrderDto> = emptyList(), val total: Long = 0)

@Serializable
data class ServerConvertResponse(val repair: ServerRepairDto, val order: ServerOrderDto)

@Serializable
data class ServerWorkerList(val workers: List<String> = emptyList())

@Serializable
data class ServerHealth(val status: String? = null, val mongo: String? = null, val db: String? = null)

// ---------- власні колекції CRM (клієнти, інвентаризація, заробіток, команда, ящик) ----------

/** Клієнт з колекції clients (агрегує сервер з талонів + замовлень). */
@Serializable
data class ServerClientDoc(
    @SerialName("client_key") val clientKey: String = "",
    val name: String = "",
    val phone: String = "",
    @SerialName("ticket_count") val ticketCount: Int = 0,
    @SerialName("order_count") val orderCount: Int = 0,
    @SerialName("ticket_nums") val ticketNums: List<Int> = emptyList(),
    @SerialName("order_nums") val orderNums: List<Int> = emptyList(),
    @SerialName("last_date") val lastDate: String = "",
    @SerialName("last_time") val lastTime: String = "",
    @SerialName("last_epoch_day") val lastEpochDay: Long = 0,
)

@Serializable
data class ServerClientList(val items: List<ServerClientDoc> = emptyList(), val total: Long = 0)

@Serializable
data class ServerSyncOk(val ok: Boolean = false, val written: Int = 0, val count: Int = 0)

/** Член команди (колекція team). */
@Serializable
data class TeamMember(
    val name: String = "",
    val role: String = "",
    val phone: String = "",
    val active: Boolean = true,
)

@Serializable
private data class ServerItemList(val items: List<EarnEntry> = emptyList())

@Serializable
private data class ServerTeamList(val items: List<TeamMember> = emptyList())

@Serializable
private data class ServerReceiptList(val items: List<Receipt> = emptyList())

/** Знімок ящика запчастин для POST /partsbox/sync (collections parts_*). */
@Serializable
data class ServerPartsMeta(
    @SerialName("next_defect_id") val nextDefectId: Int = 1,
    @SerialName("next_return_id") val nextReturnId: Int = 1,
    @SerialName("next_act_num") val nextActNum: Int = 1,
    @SerialName("next_used_id") val nextUsedId: Int = 1,
)

@Serializable
data class ServerPartsSnapshot(
    val stock: List<PartStock> = emptyList(),
    val defects: List<PartDefect> = emptyList(),
    val returns: List<PartReturn> = emptyList(),
    val acts: List<ReturnAct> = emptyList(),
    @SerialName("used_log") val usedLog: List<UsedEntry> = emptyList(),
    val meta: ServerPartsMeta = ServerPartsMeta(),
)

// ---------- запити ----------

@Serializable
data class ServerRepairRequest(
    @SerialName("model_name") val modelName: String,
    @SerialName("repair_description") val repairDescription: String,
    @SerialName("client_name") val clientName: String,
    @SerialName("client_phone_number") val clientPhoneNumber: String,
    @SerialName("repair_status") val repairStatus: String,
    @SerialName("worker") val worker: String,
    @SerialName("price_work") val priceWork: String,
    @SerialName("final_price") val finalPrice: Double,
)

@Serializable
data class ServerRepairUpdate(
    @SerialName("model_name") val modelName: String? = null,
    @SerialName("repair_description") val repairDescription: String? = null,
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone_number") val clientPhoneNumber: String? = null,
    @SerialName("repair_status") val repairStatus: String? = null,
    @SerialName("worker") val worker: String? = null,
    @SerialName("price_work") val priceWork: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
)

@Serializable
data class ServerOrderRequest(
    @SerialName("order_type") val orderType: String = "client",
    @SerialName("order_name") val orderName: String,
    @SerialName("order_description") val orderDescription: String,
    @SerialName("order_status") val orderStatus: String = "Нове замовлення",
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone") val clientPhone: String? = null,
    @SerialName("estimated_price") val estimatedPrice: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
)

@Serializable
data class ServerOrderUpdate(
    @SerialName("order_name") val orderName: String? = null,
    @SerialName("order_description") val orderDescription: String? = null,
    @SerialName("order_status") val orderStatus: String? = null,
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone") val clientPhone: String? = null,
    @SerialName("estimated_price") val estimatedPrice: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
)

class ServerException(val code: Int, message: String) : Exception(message)

class ServerClient(private val baseUrl: String, private val apiKey: String) {

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
    }

    private val http: HttpClient = createAfmHttpClient()
        ?: throw IllegalStateException("Мережа недоступна на цій платформі")

    private suspend fun exec(method: HttpMethod, path: String, query: String = "", body: String? = null): String {
        val url = baseUrl + path + if (query.isNotEmpty()) "?$query" else ""
        val res = when (method) {
            HttpMethod.Get -> http.get(url) { headers.append("X-API-Key", apiKey) }
            HttpMethod.Post -> http.post(url) {
                headers.append("X-API-Key", apiKey)
                body?.let { contentType(ContentType.Application.Json); setBody(it) }
            }
            else -> http.put(url) {
                headers.append("X-API-Key", apiKey)
                body?.let { contentType(ContentType.Application.Json); setBody(it) }
            }
        }
        val text = res.bodyAsText()
        if (!res.status.isSuccess()) {
            throw ServerException(res.status.value, "HTTP ${res.status.value}: ${text.take(140)}")
        }
        return text
    }

    private fun params(vararg pairs: Pair<String, String?>): String =
        pairs.filter { !it.second.isNullOrBlank() }
            .joinToString("&") { "${it.first}=${it.second!!.encodeURLParameter()}" }

    // ---------- виклики ----------

    suspend fun health(): ServerHealth =
        json.decodeFromString(exec(HttpMethod.Get, "/health"))

    suspend fun repairs(
        q: String? = null, repairStatus: String? = null, receiptStatus: String? = null,
        worker: String? = null, limit: Int = 500,
    ): ServerRepairList =
        json.decodeFromString(
            exec(HttpMethod.Get, "/repairs", params("q" to q, "repair_status" to repairStatus, "receipt_status" to receiptStatus, "worker" to worker, "limit" to limit.toString())),
        )

    suspend fun createRepair(r: ServerRepairRequest): ServerRepairDto =
        json.decodeFromString(exec(HttpMethod.Post, "/repairs", body = json.encodeToString(ServerRepairRequest.serializer(), r)))

    suspend fun updateRepair(repairId: Int, u: ServerRepairUpdate): ServerRepairDto =
        json.decodeFromString(
            exec(HttpMethod.Put, "/repairs/$repairId", body = json.encodeToString(ServerRepairUpdate.serializer(), u)),
        )

    suspend fun cancelRepair(repairId: Int): ServerRepairDto =
        json.decodeFromString(exec(HttpMethod.Post, "/repairs/$repairId/cancel"))

    suspend fun orders(
        q: String? = null, orderStatus: String? = null, receiptStatus: String? = null,
        orderType: String? = null, limit: Int = 500,
    ): ServerOrderList =
        json.decodeFromString(
            exec(HttpMethod.Get, "/orders", params("q" to q, "order_status" to orderStatus, "receipt_status" to receiptStatus, "order_type" to orderType, "limit" to limit.toString())),
        )

    suspend fun createOrder(o: ServerOrderRequest): ServerOrderDto =
        json.decodeFromString(exec(HttpMethod.Post, "/orders", body = json.encodeToString(ServerOrderRequest.serializer(), o)))

    suspend fun updateOrder(orderId: Int, u: ServerOrderUpdate): ServerOrderDto =
        json.decodeFromString(
            exec(HttpMethod.Put, "/orders/$orderId", body = json.encodeToString(ServerOrderUpdate.serializer(), u)),
        )

    suspend fun cancelOrder(orderId: Int): ServerOrderDto =
        json.decodeFromString(exec(HttpMethod.Post, "/orders/$orderId/cancel"))

    suspend fun convertOrder(orderId: Int, worker: String, priceWork: String?): ServerConvertResponse {
        val body = """{"worker":${jsonStr(worker)}${priceWork?.let { ",\"price_work\":${jsonStr(it)}" } ?: ""}}"""
        return json.decodeFromString(exec(HttpMethod.Post, "/orders/$orderId/convert", body = body))
    }

    suspend fun workers(): List<String> =
        json.decodeFromString<ServerWorkerList>(exec(HttpMethod.Get, "/workers")).workers

    // ---------- власні колекції CRM ----------

    /** Клієнти з колекції clients (оновлюються дією POST /clients/sync). */
    suspend fun clients(): ServerClientList =
        json.decodeFromString(exec(HttpMethod.Get, "/clients"))

    /** Перебудувати колекцію clients з талонів і замовлень (на сервері). */
    suspend fun syncClients(): Int =
        json.decodeFromString<ServerSyncOk>(exec(HttpMethod.Post, "/clients/sync")).count

    suspend fun inventory(): InventorySnapshot =
        json.decodeFromString(exec(HttpMethod.Get, "/inventory"))

    suspend fun syncInventory(s: InventorySnapshot) {
        exec(HttpMethod.Post, "/inventory/sync", body = json.encodeToString(InventorySnapshot.serializer(), s))
    }

    /** Каталог товарів магазину (колекції cat_*). */
    suspend fun catalog(): CatalogSnapshot =
        json.decodeFromString(exec(HttpMethod.Get, "/catalog"))

    suspend fun syncCatalog(s: CatalogSnapshot) {
        exec(HttpMethod.Post, "/catalog/sync", body = json.encodeToString(CatalogSnapshot.serializer(), s))
    }

    /** Чеки продажів магазину (колекція receipts, тільки додавання). */
    suspend fun receipts(): List<Receipt> =
        json.decodeFromString<ServerReceiptList>(exec(HttpMethod.Get, "/receipts")).items

    suspend fun syncReceipts(items: List<Receipt>) {
        exec(HttpMethod.Post, "/receipts/sync", body = json.encodeToString(ServerReceiptList(items)))
    }

    suspend fun earnings(): List<EarnEntry> =
        json.decodeFromString<ServerItemList>(exec(HttpMethod.Get, "/earnings")).items

    suspend fun syncEarnings(items: List<EarnEntry>) {
        exec(HttpMethod.Post, "/earnings/sync", body = json.encodeToString(ServerItemList(items)))
    }

    suspend fun team(): List<TeamMember> =
        json.decodeFromString<ServerTeamList>(exec(HttpMethod.Get, "/team")).items

    suspend fun syncTeam(items: List<TeamMember>) {
        exec(HttpMethod.Post, "/team/sync", body = json.encodeToString(ServerTeamList(items)))
    }

    suspend fun partsBox(): ServerPartsSnapshot =
        json.decodeFromString(exec(HttpMethod.Get, "/partsbox"))

    suspend fun syncPartsBox(s: ServerPartsSnapshot) {
        exec(HttpMethod.Post, "/partsbox/sync", body = json.encodeToString(ServerPartsSnapshot.serializer(), s))
    }

    /**
     * По-записний синк: список дельта-операцій (upsert/delete/insert/meta над
     * дозволеними колекціями) одним запитом. Формує afm-стани (deltaUpsert…).
     */
    suspend fun applyStoreOps(ops: List<JsonObject>) {
        if (ops.isEmpty()) return
        exec(
            HttpMethod.Post, "/store/apply",
            body = json.encodeToString(JsonObject.serializer(), JsonObject(mapOf("ops" to JsonArray(ops)))),
        )
    }

    private fun jsonStr(s: String): String =
        "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "") + "\""
}
