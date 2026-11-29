package lionstore.app.project.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import lionstore.app.project.afm.AfmFiles
import lionstore_app.app.shared.generated.resources.Res
import lionstore_app.app.shared.generated.resources.geistmono_400
import lionstore_app.app.shared.generated.resources.geistmono_500
import lionstore_app.app.shared.generated.resources.geistmono_600
import lionstore_app.app.shared.generated.resources.geistmono_700
import lionstore_app.app.shared.generated.resources.nunito_400
import lionstore_app.app.shared.generated.resources.nunito_500
import lionstore_app.app.shared.generated.resources.nunito_600
import lionstore_app.app.shared.generated.resources.nunito_700
import lionstore_app.app.shared.generated.resources.nunito_800
import org.jetbrains.compose.resources.Font
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Кольори дизайн-системи, стиль komi-store.
 * Значення залежні від теми: [ThemeState.apply] переписує їх при зміні
 * режиму (світла/темна/AMOLED) та палітри, читання в композиції
 * реактивне — усе перекрашується на льоту.
 */
object C {
    var bg by mutableStateOf(Color(0xFF101417))
    var card by mutableStateOf(Color(0xFF1C1F24))
    var cardHigh by mutableStateOf(Color(0xFF262B31))
    var onBg by mutableStateOf(Color(0xFFE6E9EF))
    var bodyTx by mutableStateOf(Color(0xFFC9CFD6))
    var muted by mutableStateOf(Color(0xFF8A929B))
    var outline by mutableStateOf(Color(0xFF2A2F36))
    var outlineVar by mutableStateOf(Color(0xFF262B31))
    var accDark by mutableStateOf(Color(0xFF054A73))
    var accBright by mutableStateOf(Color(0xFF98CDF9))
    var onAccBright by mutableStateOf(Color(0xFF10161D))
    var accIco by mutableStateOf(Color(0xFFCDE4F5))
    var segTx by mutableStateOf(Color(0xFFBFDBF2))
    var amber by mutableStateOf(Color(0xFFF4BE48))
    var amberBg by mutableStateOf(Color(0xFF33290F))
    var green by mutableStateOf(Color(0xFF7EDC9A))
    var greenBg by mutableStateOf(Color(0xFF14301F))
    var blueBg by mutableStateOf(Color(0xFF073E5F))
    var blueTx by mutableStateOf(Color(0xFFA9D6F8))
    var neuBg by mutableStateOf(Color(0xFF262B31))
    var neuTx by mutableStateOf(Color(0xFF9AA3AD))
    var red by mutableStateOf(Color(0xFFFF8A80))
    var redBg by mutableStateOf(Color(0xFF3A1414))
    var rowIcoBg by mutableStateOf(Color(0xFF233645))
    var gesture by mutableStateOf(Color(0xFFE6E9EF))
}

// ---------- теми та палітри ----------

enum class ThemeMode(val label: String) {
    LIGHT("Світла"),
    DARK("Темна"),
    AMOLED("AMOLED"),
}

/**
 * Акцентний набір однієї палітри для одного режиму — 8 кольорів із [C],
 * що перекриваються поверх базових кольорів режиму.
 */
data class AccSet(
    val accDark: Color,
    val accBright: Color,
    val onAccBright: Color,
    val accIco: Color,
    val segTx: Color,
    val blueBg: Color,
    val blueTx: Color,
    val rowIcoBg: Color,
)

/**
 * Палітра акцентів: базовий komi-store синій + 5 альтернативних.
 * У темних режимах [accBright] — пастельна (кнопки з темним текстом),
 * у світлій — насичена (кнопки з білим текстом); у AMOLED лише
 * контейнери ([blueBg], [rowIcoBg]) темніші за DARK.
 */
