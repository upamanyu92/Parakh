package app.parakh.backend

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.ContentTransformationException
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    embeddedServer(Netty, port = port, host = "0.0.0.0") { module() }.start(wait = true)
}

fun Application.module(classifier: Classifier = RulesClassifier()) {
    val log = LoggerFactory.getLogger("app.parakh.backend")

    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }

    // Privacy: error handling never echoes or logs request bodies.
    install(StatusPages) {
        // Malformed or unsupported bodies are the client's fault, not a server error.
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("invalid_request"))
        }
        exception<ContentTransformationException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse("invalid_request"))
        }
        exception<Throwable> { call, cause ->
            log.error("Unhandled error: {}", cause.javaClass.name)
            call.respond(HttpStatusCode.InternalServerError, ErrorResponse("internal_error"))
        }
    }

    routing {
        get("/health") { call.respond(HealthResponse("ok")) }

        post("/v1/classify") {
            val request = call.receive<ClassifyRequest>()
            when {
                request.text.isBlank() ->
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("text_required"))
                request.text.length > MAX_TEXT_CHARS ->
                    call.respond(HttpStatusCode.PayloadTooLarge, ErrorResponse("text_too_long"))
                else -> call.respond(classifier.classify(request))
            }
        }
    }
}
