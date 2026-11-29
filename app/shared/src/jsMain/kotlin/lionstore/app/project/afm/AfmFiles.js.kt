package lionstore.app.project.afm

import kotlinx.browser.window

actual object AfmFiles {
    actual val ready: Boolean get() = true

    actual fun read(name: String): String? = runCatching {
        window.localStorage.getItem("afm_$name")
    }.getOrNull()

    actual fun write(name: String, content: String) {
        runCatching { window.localStorage.setItem("afm_$name", content) }
    }

    actual fun delete(name: String) {
        runCatching { window.localStorage.removeItem("afm_$name") }
    }
}