enum class Palette(val label: String, val swatch: Color, val dark: AccSet, val amoled: AccSet, val light: AccSet) {
    BLUE(
        "Синій", Color(0xFF0A66A0),
        dark = AccSet(
            accDark = Color(0xFF054A73), accBright = Color(0xFF98CDF9), onAccBright = Color(0xFF10161D),
            accIco = Color(0xFFCDE4F5), segTx = Color(0xFFBFDBF2),
            blueBg = Color(0xFF073E5F), blueTx = Color(0xFFA9D6F8), rowIcoBg = Color(0xFF233645),
        ),
        amoled = AccSet(
            accDark = Color(0xFF054A73), accBright = Color(0xFF98CDF9), onAccBright = Color(0xFF10161D),
            accIco = Color(0xFFCDE4F5), segTx = Color(0xFFBFDBF2),
            blueBg = Color(0xFF06334F), blueTx = Color(0xFFA9D6F8), rowIcoBg = Color(0xFF14273A),
        ),
        light = AccSet(
            accDark = Color(0xFF054A73), accBright = Color(0xFF0A66A0), onAccBright = Color(0xFFFFFFFF),
            accIco = Color(0xFFDCEBF7), segTx = Color(0xFF2A5E82),
            blueBg = Color(0xFFDAEEFB), blueTx = Color(0xFF0B5390), rowIcoBg = Color(0xFFDBE9F4),
        ),
    ),
    RED(
        "Гранатовий", Color(0xFFC24141),
        dark = AccSet(
            accDark = Color(0xFF6E2014), accBright = Color(0xFFFF9B8B), onAccBright = Color(0xFF200A06),
            accIco = Color(0xFFF8D0C8), segTx = Color(0xFFF6C1B6),
            blueBg = Color(0xFF521B10), blueTx = Color(0xFFFFB2A3), rowIcoBg = Color(0xFF3E1E18),
        ),
        amoled = AccSet(
            accDark = Color(0xFF6E2014), accBright = Color(0xFFFF9B8B), onAccBright = Color(0xFF200A06),
            accIco = Color(0xFFF8D0C8), segTx = Color(0xFFF6C1B6),
            blueBg = Color(0xFF3D130B), blueTx = Color(0xFFFFB2A3), rowIcoBg = Color(0xFF2A1510),
        ),
        light = AccSet(
            accDark = Color(0xFF8C2B1C), accBright = Color(0xFFC24141), onAccBright = Color(0xFFFFFFFF),
            accIco = Color(0xFFFADBD6), segTx = Color(0xFF963729),
            blueBg = Color(0xFFFBE3DF), blueTx = Color(0xFFA33526), rowIcoBg = Color(0xFFF6DCD7),
        ),
    ),
    PURPLE(
        "Фіолетовий", Color(0xFF7C4DE8),
        dark = AccSet(
            accDark = Color(0xFF4E2D8E), accBright = Color(0xFFBFA8F8), onAccBright = Color(0xFF150A2E),
            accIco = Color(0xFFD9CDF8), segTx = Color(0xFFCBBBF4),
            blueBg = Color(0xFF3A2373), blueTx = Color(0xFFC9B6F7), rowIcoBg = Color(0xFF2C2144),
        ),
        amoled = AccSet(
            accDark = Color(0xFF4E2D8E), accBright = Color(0xFFBFA8F8), onAccBright = Color(0xFF150A2E),
            accIco = Color(0xFFD9CDF8), segTx = Color(0xFFCBBBF4),
            blueBg = Color(0xFF2B1A56), blueTx = Color(0xFFC9B6F7), rowIcoBg = Color(0xFF1F1834),
        ),
        light = AccSet(
            accDark = Color(0xFF5B3AA6), accBright = Color(0xFF7C4DE8), onAccBright = Color(0xFFFFFFFF),
            accIco = Color(0xFFE7DEFA), segTx = Color(0xFF5C3D96),
            blueBg = Color(0xFFEAE2FB), blueTx = Color(0xFF5E3CA8), rowIcoBg = Color(0xFFE4DBF8),
        ),
    ),
    GREEN(
        "Зелений", Color(0xFF1B7A52),
        dark = AccSet(
            accDark = Color(0xFF0E5138), accBright = Color(0xFF8FE0B8), onAccBright = Color(0xFF0A2415),
            accIco = Color(0xFFC8EDD8), segTx = Color(0xFFB7E7CB),
            blueBg = Color(0xFF0C4630), blueTx = Color(0xFFA4E3C0), rowIcoBg = Color(0xFF15382A),
        ),
        amoled = AccSet(
            accDark = Color(0xFF0E5138), accBright = Color(0xFF8FE0B8), onAccBright = Color(0xFF0A2415),
            accIco = Color(0xFFC8EDD8), segTx = Color(0xFFB7E7CB),
            blueBg = Color(0xFF083122), blueTx = Color(0xFFA4E3C0), rowIcoBg = Color(0xFF0F2A20),
        ),
        light = AccSet(
            accDark = Color(0xFF0F5F41), accBright = Color(0xFF1B7A52), onAccBright = Color(0xFFFFFFFF),
            accIco = Color(0xFFD8F1E3), segTx = Color(0xFF27624A),
            blueBg = Color(0xFFDBF2E6), blueTx = Color(0xFF16603F), rowIcoBg = Color(0xFFD5EDDF),
        ),
    ),
    AMBER(
        "Бурштиновий", Color(0xFFB26B02),
        dark = AccSet(
            accDark = Color(0xFF7A4A08), accBright = Color(0xFFF7C566), onAccBright = Color(0xFF221202),
            accIco = Color(0xFFFBE2BC), segTx = Color(0xFFF6D9A8),
            blueBg = Color(0xFF5E3A0A), blueTx = Color(0xFFF8CE8B), rowIcoBg = Color(0xFF3A2B12),
        ),
        amoled = AccSet(
            accDark = Color(0xFF7A4A08), accBright = Color(0xFFF7C566), onAccBright = Color(0xFF221202),
            accIco = Color(0xFFFBE2BC), segTx = Color(0xFFF6D9A8),
            blueBg = Color(0xFF422906), blueTx = Color(0xFFF8CE8B), rowIcoBg = Color(0xFF261B0C),
        ),
        light = AccSet(
            accDark = Color(0xFF8A5A0B), accBright = Color(0xFFB26B02), onAccBright = Color(0xFFFFFFFF),
            accIco = Color(0xFFFDEBC8), segTx = Color(0xFF7D5210),
            blueBg = Color(0xFFFBEBCB), blueTx = Color(0xFF8A5C0C), rowIcoBg = Color(0xFFF9E5BD),
        ),
    ),
    SLATE(
        "Графіт", Color(0xFF556579),
        dark = AccSet(
            accDark = Color(0xFF2E3A47), accBright = Color(0xFFB9C6D6), onAccBright = Color(0xFF121820),
            accIco = Color(0xFFD5DEE8), segTx = Color(0xFFC3CFDB),
            blueBg = Color(0xFF25313D), blueTx = Color(0xFFB4C3D3), rowIcoBg = Color(0xFF1F2A33),
        ),
        amoled = AccSet(
            accDark = Color(0xFF2E3A47), accBright = Color(0xFFB9C6D6), onAccBright = Color(0xFF121820),
            accIco = Color(0xFFD5DEE8), segTx = Color(0xFFC3CFDB),
            blueBg = Color(0xFF182027), blueTx = Color(0xFFB4C3D3), rowIcoBg = Color(0xFF121A21),
        ),
        light = AccSet(
            accDark = Color(0xFF3D4C5E), accBright = Color(0xFF556579), onAccBright = Color(0xFFFFFFFF),
            accIco = Color(0xFFE2E8EF), segTx = Color(0xFF44566B),
            blueBg = Color(0xFFE4EAF0), blueTx = Color(0xFF44566B), rowIcoBg = Color(0xFFDFE6ED),
        ),
    ),
}

