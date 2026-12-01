package com.example.data.remote

import com.example.data.AppConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class TempMailMessage(
    val id: String,
    val from: String,
    val subject: String,
    val body: String,
    val date: String,
    val extractedOtp: String?
)

data class TempMailCheckResult(
    val messages: List<TempMailMessage>,
    val latestOtp: String?,
    val rawStatus: Int,
    val activeKey: String? = null,
    val error: String? = null
)

class TempMailService {

    private val requestMutex = Mutex()
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private var activeSessionKey: String = ""
    @Volatile
    private var activeDomains: List<String> = listOf("llsz.xyz", "nitcy.site")
    @Volatile
    private var lastDomainSyncMs: Long = 0L
    private val validDomainRegex = Regex("^[a-z0-9][a-z0-9.-]*\\.[a-z]{2,}$")

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host
            val existing = cookieStore.getOrPut(host) { mutableListOf() }
            synchronized(existing) {
                for (newCookie in cookies) {
                    existing.removeAll { it.name == newCookie.name && it.path == newCookie.path }
                    existing.add(newCookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val existing = cookieStore[url.host] ?: return emptyList()
            val now = System.currentTimeMillis()
            return synchronized(existing) {
                existing.removeAll { it.expiresAt < now }
                existing.toList()
            }
        }
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun refreshDomainsIfNeeded(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && activeSessionKey.isNotBlank() && (now - lastDomainSyncMs) < 180_000L) {
            return@withContext true
        }
        requestMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            if (!force && activeSessionKey.isNotBlank() && (lockedNow - lastDomainSyncMs) < 180_000L) {
                return@withLock true
            }
            runCatching { refreshSessionTicketLocked() }.getOrDefault(false)
        }
    }

    fun generateRandomAddress(domain: String? = null): String {
        val validPool = activeDomains.filter { validDomainRegex.matches(it) }
        val shortPool = validPool.filter { it.length <= 24 }
        val pool = shortPool.ifEmpty { validPool }
        val chosenDomain = domain?.trim()?.lowercase()?.takeIf { validDomainRegex.matches(it) }
            ?: pool.randomOrNull()
            ?: AppConstants.DEFAULT_TEMPMAIL_DOMAIN
        val letters = "abcdefghijklmnopqrstuvwxyz"
        val all = letters + "0123456789"
        while (true) {
            val len = 10 + Random.nextInt(4)
            val candidate = buildString(len) {
                append(letters[Random.nextInt(letters.length)])
                repeat(len - 1) {
                    append(all[Random.nextInt(all.length)])
                }
            }
            if (candidate.count { it.isDigit() } >= 2) {
                return "$candidate@$chosenDomain"
            }
        }
    }

