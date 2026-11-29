package lionstore.app.project

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.MongoDatabase
import com.mongodb.client.model.Filters
import com.mongodb.client.model.FindOneAndUpdateOptions
import com.mongodb.client.model.Projections
import com.mongodb.client.model.ReplaceOptions
import com.mongodb.client.model.ReturnDocument
import com.mongodb.client.model.Sorts
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import org.bson.Document
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.regex.Pattern

/**
 * Шар доступу до MongoDB у ФОРМАТІ БОТА lionstore_v5 (ТЗ 2.3):
 *  — імена полів, статуси, формати дат 1:1 як у бота;
 *  — двоповерхова статусна машина відтворена точно
 *    (repair_status/order_status + receipt_status + дати завершення);
 *  — нічого не видаляємо і не перейменовуємо — тільки те, що пише бот.
 */

class Repo(private val client: MongoClient, private val dbName: String) {

    companion object {
        /** Формати часу бота: дата «DD.MM.YYYY», час «HH.MM.SS» — КРАПКАМИ, не двокрапками. */
        val DF: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        val TF: DateTimeFormatter = DateTimeFormatter.ofPattern("HH.mm.ss")

        const val ACTIVE = "Активний"
        const val INACTIVE = "Неактивний"
        const val CANCELLED = "Скасований"

        const val REPAIR_DONE = "Завершений"
        const val ORDER_DONE = "Завершено"

        val REPAIR_STATUSES = listOf("На узгодженні", "В процесі", "Чекає запчастин", "Готовий до видачі", "Завершений")
        val ORDER_STATUSES = listOf("Нове замовлення", "Замовлення створене", "Готове до видачі", "Завершено")

        // --- по-записний синк (POST /store/apply): дозволені колекції і поля ---
        val STORE_UPSERT = setOf(
            "inv_sections", "inv_categories", "inv_items", "inv_deliveries",
            "cat_sections", "cat_categories", "cat_items",
            "team", "parts_stock", "parts_defects", "parts_returns", "parts_acts", "parts_usedlog",
        )
        val STORE_INSERT = setOf("earnings", "inv_deliveries", "receipts")
        val STORE_DELETE = setOf(
            "inv_sections", "inv_categories", "inv_items", "inv_deliveries",
            "cat_sections", "cat_categories", "cat_items",
            "team", "parts_stock", "parts_defects", "parts_returns", "parts_acts", "parts_usedlog",
        )
        val STORE_META = setOf("inventory", "catalog", "partsbox")
        val STORE_FIELDS = setOf("id", "code", "name", "num")

        /** JsonPrimitive → значення для фільтра Mongo (рядок/число/логічне). */
        fun jsonValue(p: JsonPrimitive): Any = when {
            p.isString -> p.content
            else -> p.longOrNull ?: p.doubleOrNull ?: p.booleanOrNull ?: p.content
        }
    }

    private val db: MongoDatabase get() = client.getDatabase(dbName)
    private val repairs: MongoCollection<Document> get() = db.getCollection("repair_tickets")
    private val orders: MongoCollection<Document> get() = db.getCollection("order_tickets")
    private val warranties: MongoCollection<Document> get() = db.getCollection("warranty_tickets")

    // ---------- допоміжне ----------

    private fun Document.mongoId(): String = getObjectId("_id").toHexString()
    private fun Document.intOr(field: String): Int = (get(field) as? Number)?.toInt() ?: 0
    private fun Document.intOrNull(field: String): Int? = (get(field) as? Number)?.toInt()
    private fun Document.doubleOr(field: String): Double = (get(field) as? Number)?.toDouble() ?: 0.0
    /**
     * Обережне читання рядка: у старих записах бота поля можуть бути числами
     * (напр. price_work float у 145 старих талонів). Число → без «.0» на цілих.
     */
    private fun Document.strOr(field: String): String = when (val v = get(field)) {
        null -> ""
        is String -> v
        is Number -> {
            val d = v.toDouble()
            if (d == kotlin.math.floor(d) && !d.isInfinite()) d.toLong().toString() else v.toString()
        }
        else -> v.toString()
    }

    private fun Document.strOrNull(field: String): String? =
        if (containsKey(field) && get(field) != null) strOr(field) else null

