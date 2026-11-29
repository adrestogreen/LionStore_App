package lionstore.app.project.afm

import kotlinx.serialization.Serializable

// ---------- моделі AFM (дані з сайту afm.com.ua, див. docs/afm-reverse-api-spec.md) ----------

/** Категорія прайса; ієрархія через parentId (корінь → розділ → бренд). */
@Serializable
data class AfmCategory(val id: String, val name: String, val parentId: String? = null)

/** Позиція прайса: код SKU AFM, ціна в гривнях, наявність. */
@Serializable
data class AfmProduct(
    val code: String,
    val name: String,
    val priceUah: Double,
    val categoryId: String = "",
    val available: Boolean = true,
)

/** Повний прайс (YML/XML), кешується у файлі; оновлюється не частіше ніж раз на годину (ТЗ 6.5). */
@Serializable
data class AfmPriceCatalog(
    val generated: String,           // дата генерації прайса AFM («2026-11-18 16:13»)
    val fetchedStamp: String,        // коли ми його завантажили
    val etag: String? = null,
    val lastModified: String? = null,
    val categories: List<AfmCategory> = emptyList(),
    val products: List<AfmProduct> = emptyList(),
) {
    private val catById: Map<String, AfmCategory> by lazy { categories.associateBy { it.id } }

    // кеш ланцюгів: без нього фільтр по категорії на великому прайсі (десятки тисяч позицій)
    // обходить ієрархію для кожного товару — саме це фризило пошук
    private val chainById: Map<String, List<AfmCategory>> by lazy {
        categories.associate { it.id to buildChain(it.id) }
    }
    private val chainIdsById: Map<String, Set<String>> by lazy {
        chainById.mapValues { (_, chain) -> chain.map { c -> c.id }.toSet() }
    }

    private fun buildChain(catId: String): List<AfmCategory> {
        val chain = ArrayList<AfmCategory>(3)
        var cur = catById[catId]
        var guard = 0
        while (cur != null && guard++ < 6) {
            chain.add(cur)
            cur = cur.parentId?.let { catById[it] }
        }
        return chain.asReversed()
    }

    /** Ланцюг категорій від кореня до категорії позиції. */
    fun chainOf(catId: String): List<AfmCategory> = chainById[catId] ?: buildChain(catId)

    /** Чи лежить категорія товару (або її предок) в гілці [catId]. */
    fun inCategory(catId: String, productCatId: String): Boolean =
        chainIdsById[productCatId]?.contains(catId) == true

    fun rootOf(catId: String): AfmCategory? = chainOf(catId).firstOrNull()

    /** «Запчастини → Дисплеї → Apple» */
    fun categoryPath(catId: String): String = chainOf(catId).joinToString(" → ") { it.name }
}

@Serializable
data class AfmCartItem(
    val code: String,
    val name: String,
    val quantity: Int,
    val priceUah: Double = 0.0,
    val priceUsd: Double? = null,
)

@Serializable
data class AfmOrderItem(
    val code: String,
    val name: String,
    val quantity: Int,
    val priceUah: Double = 0.0,
    val priceUsd: Double? = null,
)

@Serializable
data class AfmOrderSummary(
    val hash: String,
    val num: String = "",
    val date: String = "",
    val sumUah: Double? = null,
    val sumUsd: Double? = null,
)

@Serializable
data class AfmOrder(
    val hash: String,
    val num: String = "",
    val date: String = "",
    val comment: String = "",
    val sumUah: Double? = null,
    val sumUsd: Double? = null,
    val items: List<AfmOrderItem> = emptyList(),
)

/** Заголовок кабінету: курс AFM, баланс/заборгованість, кошик (кількість і сума). */
@Serializable
data class AfmSessionInfo(
    val rateUsd: Double = 0.0,
    val balanceUsd: Double? = null,
    val cartCount: Int = 0,
    val online: Int = 0,
    val cartSumUsd: Double? = null,
    val cartSumUah: Double? = null,
)

// ---------- результат виклику ----------

sealed interface AfmResult<out T> {
    data class Ok<T>(val value: T) : AfmResult<T>
    data class Err(val message: String, val authFailed: Boolean = false) : AfmResult<Nothing>
}

// ---------- класифікація запчастина vs аксесуар ----------

/** Ознаки аксесуарів/витратників у назві — fallback, коли категорія невідома. */
private val ACCESSORY_HINTS = listOf(
    "чохол", "скло", "плівка", "кабель", "провід", "шнур", "зарядн", "адаптер",
    "держател", "підставк", "наклейк", "скотч", "гвинт", "спудж", "пінцет",
    "муляж", "навушник", "стилус", "лампа", "хаб", "розгалуж", "килимок",
    "накладк", "ремешок", "браслет", "підсвітк",
)

/** Коренева категорія «Аксесуари…» — точно аксесуар. */
fun isAccessoryByRoot(rootName: String?): Boolean =
    rootName?.contains("аксесуар", ignoreCase = true) == true

/** Аксесуар за коренем категорії або за ознаками в назві (для прийому поставки). */
fun isAccessoryLike(name: String, rootName: String? = null): Boolean =
    isAccessoryByRoot(rootName) || ACCESSORY_HINTS.any { name.lowercase().contains(it) }

// ---------- форматування грошей ----------

fun usdFromUah(uah: Double, rate: Double): Double? = if (rate > 0.0) uah / rate else null

fun fmtUah(v: Double): String {
    val n = kotlin.math.round(v).toLong()
    val s = n.toString().reversed().chunked(3).joinToString(" ").reversed()
    return if (v < 0) "-$s ₴" else "$s ₴"
}

fun fmtUsd(v: Double): String {
    val rounded = kotlin.math.round(v * 100) / 100
    val whole = rounded.toLong()
    val cents = kotlin.math.round((rounded - whole) * 100).toInt().let { kotlin.math.abs(it) }
    return "$$whole.${cents.toString().padStart(2, '0')}"
}

/** «$62.40 · 2 611 ₴» (грн/долар за курсом AFM) або просто «2 611 ₴» без курсу. */
fun priceLabel(uah: Double, rate: Double): String {
    val usd = usdFromUah(uah, rate)
    return if (usd != null) "${fmtUsd(usd)} · ${fmtUah(uah)}" else fmtUah(uah)
}

/** Поріг безкоштовної доставки AFM — голосове ТЗ: кошик > $100. */
const val AFM_FREE_DELIVERY_USD = 100.0
