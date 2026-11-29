package lionstore.app.project.afm

/**
 * iOS: сховище поки не підключене (цільова платформа — Android APK і Desktop),
 * дані AFM живуть у пам'яті сесії.
 */
actual object AfmFiles {
    actual val ready: Boolean get() = false

    actual fun read(name: String): String? = null

    actual fun write(name: String, content: String) = Unit

    actual fun delete(name: String) = Unit
}