    /** Наступний id: max+1 по колекції — так само, як у бота (не атомарно, прийнятно для 6 користувачів). */
    private fun nextId(col: MongoCollection<Document>, field: String): Int =
        (col.find().sort(Sorts.descending(field)).limit(1).first()?.intOr(field) ?: 0) + 1

    private fun searchRegex(q: String): Pattern =
        Pattern.compile(Pattern.quote(q.trim()), Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)

    // ---------- маппери ----------

    private fun Document.toRepairDto(): RepairDto = RepairDto(
        mongoId = mongoId(), repairId = intOr("repair_id"),
        dateCreation = strOr("date_creation"), timeCreation = strOr("time_creation"),
        modelName = strOr("model_name"), repairDescription = strOr("repair_description"),
        clientName = strOr("client_name"), clientPhoneNumber = strOr("client_phone_number"),
        receiptStatus = strOr("receipt_status"), repairStatus = strOr("repair_status"),
        worker = strOr("worker"), priceWork = strOr("price_work"),
        finalPrice = doubleOr("final_price"), repairPeriod = strOr("repair_period"),
        dateEnding = strOr("date_ending"), timeEnding = strOr("time_ending"),
        sourceOrderId = intOrNull("source_order_id"),
    )

    private fun Document.toOrderDto(): OrderDto = OrderDto(
        mongoId = mongoId(), orderId = intOr("order_id"),
        orderType = strOr("order_type"), orderName = strOr("order_name"),
        orderDescription = strOr("order_description"),
        orderStatus = strOr("order_status"), receiptStatus = strOr("receipt_status"),
        dateCreation = strOr("date_creation"), timeCreation = strOr("time_creation"),
        dateEnding = strOr("date_ending"), timeEnding = strOr("time_ending"),
        clientName = strOrNull("client_name"), clientPhone = strOrNull("client_phone"),
        estimatedPrice = strOrNull("estimated_price"),
        finalPrice = (get("final_price") as? Number)?.toDouble(),
        convertedRepairId = intOrNull("converted_repair_id"),
    )

    private fun Document.toWarrantyDto(): WarrantyDto = WarrantyDto(
        mongoId = mongoId(), warrantyId = intOr("warranty_id"),
        product = strOr("product"), model = strOr("model"),
        saleDate = strOr("sale_date"), warrantyMonths = intOr("warranty_months"),
        warrantyUntil = strOr("warranty_until"), serialNumber = strOr("serial_number"),
        clientPhone = strOr("client_phone"),
        dateCreation = strOr("date_creation"), timeCreation = strOr("time_creation"),
    )

    // ---------- ремонти ----------

    fun createRepair(r: RepairRequest, sourceOrderId: Int? = null): RepairDto {
        val now = java.time.LocalDateTime.now()
        val doc = Document(
            "date_creation", now.format(DF),
        ).append("time_creation", now.format(TF))
            .append("repair_id", nextId(repairs, "repair_id"))
            .append("model_name", r.modelName.ifBlank { "—" })
            .append("repair_description", r.repairDescription)
            .append("client_name", r.clientName.ifBlank { "—" })
            .append("client_phone_number", r.clientPhoneNumber)
            .append("receipt_status", ACTIVE)
            .append("repair_status", r.repairStatus)
            .append("worker", r.worker)
            .append("price_work", r.priceWork)
            .append("final_price", r.finalPrice)
            .append("repair_period", now.toLocalDate().plusDays(90).format(DF))
            .append("date_ending", "0")
            .append("time_ending", "0")
        if (r.repairStatus == REPAIR_DONE) {
            doc["date_ending"] = now.format(DF)
            doc["time_ending"] = now.format(TF)
            doc["receipt_status"] = INACTIVE
        }
        if (sourceOrderId != null) doc["source_order_id"] = sourceOrderId
        repairs.insertOne(doc)
        return doc.toRepairDto()
    }

    fun getRepair(repairId: Int): RepairDto? =
        repairs.find(Filters.eq("repair_id", repairId)).first()?.toRepairDto()

