package app.parakh.backend

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApplicationTest {

    @Test
    fun `health endpoint is ok`() = testApplication {
        application { module() }
        val response = client.get("/health")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("ok"))
    }

    @Test
    fun `classify flags a phishing message`() = testApplication {
        application { module() }
        val response = client.post("/v1/classify") {
            contentType(ContentType.Application.Json)
            setBody("""{"text":"Update your KYC immediately: http://sbi-kyc-update.xyz/login","locale":"en-IN"}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val json = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        assertEquals("HIGH", json["risk"]!!.jsonPrimitive.content)
        assertEquals("rules-v1", json["engine"]!!.jsonPrimitive.content)
    }

    @Test
    fun `classify redacts before scanning and never echoes message text`() = testApplication {
        application { module() }
        val response = client.post("/v1/classify") {
            contentType(ContentType.Application.Json)
            setBody("""{"text":"Your OTP is 482913, call 9876543210"}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.bodyAsText()
        assertFalse("482913" in body)
        assertFalse("9876543210" in body)
    }

    @Test
    fun `malformed json is a 400 and does not leak the body`() = testApplication {
        application { module() }
        val response = client.post("/v1/classify") {
            contentType(ContentType.Application.Json)
            setBody("""{"text": "secret message" """)
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertFalse("secret message" in response.bodyAsText())
    }

    @Test
    fun `blank text is rejected`() = testApplication {
        application { module() }
        val response = client.post("/v1/classify") {
            contentType(ContentType.Application.Json)
            setBody("""{"text":"   "}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `oversized text is rejected`() = testApplication {
        application { module() }
        val response = client.post("/v1/classify") {
            contentType(ContentType.Application.Json)
            setBody("""{"text":"${"a".repeat(MAX_TEXT_CHARS + 1)}"}""")
        }
        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
    }
}
