package com.example.apptemplate.data.account

import com.example.apptemplate.data.account.link.AccountLinks
import com.example.apptemplate.domain.account.model.AccountLink

import io.ktor.http.encodeURLParameter
import kotlin.test.*

class AccountLinksTest {
    private val links = AccountLinks("https://api.example.com")
    private val verify = "https://api.example.com/email/verify/42/${"a".repeat(40)}?expires=1000&signature=test"

    @Test fun parsesVerificationAndChangeLinks() {
        assertFalse((links.parse(verify) as AccountLink.Confirmation).changesEmail)
        assertTrue((links.parse(verify.replace("/verify/", "/change/")) as AccountLink.Confirmation).changesEmail)
    }

    @Test fun parsesBrowserFallbackWithoutChangingTheSignedQuery() {
        val parsed = links.parse("apptemplate://account?url=${verify.encodeURLParameter()}") as AccountLink.Confirmation
        assertEquals("/email/verify/42/${"a".repeat(40)}?expires=1000&signature=test", parsed.pathAndQuery)
    }

    @Test fun extractsResetTokenAndEmail() {
        assertEquals(AccountLink.PasswordReset("name+test@example.com", "token123"),
            links.parse("https://api.example.com/reset-password/token123?email=name%2Btest%40example.com"))
    }

    @Test fun usesTheConfiguredApplicationScheme() {
        val custom = AccountLinks("https://api.example.com", "starter")
        assertIs<AccountLink.Confirmation>(custom.parse("starter://account?url=${verify.encodeURLParameter()}"))
        assertNull(custom.parse("apptemplate://account?url=${verify.encodeURLParameter()}"))
    }

    @Test fun rejectsOtherOriginsAndUnexpectedRoutes() {
        listOf(
            verify.replace("api.example.com", "evil.example.com"),
            verify.replace("https://", "http://"),
            verify.replace("api.example.com", "api.example.com:8443"),
            verify.replace("api.example.com", "user:pass@api.example.com"),
            "$verify#fragment",
            "https://api.example.com/admin?signature=test",
            "https://api.example.com/reset-password/token123",
            "apptemplate://account?url=${verify.replace("api.example.com", "evil.example.com").encodeURLParameter()}",
            "garbage", "https://api.example.com/email/verify/1/hash?signature=x",
        ).forEach { assertNull(links.parse(it), "Should reject $it") }
    }
}
