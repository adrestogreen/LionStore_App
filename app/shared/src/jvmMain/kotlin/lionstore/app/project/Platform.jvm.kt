package lionstore.app.project

class JVMPlatform: Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

/** На десктопі «Назад» — це Escape; у корені нічого не робимо. */
actual fun minimizeApp() { /* нічого */ }