/** Режим теми й палітра з збереженням між запусками (theme.json). */
object ThemeState {
    private val json = Json { ignoreUnknownKeys = true }

    var mode by mutableStateOf(ThemeMode.DARK)
        private set
    var palette by mutableStateOf(Palette.BLUE)
        private set

    private var initialized = false

    @Serializable
    private data class ThemeFile(val mode: String = "DARK", val palette: String = "BLUE")

    /** Ідемпотентна ініціалізація: відновлює збережену тему й палітру. */
    fun init() {
        if (initialized) return
        initialized = true
        val saved = AfmFiles.read("theme.json")?.let {
            runCatching { json.decodeFromString<ThemeFile>(it) }.getOrNull()
        }
        if (saved != null) {
            runCatching { ThemeMode.valueOf(saved.mode) }.getOrNull()?.let { mode = it }
            runCatching { Palette.valueOf(saved.palette) }.getOrNull()?.let { palette = it }
        }
        apply()
    }

    fun setThemeMode(m: ThemeMode) {
        mode = m
        apply()
        persist()
    }

    fun setThemePalette(p: Palette) {
        palette = p
        apply()
        persist()
    }

    private fun persist() {
        AfmFiles.write("theme.json", runCatching { json.encodeToString(ThemeFile(mode.name, palette.name)) }.getOrDefault(""))
    }

