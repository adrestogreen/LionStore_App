package lionstore.app.project.afm

import java.io.File

actual object AfmFiles {
    private val dir: File = File(System.getProperty("user.home"), ".lionstore").apply { mkdirs() }

    actual val ready: Boolean get() = dir.isDirectory

    private fun file(name: String): File = File(dir, "afm_$name")

    actual fun read(name: String): String? = runCatching {
        val f = file(name)
        if (f.exists()) f.readText() else null
    }.getOrNull()

    actual fun write(name: String, content: String) {
        runCatching { file(name).writeText(content) }
    }

    actual fun delete(name: String) {
        runCatching { file(name).delete() }
    }
}
