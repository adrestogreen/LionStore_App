package lionstore.app.project.afm

import io.ktor.client.*

/**
 * Створення HttpClient з платформенним engine.
 * Повертає null на платформах, де AFM-інтеграція недоступна (js/wasm — CORS браузера).
 */
expect fun createAfmHttpClient(): HttpClient?
