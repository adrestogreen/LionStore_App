package lionstore.app.project

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO у ФОРМАТІ БОТА lionstore_v5 (ТЗ 2.3): імена полів 1:1 як у колекціях MongoDB
 * (snake_case), статуси — ті самі рядки. Додаток мапить їх у свої моделі UI.
 */

@Serializable
data class RepairDto(
    @SerialName("mongo_id") val mongoId: String,
    @SerialName("repair_id") val repairId: Int,
    @SerialName("date_creation") val dateCreation: String,
    @SerialName("time_creation") val timeCreation: String,
    @SerialName("model_name") val modelName: String,
    @SerialName("repair_description") val repairDescription: String,
    @SerialName("client_name") val clientName: String,
    @SerialName("client_phone_number") val clientPhoneNumber: String,
    @SerialName("receipt_status") val receiptStatus: String,
    @SerialName("repair_status") val repairStatus: String,
    @SerialName("worker") val worker: String,
    @SerialName("price_work") val priceWork: String,
    @SerialName("final_price") val finalPrice: Double,
    @SerialName("repair_period") val repairPeriod: String,
    @SerialName("date_ending") val dateEnding: String,
    @SerialName("time_ending") val timeEnding: String,
    @SerialName("source_order_id") val sourceOrderId: Int? = null,
)

@Serializable
data class OrderDto(
    @SerialName("mongo_id") val mongoId: String,
    @SerialName("order_id") val orderId: Int,
    @SerialName("order_type") val orderType: String,
    @SerialName("order_name") val orderName: String,
    @SerialName("order_description") val orderDescription: String,
    @SerialName("order_status") val orderStatus: String,
    @SerialName("receipt_status") val receiptStatus: String,
    @SerialName("date_creation") val dateCreation: String,
    @SerialName("time_creation") val timeCreation: String,
    @SerialName("date_ending") val dateEnding: String,
    @SerialName("time_ending") val timeEnding: String,
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone") val clientPhone: String? = null,
    @SerialName("estimated_price") val estimatedPrice: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
    @SerialName("converted_repair_id") val convertedRepairId: Int? = null,
)

@Serializable
data class WarrantyDto(
    @SerialName("mongo_id") val mongoId: String,
    @SerialName("warranty_id") val warrantyId: Int,
    @SerialName("product") val product: String,
    @SerialName("model") val model: String,
    @SerialName("sale_date") val saleDate: String,
    @SerialName("warranty_months") val warrantyMonths: Int,
    @SerialName("warranty_until") val warrantyUntil: String,
    @SerialName("serial_number") val serialNumber: String,
    @SerialName("client_phone") val clientPhone: String,
    @SerialName("date_creation") val dateCreation: String,
    @SerialName("time_creation") val timeCreation: String,
)

// ---------- запити ----------

@Serializable
data class RepairRequest(
    @SerialName("model_name") val modelName: String = "",
    @SerialName("repair_description") val repairDescription: String = "",
    @SerialName("client_name") val clientName: String = "",
    @SerialName("client_phone_number") val clientPhoneNumber: String = "",
    @SerialName("repair_status") val repairStatus: String = "На узгодженні",
    @SerialName("worker") val worker: String = "",
    @SerialName("price_work") val priceWork: String = "",
    @SerialName("final_price") val finalPrice: Double = 0.0,
)

@Serializable
data class RepairUpdate(
    @SerialName("model_name") val modelName: String? = null,
    @SerialName("repair_description") val repairDescription: String? = null,
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone_number") val clientPhoneNumber: String? = null,
    @SerialName("repair_status") val repairStatus: String? = null,
    @SerialName("worker") val worker: String? = null,
    @SerialName("price_work") val priceWork: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
    @SerialName("repair_period") val repairPeriod: String? = null,
)

@Serializable
data class OrderRequest(
    @SerialName("order_type") val orderType: String = "client",
    @SerialName("order_name") val orderName: String = "",
    @SerialName("order_description") val orderDescription: String = "",
    @SerialName("order_status") val orderStatus: String = "Нове замовлення",
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone") val clientPhone: String? = null,
    @SerialName("estimated_price") val estimatedPrice: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
)

@Serializable
data class OrderUpdate(
    @SerialName("order_name") val orderName: String? = null,
    @SerialName("order_description") val orderDescription: String? = null,
    @SerialName("order_status") val orderStatus: String? = null,
    @SerialName("client_name") val clientName: String? = null,
    @SerialName("client_phone") val clientPhone: String? = null,
    @SerialName("estimated_price") val estimatedPrice: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
)

@Serializable
data class ConvertRequest(
    @SerialName("model_name") val modelName: String? = null,
    @SerialName("repair_description") val repairDescription: String? = null,
    @SerialName("worker") val worker: String = "",
    @SerialName("price_work") val priceWork: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
)

@Serializable
data class WarrantyRequest(
    @SerialName("product") val product: String,
    @SerialName("model") val model: String,
    @SerialName("warranty_months") val warrantyMonths: Int,
    @SerialName("serial_number") val serialNumber: String = "",
    @SerialName("client_phone") val clientPhone: String = "",
)
