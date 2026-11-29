package lionstore.app.project.afm

/**
 * Локальне сховище (приватна директорія застосунку): сесія AFM, кеш прайса,
 * стан ящика запчастин. expect/actual: Android — filesDir, Desktop — ~/.lionstore,
 * iOS — Documents, Web — localStorage. На платформах без сховища ready = false
 * (дані живуть у пам'яті до завершення сесії).
 */
expect object AfmFiles {
    val ready: Boolean
    fun read(name: String): String?
    fun write(name: String, content: String)
    fun delete(name: String)
}