    /** Переписує палітру [C]: базові кольори режиму + акценти обраної палітри. */
    fun apply() {
        when (mode) {
            ThemeMode.DARK -> {
                C.bg = Color(0xFF101417); C.card = Color(0xFF1C1F24); C.cardHigh = Color(0xFF262B31)
                C.onBg = Color(0xFFE6E9EF); C.bodyTx = Color(0xFFC9CFD6); C.muted = Color(0xFF8A929B)
                C.outline = Color(0xFF2A2F36); C.outlineVar = Color(0xFF262B31)
                C.amber = Color(0xFFF4BE48); C.amberBg = Color(0xFF33290F)
                C.green = Color(0xFF7EDC9A); C.greenBg = Color(0xFF14301F)
                C.neuBg = Color(0xFF262B31); C.neuTx = Color(0xFF9AA3AD)
                C.red = Color(0xFFFF8A80); C.redBg = Color(0xFF3A1414)
                C.gesture = Color(0xFFE6E9EF)
            }
            ThemeMode.AMOLED -> {
                C.bg = Color(0xFF000000); C.card = Color(0xFF0D1013); C.cardHigh = Color(0xFF171C21)
                C.onBg = Color(0xFFE6E9EF); C.bodyTx = Color(0xFFC9CFD6); C.muted = Color(0xFF8A929B)
                C.outline = Color(0xFF20262C); C.outlineVar = Color(0xFF171C21)
                C.amber = Color(0xFFF4BE48); C.amberBg = Color(0xFF2B2109)
                C.green = Color(0xFF7EDC9A); C.greenBg = Color(0xFF0F2A19)
                C.neuBg = Color(0xFF171C21); C.neuTx = Color(0xFF9AA3AD)
                C.red = Color(0xFFFF8A80); C.redBg = Color(0xFF331010)
                C.gesture = Color(0xFFE6E9EF)
            }
            ThemeMode.LIGHT -> {
                C.bg = Color(0xFFF2F5F8); C.card = Color(0xFFFFFFFF); C.cardHigh = Color(0xFFE9EEF3)
                C.onBg = Color(0xFF141C24); C.bodyTx = Color(0xFF37434F); C.muted = Color(0xFF74818E)
                C.outline = Color(0xFFDDE4EB); C.outlineVar = Color(0xFFE9EEF3)
                C.amber = Color(0xFF9A6A00); C.amberBg = Color(0xFFFFF2D2)
                C.green = Color(0xFF187740); C.greenBg = Color(0xFFDFF4E6)
                C.neuBg = Color(0xFFE7ECF1); C.neuTx = Color(0xFF5A6570)
                C.red = Color(0xFFC43B32); C.redBg = Color(0xFFFFE3E0)
                C.gesture = Color(0xFF141C24)
            }
        }
        val a = when (mode) {
            ThemeMode.LIGHT -> palette.light
            ThemeMode.AMOLED -> palette.amoled
            else -> palette.dark
        }
        C.accDark = a.accDark; C.accBright = a.accBright; C.onAccBright = a.onAccBright
        C.accIco = a.accIco; C.segTx = a.segTx
        C.blueBg = a.blueBg; C.blueTx = a.blueTx
        C.rowIcoBg = a.rowIcoBg
    }
}

@Composable
fun monoFamily(): FontFamily = FontFamily(
    Font(Res.font.geistmono_400, FontWeight.Normal),
    Font(Res.font.geistmono_500, FontWeight.Medium),
    Font(Res.font.geistmono_600, FontWeight.SemiBold),
    Font(Res.font.geistmono_700, FontWeight.Bold),
)

@Composable
fun nunitoFamily(): FontFamily = FontFamily(
    Font(Res.font.nunito_400, FontWeight.Normal),
    Font(Res.font.nunito_500, FontWeight.Medium),
    Font(Res.font.nunito_600, FontWeight.SemiBold),
    Font(Res.font.nunito_700, FontWeight.Bold),
    Font(Res.font.nunito_800, FontWeight.ExtraBold),
)

private val DarkColors = darkColorScheme(
    primary = C.accBright,
    onPrimary = C.onAccBright,
    secondary = C.accDark,
    onSecondary = C.accIco,
    tertiary = C.amber,
    background = C.bg,
    onBackground = C.onBg,
    surface = C.card,
    onSurface = C.onBg,
    surfaceVariant = C.cardHigh,
    onSurfaceVariant = C.bodyTx,
    outline = C.outline,
    outlineVariant = C.outlineVar,
    error = C.red,
)

private val LightColors = lightColorScheme(
    primary = C.accBright,
    onPrimary = C.onAccBright,
    secondary = C.accDark,
    onSecondary = C.accIco,
    tertiary = C.amber,
    background = C.bg,
    onBackground = C.onBg,
    surface = C.card,
    onSurface = C.onBg,
    surfaceVariant = C.cardHigh,
    onSurfaceVariant = C.bodyTx,
    outline = C.outline,
    outlineVariant = C.outlineVar,
    error = C.red,
)

@Composable
fun LionStoreTheme(content: @Composable () -> Unit) {
    ThemeState.init()
    MaterialTheme(
        colorScheme = if (ThemeState.mode == ThemeMode.LIGHT) LightColors else DarkColors,
        content = content,
    )
}
