package lionstore.app.project.afm

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO

actual fun createAfmHttpClient(): HttpClient? = HttpClient(CIO) {
    followRedirects = false
    expectSuccess = false
}
