package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WebsiteTech(val displayName: String) {
    REACT("React"),
    NEXTJS("Next.js"),
    VITE("Vite"),
    TYPESCRIPT("TypeScript"),
    HTML_CSS_JS("HTML / CSS / JS"),
    UNKNOWN("Projeto Web");

    companion object {
        fun fromRaw(raw: String?): WebsiteTech =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class PublishStatus(val labelPt: String) {
    DRAFT("Rascunho Local"),
    PREPARING("A preparar"),
    BUILDING("A construir"),
    PUBLISHING("A publicar"),
    PUBLISHED("Publicado"),
    ERROR("Erro na publicação");

    companion object {
        fun fromRaw(raw: String?): PublishStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class VersionBuildStatus(val labelPt: String) {
    READY("Pronta"),
    PREPARING("A preparar"),
    BUILDING("A construir"),
    PUBLISHING("A publicar"),
    PUBLISHED("Publicado"),
    FAILED("Falhou"),
    ROLLED_BACK("Versão anterior");

    companion object {
        fun fromRaw(raw: String?): VersionBuildStatus =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

enum class SslStatus(val labelPt: String) {
    PENDING("SSL Pendente"),
    ACTIVE("HTTPS Ativo"),
    ERROR("Erro SSL");

    companion object {
        fun fromRaw(raw: String?): SslStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class AuditSeverity {
    INFO,
    SUCCESS,
    WARNING,
    ERROR;

    companion object {
        fun fromRaw(raw: String?): AuditSeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class Website(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val slug: String = "",
    val detectedTech: String = WebsiteTech.UNKNOWN.name,
    val detectedTechLabel: String = WebsiteTech.UNKNOWN.displayName,
    val entryPoint: String = "index.html",
    val packageName: String? = null,
    val dependenciesCount: Long = 0L,
    val dependenciesSummary: List<String> = emptyList(),
    val storageBytes: Long = 0L,
    val fileCount: Long = 0L,
    val currentVersionNumber: Long = 1L,
    val previousVersionNumber: Long? = null,
    val publishStatus: String = PublishStatus.DRAFT.name,
    val publicUrl: String? = null,
    val customDomain: String? = null,
    val lastError: String? = null,
    val localSandboxPath: String = "",
    val hasRunnableStaticBundle: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val techEnum: WebsiteTech get() = WebsiteTech.fromRaw(detectedTech)
    val statusEnum: PublishStatus get() = PublishStatus.fromRaw(publishStatus)
}

@Keep
@IgnoreExtraProperties
data class WebsiteVersion(
    @DocumentId val id: String = "",
    val userId: String = "",
    val websiteId: String = "",
    val versionNumber: Long = 1L,
    val sourceFileName: String = "",
    val sourceKind: String = "ZIP",
    val detectedTechLabel: String = "",
    val entryPoint: String = "index.html",
    val storageBytes: Long = 0L,
    val fileCount: Long = 0L,
    val sha256Checksum: String = "",
    val buildStatus: String = VersionBuildStatus.READY.name,
    val releaseNotes: String = "",
    val preservedOriginalPath: String = "",
    val extractedPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: VersionBuildStatus get() = VersionBuildStatus.fromRaw(buildStatus)
}

@Keep
@IgnoreExtraProperties
data class CustomDomain(
    @DocumentId val id: String = "",
    val userId: String = "",
    val domainName: String = "",
    val websiteId: String? = null,
    val websiteName: String? = null,
    val verificationToken: String = "",
    val cnameTarget: String = "",
    val ownershipVerified: Boolean = false,
    val dnsConnected: Boolean = false,
    val sslActive: Boolean = false,
    val sslStatus: String = SslStatus.PENDING.name,
    val lastCheckedAt: Timestamp? = null,
    val lastCheckSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val sslEnum: SslStatus get() = SslStatus.fromRaw(sslStatus)
}

@Keep
@IgnoreExtraProperties
data class DeploymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val websiteId: String = "",
    val websiteName: String = "",
    val versionNumber: Long = 1L,
    val status: String = PublishStatus.PREPARING.name,
    val publicUrl: String? = null,
    val customDomain: String? = null,
    val logSummary: String = "",
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: PublishStatus get() = PublishStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val targetName: String = "",
    val details: String = "",
    val severity: String = AuditSeverity.INFO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val severityEnum: AuditSeverity get() = AuditSeverity.fromRaw(severity)
}

@Keep
@IgnoreExtraProperties
data class CloudInfraSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cloudRunEndpointUrl: String = "",
    val gcpProjectId: String = "",
    val gcsBucketName: String = "",
    val defaultCnameTarget: String = "ghs.googlehosted.com",
    val maxUploadSizeMb: Long = 50L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
