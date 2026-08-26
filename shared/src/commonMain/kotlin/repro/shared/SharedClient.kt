package repro.shared

import io.ktor.client.HttpClient

object SharedClient {
    val client = HttpClient()
}
