package lionstore.app.project.afm

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin

actual fun createAfmHttpClient(): HttpClient? = HttpClient(Darwin) {
    followRedirects = false
    expectSuccess = false
}
