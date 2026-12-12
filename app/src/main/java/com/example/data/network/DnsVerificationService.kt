package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

data class DnsVerificationResult(
    val domainName: String,
    val ownershipVerified: Boolean,
    val dnsConnected: Boolean,
    val sslActive: Boolean,
    val resolvedTxtRecords: List<String>,
    val resolvedCnameRecords: List<String>,
    val resolvedARecords: List<String>,
    val sslDetails: String,
    val summary: String,
)

class DnsVerificationService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun verifyDomainLive(
        domainName: String,
        expectedTxtToken: String,
        expectedCnameTarget: String,
    ): DnsVerificationResult = withContext(Dispatchers.IO) {
        val cleanDomain = domainName.trim().lowercase(Locale.ROOT)
        val cleanTarget = expectedCnameTarget.trim().trimEnd('.').lowercase(Locale.ROOT)

        // 1. Real DNS-over-HTTPS TXT lookup on _siteforge.<domain> and <domain>
        val txtRecordsSub = queryGoogleDns(name = "_siteforge.$cleanDomain", type = "TXT")
        val txtRecordsRoot = queryGoogleDns(name = cleanDomain, type = "TXT")
        val allTxt = (txtRecordsSub + txtRecordsRoot).map { it.trim('"') }
        val ownershipVerified = allTxt.any { it.contains(expectedTxtToken) }

        // 2. Real DNS-over-HTTPS CNAME and A lookup
        val cnameRecords = queryGoogleDns(name = cleanDomain, type = "CNAME")
            .map { it.trimEnd('.').lowercase(Locale.ROOT) }
        val aRecords = queryGoogleDns(name = cleanDomain, type = "A")

        val cnameMatches = cnameRecords.any { it == cleanTarget || it.endsWith(".$cleanTarget") }
        val dnsConnected = cnameMatches || aRecords.isNotEmpty()

        // 3. Real HTTPS TLS Handshake & Certificate inspection
        val (sslActive, sslSummary) = checkHttpsCertificate(cleanDomain)

        val summary = buildString {
            append(if (ownershipVerified) "TXT verificado. " else "Registo TXT ($expectedTxtToken) não encontrado. ")
            append(
                when {
                    cnameMatches -> "CNAME apontado para $cleanTarget. "
                    aRecords.isNotEmpty() -> "Registo A detetado (${aRecords.first()}). "
                    else -> "Registo DNS CNAME/A não propagado. "
                }
            )
            append(sslSummary)
        }.take(395)

        DnsVerificationResult(
            domainName = cleanDomain,
            ownershipVerified = ownershipVerified,
            dnsConnected = dnsConnected,
            sslActive = sslActive,
            resolvedTxtRecords = allTxt,
            resolvedCnameRecords = cnameRecords,
            resolvedARecords = aRecords,
            sslDetails = sslSummary,
            summary = summary,
        )
    }

    private fun queryGoogleDns(name: String, type: String): List<String> {
        return try {
            val request = Request.Builder()
                .url("https://dns.google/resolve?name=$name&type=$type")
                .header("Accept", "application/dns-json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                val json = JSONObject(body)
                if (json.optInt("Status", -1) != 0) return emptyList()
                val answers = json.optJSONArray("Answer") ?: return emptyList()
                val results = mutableListOf<String>()
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i) ?: continue
                    val data = item.optString("data")
                    if (data.isNotBlank()) results += data
                }
                results
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun checkHttpsCertificate(domain: String): Pair<Boolean, String> {
        return try {
            val request = Request.Builder()
                .url("https://$domain/")
                .head()
                .build()
            client.newCall(request).execute().use { response ->
                val certs = response.handshake?.peerCertificates
                val leaf = certs?.firstOrNull() as? X509Certificate
                if (leaf != null) {
                    val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    val expiry = fmt.format(leaf.notAfter)
                    true to "HTTPS/SSL válido (HTTP ${response.code}, expira $expiry)."
                } else {
                    true to "Ligação HTTPS ativa (HTTP ${response.code})."
                }
            }
        } catch (e: Exception) {
            false to "SSL indisponível (${e.javaClass.simpleName})."
        }
    }
}
