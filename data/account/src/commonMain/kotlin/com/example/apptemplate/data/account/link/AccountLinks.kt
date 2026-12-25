package com.example.apptemplate.data.account.link

import com.example.apptemplate.domain.account.model.AccountLink
import com.example.apptemplate.domain.account.repository.AccountLinkParser
import io.ktor.http.*

class AccountLinks(origin: String, private val scheme: String = "apptemplate") : AccountLinkParser {
    private val base = Url(origin)

    override fun parse(raw: String): AccountLink? = runCatching {
        val incoming = Url(raw)
        val url = if (incoming.protocol.name == scheme && incoming.host == "account") {
            Url(incoming.parameters["url"] ?: return null)
        } else incoming
        if (url.protocol != base.protocol || url.host != base.host || url.port != base.port ||
            url.user != null || url.password != null || url.fragment.isNotEmpty()) return null
        val parts = url.encodedPath.trim('/').split('/')
        when {
            parts.size == 2 && parts[0] == "reset-password" && parts[1].matches(Regex("[A-Za-z0-9]+")) ->
                AccountLink.PasswordReset(url.parameters["email"]?.takeIf { it.isNotBlank() } ?: return null, parts[1])
            parts.size == 4 && parts[0] == "email" && parts[1] in setOf("verify", "change") &&
                parts[2].matches(Regex("[0-9]+")) && parts[3].matches(Regex("[a-f0-9]{40}")) &&
                url.parameters["signature"] != null && url.parameters["expires"] != null ->
                AccountLink.Confirmation(url.encodedPath + "?" + url.encodedQuery, parts[1] == "change")
            else -> null
        }
    }.getOrNull()
}
