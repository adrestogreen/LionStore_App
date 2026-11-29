package lionstore.app.project.afm

import java.io.File

actual object AfmFiles {
    actual val ready: Boolean get() = AfmAndroid.dir != null

    private fun file(name: String): File = File(AfmAndroid.dir ?: "", "afm_$name")

    actual fun read(name: String): String? = runCatching {
        val f = file(name)
        if (f.exists()) f.readText() else null
    }.getOrNull()

    actual fun write(name: String, content: String) {
        runCatching {
            val f = file(name)
            f.parentFile?.mkdirs()
            f.writeText(content)
        }
    }

    actual fun delete(name: String) {
        runCatching { file(name).delete() }
    }
}