    suspend fun fetchMessages(
        userEmail: String,
        inboxKey: String
    ): TempMailCheckResult = withContext(Dispatchers.IO) {
        requestMutex.withLock {
            val cleanUser = userEmail.trim()
            if (cleanUser.isBlank()) {
                return@withLock TempMailCheckResult(
                    messages = emptyList(),
                    latestOtp = null,
                    rawStatus = -1,
                    error = "Empty email"
                )
            }

            try {
                val suppliedKey = inboxKey.trim()
                if (activeSessionKey.isBlank()) {
                    val hasUserCustomKey = suppliedKey.isNotBlank() &&
                        suppliedKey != AppConstants.DEFAULT_TEMPMAIL_INBOX_KEY &&
                        cookieStore[AppConstants.TEMPMAIL_BASE_URL.toHttpUrl().host].orEmpty().isNotEmpty()
                    if (hasUserCustomKey) {
                        activeSessionKey = suppliedKey
                    } else {
                        refreshSessionTicketLocked()
                    }
                }

                var responseData = executeActionLocked("getMessages", cleanUser)
                if (responseData.code == 401 || responseData.code == 403) {
                    if (refreshSessionTicketLocked()) {
                        responseData = executeActionLocked("getMessages", cleanUser)
                    }
                }

                if (responseData.code !in 200..299) {
                    return@withLock TempMailCheckResult(
                        messages = emptyList(),
                        latestOtp = null,
                        rawStatus = responseData.code,
                        activeKey = activeSessionKey.ifBlank { null },
                        error = "HTTP ${responseData.code}"
                    )
                }

                val parsed = parseMessages(responseData.body).toMutableList()

                // If messages exist without an inline extracted OTP, fetch the latest message body directly
                for (index in parsed.indices.take(3)) {
                    val msg = parsed[index]
                    if (msg.extractedOtp.isNullOrBlank() && msg.id.isNotBlank()) {
                        val detail = executeActionLocked(
                            action = "readMessage",
                            userEmail = cleanUser,
                            extraParams = mapOf("id" to msg.id)
                        )
                        if (detail.code in 200..299 && detail.body.isNotBlank()) {
                            val enriched = mergeReadMessage(msg, detail.body)
                            parsed[index] = enriched
                            if (!enriched.extractedOtp.isNullOrBlank()) break
                        }
                    }
                }

                val latestOtp = parsed.firstNotNullOfOrNull { it.extractedOtp }
                TempMailCheckResult(
                    messages = parsed,
                    latestOtp = latestOtp,
                    rawStatus = responseData.code,
                    activeKey = activeSessionKey.ifBlank { null }
                )
            } catch (t: Throwable) {
                TempMailCheckResult(
                    messages = emptyList(),
                    latestOtp = null,
                    rawStatus = -1,
                    error = t.localizedMessage ?: "Network error"
                )
            }
        }
    }