    fun listRepairs(
        receiptStatus: String?, repairStatus: String?, worker: String?, q: String?,
        limit: Int, skip: Int,
    ): Pair<List<RepairDto>, Long> {
        val filter = repairFilter(receiptStatus, repairStatus, worker, q)
        val items = repairs.find(filter)
            .sort(Sorts.descending("repair_id")).skip(skip).limit(limit)
            .map { it.toRepairDto() }.toList()
        return items to repairs.countDocuments(filter)
    }

    private fun repairFilter(
        receiptStatus: String?, repairStatus: String?, worker: String?, q: String?,
    ): org.bson.conversions.Bson {
        val parts = ArrayList<org.bson.conversions.Bson>()
        if (!receiptStatus.isNullOrBlank()) parts.add(Filters.eq("receipt_status", receiptStatus))
        if (!repairStatus.isNullOrBlank()) parts.add(Filters.eq("repair_status", repairStatus))
        if (!worker.isNullOrBlank()) parts.add(Filters.eq("worker", worker))
        if (!q.isNullOrBlank()) {
            val rx = searchRegex(q)
            val or = mutableListOf<org.bson.conversions.Bson>(
                Filters.regex("model_name", rx),
                Filters.regex("repair_description", rx),
                Filters.regex("client_name", rx),
                Filters.regex("client_phone_number", rx),
            )
            q.trim().toIntOrNull()?.let { or.add(Filters.eq("repair_id", it)) }
            parts.add(Filters.or(or))
        }
        return if (parts.isEmpty()) Filters.empty() else Filters.and(parts)
    }

