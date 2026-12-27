package com.classgap.bupt

import com.classgap.bupt.data.UCloudAuthClient
import com.classgap.bupt.data.UCloudClient
import com.classgap.bupt.data.jwtExpiryMillis
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class UCloudAuthClientTest {

    @Test
    fun extractsExecutionFromBothAttributeOrders() {
        val nameFirst = """<input type="hidden" name="execution" value="e1s2XzM="/>"""
        val valueFirst = """<input value='v-123' type='hidden' name='execution'>"""
        assertEquals("e1s2XzM=", UCloudAuthClient.extractExecution(nameFirst))
        assertEquals("v-123", UCloudAuthClient.extractExecution(valueFirst))
        assertNull(UCloudAuthClient.extractExecution("<html>no form</html>"))
    }

    @Test
    fun extractsTicketFromCasRedirect() {
        assertEquals(
            "ST-101-abc",
            UCloudAuthClient.extractTicket("https://ucloud.bupt.edu.cn?ticket=ST-101-abc"),
        )
        assertEquals(
            "ST-202-xyz",
            UCloudAuthClient.extractTicket("https://ucloud.bupt.edu.cn/?foo=1&ticket=ST-202-xyz#/home"),
        )
        assertNull(UCloudAuthClient.extractTicket("https://ucloud.bupt.edu.cn"))
        assertNull(UCloudAuthClient.extractTicket("https://ucloud.bupt.edu.cn?ticket=not-a-ticket"))
    }

    @Test
    fun parsesCasErrorMessageWithoutCapturingPageScripts() {
        val html = """
            <div class="form-group" style="display: none;" id="captchaParent">
              <span>Validation Code</span>
            </div>
            <div id="errorDiv"><p>Invalid credentials.</p></div>
        """.trimIndent()
        val error = UCloudAuthClient.extractErrorMessage(html)
        assertEquals("Invalid credentials.", error)
        assertTrue(UCloudAuthClient.isCredentialError(error))
        assertFalse(UCloudAuthClient.isCaptchaError(error))
        assertEquals(
            "验证码错误",
            UCloudAuthClient.extractErrorMessage("<div id='errorDiv'><p>验证码错误</p></div>"),
        )
        assertTrue(UCloudAuthClient.isCaptchaError("验证码错误"))
        assertNull(UCloudAuthClient.extractErrorMessage("<html></html>"))
    }

    @Test
    fun parsesSetCookieHeadersIntoJar() {
        val jar = UCloudAuthClient.parseSetCookies(
            listOf(
                "JSESSIONID=ABC123; Path=/; HttpOnly",
                "authserver=xyz; Path=/authserver",
                "malformed",
            ),
        )
        assertEquals("ABC123", jar["JSESSIONID"])
        assertEquals("xyz", jar["authserver"])
        assertEquals(2, jar.size)
    }

    @Test
    fun canonicalizeCookiesKeepsNativeAndLegacyFields() {
        val raw = mapOf(
            "iClass-token" to "access-1",
            "refresh_token" to "refresh-1",
            "identity" to "JS005:123",
            "expires_at" to "1999999999000",
            "iClass-current-term" to "2026-2027-1",
        )
        val normalized = UCloudClient.canonicalizeCookies(raw)
        assertEquals("access-1", normalized[UCloudClient.TOKEN_KEY])
        assertEquals("refresh-1", normalized[UCloudClient.REFRESH_KEY])
        assertEquals("JS005:123", normalized[UCloudClient.IDENTITY_KEY])
        assertEquals("1999999999000", normalized[UCloudClient.EXPIRES_KEY])
        assertEquals("2026-2027-1", normalized["iClass-current-term"])
        assertEquals("refresh-1", UCloudClient.refreshTokenOf(raw))
        assertFalse(normalized.keys.any { it == "refresh_token" })
    }

    @Test
    fun serializeAndDeserializeRoundTripNativeSession() {
        val original = mapOf(
            UCloudClient.TOKEN_KEY to "access-2",
            UCloudClient.REFRESH_KEY to "refresh-2",
            UCloudClient.IDENTITY_KEY to "JS005:456",
            UCloudClient.EXPIRES_KEY to "1999999998000",
            "unrelated" to "drop-me",
        )
        val encoded = UCloudClient.serializeCookies(original)
        assertFalse(encoded.contains("unrelated"))
        val restored = UCloudClient.deserializeCookies(encoded)
        assertEquals("access-2", restored[UCloudClient.TOKEN_KEY])
        assertEquals("refresh-2", restored[UCloudClient.REFRESH_KEY])
        assertEquals("JS005:456", restored[UCloudClient.IDENTITY_KEY])
        assertEquals("1999999998000", restored[UCloudClient.EXPIRES_KEY])
    }

    @Test
    fun deserializeOldCookiesWithoutExpiryDerivesJwtExp() {
        val expSeconds = 2_000_000_000L
        val payload = JSONObject().put("exp", expSeconds).toString()
        val jwt = "header.${base64Url(payload)}.sig"
        val old = JSONObject()
            .put(UCloudClient.TOKEN_KEY, jwt)
            .put(UCloudClient.IDENTITY_KEY, "JS005:undefined")
            .toString()
        val restored = UCloudClient.deserializeCookies(old)
        assertEquals(jwt, restored[UCloudClient.TOKEN_KEY])
        assertEquals((expSeconds * 1000L).toString(), restored[UCloudClient.EXPIRES_KEY])
        assertNull(restored[UCloudClient.REFRESH_KEY])
    }

    @Test
    fun jwtExpiryHandlesInvalidTokens() {
        assertEquals(1_900_000_000_000L, jwtExpiryMillis("a.${base64Url("{\"exp\":1900000000}")}.c"))
        assertNull(jwtExpiryMillis("not-a-jwt"))
        assertNull(jwtExpiryMillis("a.${base64Url("{}")}.c"))
    }

    private fun base64Url(raw: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray(StandardCharsets.UTF_8))
}