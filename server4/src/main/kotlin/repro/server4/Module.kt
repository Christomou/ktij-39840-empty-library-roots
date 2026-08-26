package repro.server4

import io.ktor.server.application.Application
import io.ktor.server.application.log
import repro.shared.SharedClient

// Once ktor-utils-jvm has been imported with empty roots, the IDE reports
// "Cannot access 'io.ktor.util.pipeline.Pipeline' which is a supertype of
// 'io.ktor.server.application.Application'" on this receiver. Gradle compiles
// the same code without complaint.
fun Application.module() {
    log.info("shared client: ${SharedClient.client}")
}