    /**
     * Оновлення полів ремонту + точна статусна машина бота:
     *  «Завершений» → дати завершення + receipt_status «Неактивний»;
     *  будь-який інший статус → receipt_status «Активний», дати «0».
     */
    fun updateRepair(repairId: Int, u: RepairUpdate): RepairDto? {
        val set = Document()
        u.modelName?.let { set["model_name"] = it }
        u.repairDescription?.let { set["repair_description"] = it }
        u.clientName?.let { set["client_name"] = it }
        u.clientPhoneNumber?.let { set["client_phone_number"] = it }
        u.worker?.let { set["worker"] = it }
        u.priceWork?.let { set["price_work"] = it }
        u.finalPrice?.let { set["final_price"] = it }
        u.repairPeriod?.let { set["repair_period"] = it }
        u.repairStatus?.let { st ->
            set["repair_status"] = st
            val now = java.time.LocalDateTime.now()
            if (st == REPAIR_DONE) {
                set["date_ending"] = now.format(DF)
                set["time_ending"] = now.format(TF)
                set["receipt_status"] = INACTIVE
            } else {
                set["receipt_status"] = ACTIVE
                set["date_ending"] = "0"
                set["time_ending"] = "0"
            }
        }
        if (set.isEmpty()) return getRepair(repairId)
        val updated = repairs.findOneAndUpdate(
            Filters.eq("repair_id", repairId),
            Document("\$set", set),
            FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER),
        )
        return updated?.toRepairDto()
    }

    /** Скасування — так само, як у бота: лише receipt_status, статус ремонту не чіпаємо. */
    fun cancelRepair(repairId: Int): RepairDto? =
        repairs.findOneAndUpdate(
            Filters.eq("repair_id", repairId),
            Document("\$set", Document("receipt_status", CANCELLED)),
            FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER),
        )?.toRepairDto()

    fun distinctWorkers(): List<String> =
        repairs.distinct("worker", String::class.java).filter { it.isNotBlank() }.sorted()

    // ---------- замовлення ----------

    fun createOrder(o: OrderRequest): OrderDto {
        val now = java.time.LocalDateTime.now()
        val doc = Document("order_id", nextId(orders, "order_id"))
            .append("order_type", o.orderType)
            .append("order_name", o.orderName.ifBlank { "—" })
            .append("order_description", o.orderDescription)
            .append("order_status", o.orderStatus)
            .append("receipt_status", ACTIVE)
            .append("date_creation", now.format(DF))
            .append("time_creation", now.format(TF))
            .append("date_ending", "0")
            .append("time_ending", "0")
        if (o.orderType == "client") {
            doc["client_name"] = o.clientName ?: "—"
            doc["client_phone"] = o.clientPhone ?: ""
            doc["estimated_price"] = (o.estimatedPrice ?: "").trim()
            doc["final_price"] = o.finalPrice ?: 0.0
        }
        if (o.orderStatus == ORDER_DONE) {
            doc["date_ending"] = now.format(DF)
            doc["time_ending"] = now.format(TF)
            doc["receipt_status"] = INACTIVE
        }
        orders.insertOne(doc)
        return doc.toOrderDto()
    }

    fun getOrder(orderId: Int): OrderDto? =
        orders.find(Filters.eq("order_id", orderId)).first()?.toOrderDto()

    fun listOrders(
        receiptStatus: String?, orderStatus: String?, orderType: String?, q: String?,
        limit: Int, skip: Int,
    ): Pair<List<OrderDto>, Long> {
        val parts = ArrayList<org.bson.conversions.Bson>()
        if (!receiptStatus.isNullOrBlank()) parts.add(Filters.eq("receipt_status", receiptStatus))
        if (!orderStatus.isNullOrBlank()) parts.add(Filters.eq("order_status", orderStatus))
        if (!orderType.isNullOrBlank()) parts.add(Filters.eq("order_type", orderType))
        if (!q.isNullOrBlank()) {
            val rx = searchRegex(q)
            val or = mutableListOf<org.bson.conversions.Bson>(
                Filters.regex("order_name", rx),
                Filters.regex("order_description", rx),
            )
            q.trim().toIntOrNull()?.let { or.add(Filters.eq("order_id", it)) }
            or.add(Filters.regex("client_name", rx))
            or.add(Filters.regex("client_phone", rx))
            parts.add(Filters.or(or))
        }
        val filter = if (parts.isEmpty()) Filters.empty() else Filters.and(parts)
        val items = orders.find(filter)
            .sort(Sorts.descending("order_id")).skip(skip).limit(limit)
            .map { it.toOrderDto() }.toList()
        return items to orders.countDocuments(filter)
    }

    fun updateOrder(orderId: Int, u: OrderUpdate): OrderDto? {
        val set = Document()
        u.orderName?.let { set["order_name"] = it }
        u.orderDescription?.let { set["order_description"] = it }
        u.clientName?.let { set["client_name"] = it }
        u.clientPhone?.let { set["client_phone"] = it }
        u.estimatedPrice?.let { set["estimated_price"] = it.trim() }
        u.finalPrice?.let { set["final_price"] = it }
        u.orderStatus?.let { st ->
            set["order_status"] = st
            val now = java.time.LocalDateTime.now()
            if (st == ORDER_DONE) {
                set["date_ending"] = now.format(DF)
                set["time_ending"] = now.format(TF)
                set["receipt_status"] = INACTIVE
            } else {
                set["receipt_status"] = ACTIVE
                set["date_ending"] = "0"
                set["time_ending"] = "0"
            }
        }
        if (set.isEmpty()) return getOrder(orderId)
        val updated = orders.findOneAndUpdate(
            Filters.eq("order_id", orderId),
            Document("\$set", set),
            FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER),
        )
        return updated?.toOrderDto()
    }

    fun cancelOrder(orderId: Int): OrderDto? =
        orders.findOneAndUpdate(
            Filters.eq("order_id", orderId),
            Document("\$set", Document("receipt_status", CANCELLED)),
            FindOneAndUpdateOptions().returnDocument(ReturnDocument.AFTER),
        )?.toOrderDto()

    /**
     * Конвертація замовлення в талон на ремонт — точна логіка бота:
     * створюємо ремонт (клієнт із замовлення, статус «На узгодженні»),
     * пишемо source_order_id у ремонт і converted_repair_id у замовлення,
     * замовлення закривається (order_status «Завершено» → дати + «Неактивний»).
     */
    fun convertOrder(orderId: Int, c: ConvertRequest): Pair<RepairDto, OrderDto>? {
        val order = getOrder(orderId) ?: return null
        val repair = createRepair(
            RepairRequest(
                modelName = c.modelName ?: order.orderName,
                repairDescription = c.repairDescription ?: order.orderDescription,
                clientName = order.clientName ?: "—",
                clientPhoneNumber = order.clientPhone ?: "",
                repairStatus = "На узгодженні",
                worker = c.worker,
                priceWork = (c.priceWork ?: order.estimatedPrice ?: "0").trim(),
                finalPrice = c.finalPrice ?: order.finalPrice ?: 0.0,
            ),
            sourceOrderId = order.orderId,
        )
        val closed = updateOrder(
            orderId,
            OrderUpdate(orderStatus = ORDER_DONE, finalPrice = c.finalPrice ?: order.finalPrice),
        ) ?: order
        orders.updateOne(
            Filters.eq("order_id", orderId),
            Document("\$set", Document("converted_repair_id", repair.repairId)),
        )
        return repair to closed.copy(convertedRepairId = repair.repairId)
    }

    // ---------- гарантійні ----------

    fun createWarranty(w: WarrantyRequest): WarrantyDto {
        val now = java.time.LocalDateTime.now()
        val saleDate = now.format(DF)
        val doc = Document("warranty_id", nextId(warranties, "warranty_id"))
            .append("product", w.product)
            .append("model", w.model)
            .append("sale_date", saleDate)
            .append("warranty_months", w.warrantyMonths)
            .append("warranty_until", LocalDate.now().plusMonths(w.warrantyMonths.toLong()).format(DF))
            .append("serial_number", w.serialNumber)
            .append("client_phone", w.clientPhone)
            .append("date_creation", saleDate)
            .append("time_creation", now.format(TF))
        warranties.insertOne(doc)
        return doc.toWarrantyDto()
    }

    fun listWarranties(q: String?, limit: Int, skip: Int): Pair<List<WarrantyDto>, Long> {
        var filter: org.bson.conversions.Bson = Filters.empty()
        if (!q.isNullOrBlank()) {
            val rx = searchRegex(q)
            val or = mutableListOf<org.bson.conversions.Bson>(
                Filters.regex("serial_number", rx),
                Filters.regex("client_phone", rx),
                Filters.regex("product", rx),
                Filters.regex("model", rx),
            )
            q.trim().toIntOrNull()?.let { or.add(Filters.eq("warranty_id", it)) }
            filter = Filters.or(or)
        }
        val items = warranties.find(filter)
            .sort(Sorts.descending("warranty_id")).skip(skip).limit(limit)
            .map { it.toWarrantyDto() }.toList()
        return items to warranties.countDocuments(filter)
    }

    // ==================== ВЛАСНІ КОЛЕКЦІЇ CRM (не формат бота) ====================
    // Клієнти, інвентаризація, заробіток, команда, ящик запчастин — дані застосунку
    // LionStore (база MONGO_DB). Формат полів задає застосунок (camelCase JSON),
    // сервер зберігає документи як є, без схеми.

    private val clientsColl: MongoCollection<Document> get() = db.getCollection("clients")

    /** Заміна всього вмісту колекції списком JSON-обʼєктів (snapshot-синк з додатку). */
    fun replaceAll(colName: String, elements: List<JsonObject>): Int {
        val col = db.getCollection(colName)
        col.deleteMany(Filters.empty())
        if (elements.isNotEmpty()) col.insertMany(elements.map { Document.parse(it.toString()) })
        return elements.size
    }

    /** Увесь вміст колекції як JSON-обʼєкти (без _id). */
    fun readAll(colName: String): List<JsonObject> =
        db.getCollection(colName).find()
            .projection(Projections.excludeId())
            .map { Json.parseToJsonElement(it.toJson()) as JsonObject }
            .toList()

    fun countIn(colName: String): Long = db.getCollection(colName).countDocuments()

    /**
     * По-записний синк (delta): заміна одного документа за ключем або вставка,
     * без перезапису всієї колекції — одночасна робота з двох пристроїв
     * не затирає чужі записи (конфлікт лише на тому самому записі — останній виграє).
     */
    fun upsertDocs(colName: String, match: String, docs: List<JsonObject>): Int {
        val col = db.getCollection(colName)
        docs.forEach { d ->
            val v = (d[match] as? JsonPrimitive)?.let { jsonValue(it) } ?: return@forEach
            col.replaceOne(Filters.eq(match, v), Document.parse(d.toString()), ReplaceOptions().upsert(true))
        }
        return docs.size
    }

    fun insertDocs(colName: String, docs: List<JsonObject>): Int {
        if (docs.isEmpty()) return 0
        db.getCollection(colName).insertMany(docs.map { Document.parse(it.toString()) })
        return docs.size
    }

    fun deleteDocs(colName: String, field: String, values: List<Any>): Int =
        if (values.isEmpty()) 0
        else db.getCollection(colName).deleteMany(Filters.`in`(field, values)).deletedCount.toInt()

    /** Мета-документ колекції (лічильники id тощо) — одна (:key_meta) записина. */
    fun putMeta(key: String, meta: JsonObject) {
        db.getCollection("${key}_meta").replaceOne(
            Filters.empty(),
            Document.parse(meta.toString()),
            ReplaceOptions().upsert(true),
        )
    }

    fun getMeta(key: String): JsonObject {
        val doc = db.getCollection("${key}_meta").find()
            .projection(Projections.excludeId())
            .first() ?: return JsonObject(emptyMap())
        return Json.parseToJsonElement(doc.toJson()) as? JsonObject ?: JsonObject(emptyMap())
    }

    // ---------- клієнти (агрегація з талонів + замовлень, дія — POST /clients/sync) ----------

    /** Телефон → ключ обʼєднання: лише цифри; без телефону — «ім:» + нижній регістр імені. */
    private fun clientKey(phone: String, name: String): String =
        phone.filter { it.isDigit() }.ifBlank { "ім:${name.trim().lowercase()}" }

    private fun botDateEpoch(date: String): Long = runCatching {
        LocalDate.parse(date, DF).toEpochDay()
    }.getOrDefault(0L)

    /**
     * Перебудова колекції clients з repair_tickets + order_tickets (без «Скасованих»).
     * Повертає кількість клієнтів. Ідемпотентна — повна заміна.
     */
    fun syncClients(): Int {
        class Agg {
            var name = ""
            var phone = ""
            var lastEpoch = 0L
            var lastDate = ""
            var lastTime = ""
            val ticketNums = mutableListOf<Int>()
            val orderNums = mutableListOf<Int>()
        }
        val map = LinkedHashMap<String, Agg>()

        fun add(name: String, phone: String, num: Int, isTicket: Boolean, date: String, time: String) {
            val key = clientKey(phone, name)
            if (key == "ім:" || key.isBlank()) return
            val a = map.getOrPut(key) { Agg() }
            val epoch = botDateEpoch(date)
            if (a.name.isBlank() || epoch >= a.lastEpoch) {
                a.name = name.ifBlank { a.name }
                if (phone.isNotBlank()) a.phone = phone
            }
            if (epoch >= a.lastEpoch) {
                a.lastEpoch = epoch
                a.lastDate = date
                a.lastTime = time
            }
            if (isTicket) a.ticketNums.add(num) else a.orderNums.add(num)
        }

        repairs.find(Filters.ne("receipt_status", CANCELLED))
            .sort(Sorts.ascending("repair_id"))
            .forEach { d ->
                add(d.strOr("client_name"), d.strOr("client_phone_number"), d.intOr("repair_id"), true,
                    d.strOr("date_creation"), d.strOr("time_creation"))
            }
        orders.find(Filters.ne("receipt_status", CANCELLED))
            .sort(Sorts.ascending("order_id"))
            .forEach { d ->
                add(d.strOrNull("client_name") ?: "", d.strOrNull("client_phone") ?: "", d.intOr("order_id"), false,
                    d.strOr("date_creation"), d.strOr("time_creation"))
            }

        val docs = map.map { (key, a) ->
            Document("client_key", key)
                .append("name", a.name)
                .append("phone", a.phone)
                .append("ticket_count", a.ticketNums.size)
                .append("order_count", a.orderNums.size)
                .append("ticket_nums", a.ticketNums)
                .append("order_nums", a.orderNums)
                .append("last_date", a.lastDate)
                .append("last_time", a.lastTime)
                .append("last_epoch_day", a.lastEpoch)
        }
        clientsColl.deleteMany(Filters.empty())
        if (docs.isNotEmpty()) clientsColl.insertMany(docs)
        return docs.size
    }

    fun listClients(): List<Document> =
        clientsColl.find()
            .projection(Projections.excludeId())
            .sort(Sorts.descending("last_epoch_day"))
            .toList()
}
