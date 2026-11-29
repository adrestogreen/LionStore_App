package lionstore.app.project

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/** «Назад» у корені застосунку: згорнути в фон (стан збережено), а не закривати. */
expect fun minimizeApp()
