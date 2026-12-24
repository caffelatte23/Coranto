package io.github.caffelatte23.coranto.core

import java.net.URI

private val TRACKING = setOf("fbclid", "gclid", "yclid", "mc_cid", "mc_eid", "igshid")
private val DefaultPorts = setOf(-1, 80, 443)

/** 重複を見分ける鍵。httpとhttpsでないURLはnull */
fun urlKey(raw: String): String? {
    val s = raw.trim()
    if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) return null
    val u = runCatching { URI(s) }.getOrNull()
    val host = u?.host?.lowercase()
    // Javaがホストを読み取れないURL（_を含む名前など）も、捨てずに鍵にする
    return if (host == null) s.substringAfter("://").substringBefore('#') else keyOf(u, host)
}

private fun keyOf(
    u: URI,
    host: String,
): String {
    val port = if (u.port in DefaultPorts) "" else ":${u.port}"
    val query =
        u.rawQuery
            .orEmpty()
            .split('&')
            .filter {
                val name = it.substringBefore('=').lowercase()
                name.isNotEmpty() && !name.startsWith("utm_") && name !in TRACKING
            }.joinToString("&")
    return host + port + u.rawPath.orEmpty().trimEnd('/') + if (query.isEmpty()) "" else "?$query"
}
