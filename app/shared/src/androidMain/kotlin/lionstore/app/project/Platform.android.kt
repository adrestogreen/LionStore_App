package lionstore.app.project

import android.app.Activity
import android.os.Build

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

/** Поточна активність — виставляється в MainActivity (пattern як AfmAndroid.dir). */
object AndroidHost {
    @Volatile
    var activity: Activity? = null
}

/** «Назад» у корені: згорнути активність у фон, процес і екран живі. */
actual fun minimizeApp() {
    AndroidHost.activity?.moveTaskToBack(true)
}