    private fun refreshSessionTicketLocked(): Boolean {
        val req = Request.Builder()
            .url(AppConstants.TEMPMAIL_BASE_URL)
            .get()
            .header("User-Agent", AppConstants.MOBILE_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("accept-language", "en-US,en;q=0.9")
            .header("pragma", "no-cache")
            .header("cache-control", "no-cache")
            .build()

        client.newCall(req).execute().use { response ->
            val html = response.body?.string().orEmpty()
            if (!response.isSuccessful || html.isBlank()) return false

            val configMatch = Regex(
                """<script[^>]*id=["']mc-config["'][^>]*>(.*?)</script>""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
            ).find(html)?.groupValues?.getOrNull(1)?.trim()

            if (!configMatch.isNullOrBlank()) {
                val json = runCatching { JSONObject(configMatch) }.getOrNull()
                val key = json?.optString("key").orEmpty().trim()
                if (key.isNotBlank()) {
                    activeSessionKey = key
                }
                val domainsArray = json?.optJSONArray("domains")
                if (domainsArray != null && domainsArray.length() > 0) {
                    val list = mutableListOf<String>()
                    for (i in 0 until domainsArray.length()) {
                        val d = domainsArray.optString(i).trim().lowercase()
                        if (validDomainRegex.matches(d) && d !in list) list.add(d)
                    }
                    if (list.isNotEmpty()) activeDomains = list
                }
            }
            lastDomainSyncMs = System.currentTimeMillis()
            return activeSessionKey.isNotBlank()
        }
    }

    private data class HttpActionResponse(val code: Int, val body: String)

    private fun executeActionLocked(
        action: String,
        userEmail: String,
        extraParams: Map<String, String> = emptyMap()
    ): HttpActionResponse {
        val urlBuilder = AppConstants.TEMPMAIL_BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("action", action)
            .addQueryParameter("user", userEmail)
        extraParams.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        val requestBuilder = Request.Builder()
            .url(urlBuilder.build())
            .get()
            .header("User-Agent", AppConstants.MOBILE_USER_AGENT)
            .header("Accept", "application/json, text/plain, */*")
            .header("pragma", "no-cache")
            .header("cache-control", "no-cache")
            .header("sec-fetch-site", "same-origin")
            .header("sec-fetch-mode", "cors")
            .header("sec-fetch-dest", "empty")
            .header("referer", "${AppConstants.TEMPMAIL_BASE_URL}/")
            .header("accept-language", "en-US,en;q=0.9")

        if (activeSessionKey.isNotBlank()) {
            requestBuilder.header("x-inbox-key", activeSessionKey)
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val nextKey = response.header("x-inbox-next")?.trim()
            if (!nextKey.isNullOrBlank()) {
                activeSessionKey = nextKey
            }
            val rawBody = response.body?.string().orEmpty()
            return HttpActionResponse(response.code, rawBody)
        }
    }

    private fun mergeReadMessage(existing: TempMailMessage, rawJson: String): TempMailMessage {
        val obj = runCatching { JSONObject(rawJson.trim()) }.getOrNull() ?: return existing
        val payload = obj.optJSONObject("message")
            ?: obj.optJSONObject("data")
            ?: obj

        val serverCode = payload.optString("code")
            .ifBlank { payload.optString("code_extracted") }
            .trim()
            .takeIf { it.isNotBlank() && it != "null" }

        val rawText = payload.optString("text")
            .ifBlank { payload.optString("body") }
            .ifBlank { payload.optString("html") }
            .ifBlank { existing.body }
        val cleanBody = stripHtml(rawText)
        val otp = serverCode ?: extractOtp("${existing.subject} $cleanBody")

        return existing.copy(
            body = cleanBody.ifBlank { existing.body },
            extractedOtp = otp ?: existing.extractedOtp
        )
    }

    internal fun parseMessages(rawJson: String): List<TempMailMessage> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()

        val array: JSONArray? = when {
            trimmed.startsWith("[") -> runCatching { JSONArray(trimmed) }.getOrNull()
            trimmed.startsWith("{") -> {
                val obj = runCatching { JSONObject(trimmed) }.getOrNull()
                obj?.optJSONArray("messages")
                    ?: obj?.optJSONArray("data")
                    ?: obj?.optJSONArray("emails")
                    ?: obj?.optJSONArray("inbox")
                    ?: obj?.optJSONArray("items")
            }
            else -> null
        }

        if (array == null) return emptyList()

        val list = mutableListOf<TempMailMessage>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optString("id").ifBlank { i.toString() }
            val from = item.optString("from")
                .ifBlank { item.optString("sender") }
                .ifBlank { item.optString("from_address") }
            val subject = item.optString("subject").ifBlank { "(No Subject)" }
            val body = item.optString("text")
                .ifBlank { item.optString("body") }
                .ifBlank { item.optString("content") }
                .ifBlank { item.optString("html") }
                .ifBlank { item.optString("snippet") }
            val date = item.optString("date")
                .ifBlank { item.optString("received_at") }
                .ifBlank { item.optString("created_at") }
                .ifBlank { item.optString("timestamp") }

            val serverCode = item.optString("code_extracted")
                .ifBlank { item.optString("code") }
                .trim()
                .takeIf { it.isNotBlank() && it != "null" }

            val cleanBody = stripHtml(body)
            val otp = serverCode ?: extractOtp("$subject $cleanBody")
            list.add(
                TempMailMessage(
                    id = id,
                    from = from,
                    subject = subject,
                    body = cleanBody,
                    date = date,
                    extractedOtp = otp
                )
            )
        }
        return list
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace(Regex("\\s+"), " ")
            .trim()

    internal fun extractOtp(text: String): String? {
        if (text.isBlank()) return null
        val contextual = Regex(
            "(?:code|otp|verification|confirm|pin|security)[^0-9]{0,24}(\\d{5,8})\\b",
            RegexOption.IGNORE_CASE
        ).find(text)?.groupValues?.getOrNull(1)
        if (contextual != null) return contextual

        return Regex("\\b(\\d{6}|\\d{5}|\\d{8})\\b").find(text)?.groupValues?.getOrNull(1)
    }
}
