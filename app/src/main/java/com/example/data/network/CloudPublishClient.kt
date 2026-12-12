package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class CloudPublishResponse(
    val deploymentId: String,
    val status: String,
    val publicUrl: String?,
    val logSummary: String,
    val errorMessage: String?,
)

class CloudPublishClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun checkBackendHealth(endpointUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("O endpoint Cloud Run deve usar HTTPS."))
        }
        try {
            val req = Request.Builder()
                .url("$cleanUrl/health")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Backend respondeu HTTP ${resp.code}"))
                }
                val body = resp.body?.string().orEmpty()
                Result.success(body.ifBlank { "Cloud Run operacional (HTTP 200)" })
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitPublishJob(
        endpointUrl: String,
        firebaseIdToken: String,
        websiteId: String,
        websiteName: String,
        slug: String,
        versionNumber: Long,
        detectedTech: String,
        customDomain: String?,
        archiveZipFile: File,
    ): Result<CloudPublishResponse> = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("https://")) {
            return@withContext Result.failure(
                IllegalArgumentException("Endpoint Cloud Run inválido. Deve iniciar com https://")
            )
        }

        try {
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("websiteId", websiteId)
                .addFormDataPart("websiteName", websiteName)
                .addFormDataPart("slug", slug)
                .addFormDataPart("versionNumber", versionNumber.toString())
                .addFormDataPart("detectedTech", detectedTech)
                .apply {
                    if (!customDomain.isNullOrBlank()) {
                        addFormDataPart("customDomain", customDomain)
                    }
                }
                .addFormDataPart(
                    "bundle",
                    archiveZipFile.name,
                    archiveZipFile.asRequestBody("application/zip".toMediaType())
                )
                .build()

            val request = Request.Builder()
                .url("$cleanUrl/api/websites/$websiteId/publish")
                .header("Authorization", "Bearer $firebaseIdToken")
                .post(multipart)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching { JSONObject(rawBody).optString("error") }.getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "Erro HTTP ${response.code} no serviço Cloud Run"
                    return@withContext Result.failure(IllegalStateException(errMsg))
                }
                val json = JSONObject(rawBody)
                Result.success(
                    CloudPublishResponse(
                        deploymentId = json.optString("deploymentId"),
                        status = json.optString("status", "PREPARING"),
                        publicUrl = json.optString("publicUrl").takeIf { it.isNotBlank() },
                        logSummary = json.optString("logSummary", "Pipeline iniciado no Cloud Build."),
                        errorMessage = json.optString("errorMessage").takeIf { it.isNotBlank() },
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pollDeploymentStatus(
        endpointUrl: String,
        firebaseIdToken: String,
        deploymentId: String,
    ): Result<CloudPublishResponse> = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim().trimEnd('/')
        try {
            val request = Request.Builder()
                .url("$cleanUrl/api/deployments/$deploymentId")
                .header("Authorization", "Bearer $firebaseIdToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code} ao consultar build"))
                }
                val json = JSONObject(rawBody)
                Result.success(
                    CloudPublishResponse(
                        deploymentId = json.optString("deploymentId", deploymentId),
                        status = json.optString("status", "BUILDING"),
                        publicUrl = json.optString("publicUrl").takeIf { it.isNotBlank() },
                        logSummary = json.optString("logSummary"),
                        errorMessage = json.optString("errorMessage").takeIf { it.isNotBlank() },
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
