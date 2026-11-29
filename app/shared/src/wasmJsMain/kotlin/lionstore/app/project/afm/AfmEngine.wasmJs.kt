package lionstore.app.project.afm

import io.ktor.client.HttpClient

/** Браузер: прямі запити до afm.com.ua блокує CORS — AFM-оболонка недоступна у веб. */
actual fun createAfmHttpClient(): HttpClient? = null
