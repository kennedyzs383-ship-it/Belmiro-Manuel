package com.example.data.repository

import com.example.data.model.AuditLogEntry
import com.example.data.model.AuditSeverity
import com.example.data.model.CloudInfraSettings
import com.example.data.model.CustomDomain
import com.example.data.model.DeploymentRecord
import com.example.data.model.PublishStatus
import com.example.data.model.SslStatus
import com.example.data.model.VersionBuildStatus
import com.example.data.model.Website
import com.example.data.model.WebsiteVersion
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SiteForgeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Inicia sessão com Google antes de aceder à plataforma.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    fun observeWebsites(userId: String): Flow<List<Website>> = flow {
        val path = "users/$userId/websites"
        emitAll(
            userRoot(userId).collection("websites")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Website::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWebsiteVersions(userId: String, websiteId: String): Flow<List<WebsiteVersion>> = flow {
        val path = "users/$userId/websites/$websiteId/versions"
        emitAll(
            userRoot(userId).collection("websites").document(websiteId).collection("versions")
                .orderBy("versionNumber", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WebsiteVersion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDomains(userId: String): Flow<List<CustomDomain>> = flow {
        val path = "users/$userId/domains"
        emitAll(
            userRoot(userId).collection("domains")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CustomDomain::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDeployments(userId: String): Flow<List<DeploymentRecord>> = flow {
        val path = "users/$userId/deployments"
        emitAll(
            userRoot(userId).collection("deployments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DeploymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAuditLogs(userId: String): Flow<List<AuditLogEntry>> = flow {
        val path = "users/$userId/audit_logs"
        emitAll(
            userRoot(userId).collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeInfraSettings(userId: String): Flow<CloudInfraSettings?> = flow {
        val path = "users/$userId/settings/cloud_infra"
        emitAll(
            userRoot(userId).collection("settings").document("cloud_infra")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(CloudInfraSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createWebsiteWithInitialVersion(
        websiteId: String,
        website: Website,
        version: WebsiteVersion,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val sitePath = "users/$uid/websites/$websiteId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == website.userId) { "Sessão alterada; operação cancelada." }
            require(website.name.trim().length in 1..80) { "Nome do website deve ter entre 1 e 80 caracteres." }

            val siteRef = userRoot(activeUid).collection("websites").document(websiteId)
            val versionRef = siteRef.collection("versions").document("v${version.versionNumber}")

            val sitePayload = mapOf(
                "userId" to activeUid,
                "name" to website.name.trim().take(80),
                "slug" to website.slug.trim().take(80),
                "detectedTech" to website.detectedTech,
                "detectedTechLabel" to website.detectedTechLabel.take(60),
                "entryPoint" to website.entryPoint.take(200),
                "packageName" to website.packageName?.take(120),
                "dependenciesCount" to website.dependenciesCount,
                "dependenciesSummary" to website.dependenciesSummary.take(25),
                "storageBytes" to website.storageBytes,
                "fileCount" to website.fileCount,
                "currentVersionNumber" to website.currentVersionNumber,
                "publishStatus" to PublishStatus.DRAFT.name,
                "localSandboxPath" to website.localSandboxPath.take(300),
                "hasRunnableStaticBundle" to website.hasRunnableStaticBundle,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val versionPayload = mapOf(
                "userId" to activeUid,
                "websiteId" to websiteId,
                "versionNumber" to version.versionNumber,
                "sourceFileName" to version.sourceFileName.take(200),
                "sourceKind" to version.sourceKind,
                "detectedTechLabel" to version.detectedTechLabel.take(60),
                "entryPoint" to version.entryPoint.take(200),
                "storageBytes" to version.storageBytes,
                "fileCount" to version.fileCount,
                "sha256Checksum" to version.sha256Checksum,
                "buildStatus" to VersionBuildStatus.READY.name,
                "releaseNotes" to version.releaseNotes.take(300),
                "preservedOriginalPath" to version.preservedOriginalPath.take(300),
                "extractedPath" to version.extractedPath.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            // Create parent website first so subcollection rule exists() passes
            siteRef.set(sitePayload).await()
            versionRef.set(versionPayload).await()
            appendAuditLog(activeUid, "NOVO_WEBSITE", website.name, "Versão v1 importada (${website.detectedTechLabel})", AuditSeverity.SUCCESS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, sitePath)
            Result.failure(e)
        }
    }

    suspend fun addWebsiteVersionUpdate(
        website: Website,
        newVersion: WebsiteVersion,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val sitePath = "users/$uid/websites/${website.id}"
        return try {
            val activeUid = requireUserId()
            val siteRef = userRoot(activeUid).collection("websites").document(website.id)
            val versionRef = siteRef.collection("versions").document("v${newVersion.versionNumber}")

            val versionPayload = mapOf(
                "userId" to activeUid,
                "websiteId" to website.id,
                "versionNumber" to newVersion.versionNumber,
                "sourceFileName" to newVersion.sourceFileName.take(200),
                "sourceKind" to newVersion.sourceKind,
                "detectedTechLabel" to newVersion.detectedTechLabel.take(60),
                "entryPoint" to newVersion.entryPoint.take(200),
                "storageBytes" to newVersion.storageBytes,
                "fileCount" to newVersion.fileCount,
                "sha256Checksum" to newVersion.sha256Checksum,
                "buildStatus" to VersionBuildStatus.READY.name,
                "releaseNotes" to newVersion.releaseNotes.take(300),
                "preservedOriginalPath" to newVersion.preservedOriginalPath.take(300),
                "extractedPath" to newVersion.extractedPath.take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            versionRef.set(versionPayload).await()

            val updateMap = mutableMapOf<String, Any>(
                "detectedTech" to website.detectedTech,
                "detectedTechLabel" to website.detectedTechLabel.take(60),
                "entryPoint" to website.entryPoint.take(200),
                "dependenciesCount" to website.dependenciesCount,
                "dependenciesSummary" to website.dependenciesSummary.take(25),
                "storageBytes" to website.storageBytes,
                "fileCount" to website.fileCount,
                "currentVersionNumber" to newVersion.versionNumber,
                "previousVersionNumber" to website.currentVersionNumber,
                "localSandboxPath" to website.localSandboxPath.take(300),
                "hasRunnableStaticBundle" to website.hasRunnableStaticBundle,
                "publishStatus" to PublishStatus.DRAFT.name,
                "lastError" to FieldValue.delete(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (website.packageName != null) {
                updateMap["packageName"] = website.packageName.take(120)
            } else {
                updateMap["packageName"] = FieldValue.delete()
            }

            siteRef.update(updateMap).await()
            appendAuditLog(activeUid, "ATUALIZACAO_CODIGO", website.name, "Nova versão v${newVersion.versionNumber} carregada; v${website.currentVersionNumber} preservada", AuditSeverity.INFO)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, sitePath)
            Result.failure(e)
        }
    }

    suspend fun rollbackWebsiteVersion(
        website: Website,
        targetVersion: WebsiteVersion,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val sitePath = "users/$uid/websites/${website.id}"
        return try {
            val activeUid = requireUserId()
            val siteRef = userRoot(activeUid).collection("websites").document(website.id)
            val prevNumber = website.currentVersionNumber

            siteRef.update(
                mapOf(
                    "detectedTechLabel" to targetVersion.detectedTechLabel.take(60),
                    "entryPoint" to targetVersion.entryPoint.take(200),
                    "storageBytes" to targetVersion.storageBytes,
                    "fileCount" to targetVersion.fileCount,
                    "currentVersionNumber" to targetVersion.versionNumber,
                    "previousVersionNumber" to prevNumber,
                    "localSandboxPath" to targetVersion.extractedPath.take(300),
                    "publishStatus" to PublishStatus.DRAFT.name,
                    "lastError" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            siteRef.collection("versions").document("v$prevNumber").update(
                mapOf(
                    "buildStatus" to VersionBuildStatus.ROLLED_BACK.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            appendAuditLog(activeUid, "RECUPERACAO_VERSAO", website.name, "Recuperada versão v${targetVersion.versionNumber}", AuditSeverity.WARNING)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, sitePath)
            Result.failure(e)
        }
    }

    suspend fun deleteWebsite(website: Website): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val sitePath = "users/$uid/websites/${website.id}"
        return try {
            val activeUid = requireUserId()
            val siteRef = userRoot(activeUid).collection("websites").document(website.id)

            // Delete subcollection versions first
            val versionsSnap = siteRef.collection("versions").get().await()
            for (doc in versionsSnap.documents) {
                doc.reference.delete().await()
            }

            // Unlink any domains tied to this website
            val linkedDomains = userRoot(activeUid).collection("domains")
                .whereEqualTo("websiteId", website.id)
                .get()
                .await()
            for (dom in linkedDomains.documents) {
                dom.reference.update(
                    mapOf(
                        "websiteId" to FieldValue.delete(),
                        "websiteName" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            siteRef.delete().await()
            appendAuditLog(activeUid, "ELIMINAR_WEBSITE", website.name, "Website e histórico local removidos", AuditSeverity.WARNING)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, sitePath)
            Result.failure(e)
        }
    }

    suspend fun createDeployment(
        deploymentId: String,
        website: Website,
        initialLog: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/deployments/$deploymentId"
        return try {
            val activeUid = requireUserId()
            val depRef = userRoot(activeUid).collection("deployments").document(deploymentId)
            val payload = mapOf(
                "userId" to activeUid,
                "websiteId" to website.id,
                "websiteName" to website.name.take(80),
                "versionNumber" to website.currentVersionNumber,
                "status" to PublishStatus.PREPARING.name,
                "customDomain" to website.customDomain?.take(253),
                "logSummary" to initialLog.take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            depRef.set(payload).await()
            updateWebsitePublishState(website.id, PublishStatus.PREPARING, null, null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDeploymentAndWebsiteState(
        deploymentId: String,
        websiteId: String,
        websiteName: String,
        versionNumber: Long,
        status: PublishStatus,
        publicUrl: String?,
        logSummary: String,
        errorMessage: String?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/deployments/$deploymentId"
        return try {
            val activeUid = requireUserId()
            val depRef = userRoot(activeUid).collection("deployments").document(deploymentId)
            val depUpdate = mutableMapOf<String, Any>(
                "status" to status.name,
                "logSummary" to logSummary.take(2000),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!publicUrl.isNullOrBlank()) depUpdate["publicUrl"] = publicUrl.take(300)
            if (!errorMessage.isNullOrBlank()) depUpdate["errorMessage"] = errorMessage.take(500)

            depRef.update(depUpdate).await()
            updateWebsitePublishState(websiteId, status, publicUrl, errorMessage)

            if (status == PublishStatus.PUBLISHED || status == PublishStatus.ERROR) {
                val versionStatus = if (status == PublishStatus.PUBLISHED) {
                    VersionBuildStatus.PUBLISHED.name
                } else {
                    VersionBuildStatus.FAILED.name
                }
                userRoot(activeUid).collection("websites").document(websiteId)
                    .collection("versions").document("v$versionNumber")
                    .update(
                        mapOf(
                            "buildStatus" to versionStatus,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()

                appendAuditLog(
                    activeUid,
                    if (status == PublishStatus.PUBLISHED) "PUBLICACAO_ONLINE" else "ERRO_PUBLICACAO",
                    websiteName,
                    errorMessage ?: "Publicado em ${publicUrl ?: "Cloud Run"}",
                    if (status == PublishStatus.PUBLISHED) AuditSeverity.SUCCESS else AuditSeverity.ERROR,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun updateWebsitePublishState(
        websiteId: String,
        status: PublishStatus,
        publicUrl: String?,
        lastError: String?,
    ) {
        val activeUid = requireUserId()
        val siteRef = userRoot(activeUid).collection("websites").document(websiteId)
        val map = mutableMapOf<String, Any>(
            "publishStatus" to status.name,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!publicUrl.isNullOrBlank()) {
            map["publicUrl"] = publicUrl.take(300)
        }
        if (!lastError.isNullOrBlank()) {
            map["lastError"] = lastError.take(500)
        } else {
            map["lastError"] = FieldValue.delete()
        }
        siteRef.update(map).await()
    }

    suspend fun addCustomDomain(
        domainName: String,
        cnameTarget: String,
        linkedWebsite: Website?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val domainId = "dom_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/domains/$domainId"
        return try {
            val activeUid = requireUserId()
            val cleanDomain = domainName.trim().lowercase()
            require(cleanDomain.length in 3..253 && cleanDomain.contains('.')) {
                "Introduz um domínio válido (ex: meusite.pt)."
            }
            val token = "siteforge-verify=${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val payload = mapOf(
                "userId" to activeUid,
                "domainName" to cleanDomain,
                "websiteId" to linkedWebsite?.id,
                "websiteName" to linkedWebsite?.name?.take(80),
                "verificationToken" to token,
                "cnameTarget" to cnameTarget.trim().ifBlank { "ghs.googlehosted.com" }.take(253),
                "ownershipVerified" to false,
                "dnsConnected" to false,
                "sslActive" to false,
                "sslStatus" to SslStatus.PENDING.name,
                "lastCheckSummary" to "Registos DNS gerados. Configura o TXT e CNAME no teu provedor.",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            userRoot(activeUid).collection("domains").document(domainId).set(payload).await()
            if (linkedWebsite != null) {
                userRoot(activeUid).collection("websites").document(linkedWebsite.id).update(
                    mapOf(
                        "customDomain" to cleanDomain,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            appendAuditLog(activeUid, "ADICIONAR_DOMINIO", cleanDomain, "Token TXT criado para verificação", AuditSeverity.INFO)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveDomainVerificationResult(
        domain: CustomDomain,
        ownershipVerified: Boolean,
        dnsConnected: Boolean,
        sslActive: Boolean,
        summary: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/domains/${domain.id}"
        return try {
            val activeUid = requireUserId()
            val sslStatus = when {
                sslActive && dnsConnected -> SslStatus.ACTIVE.name
                !sslActive && dnsConnected -> SslStatus.ERROR.name
                else -> SslStatus.PENDING.name
            }
            userRoot(activeUid).collection("domains").document(domain.id).update(
                mapOf(
                    "ownershipVerified" to ownershipVerified,
                    "dnsConnected" to dnsConnected,
                    "sslActive" to sslActive,
                    "sslStatus" to sslStatus,
                    "lastCheckedAt" to FieldValue.serverTimestamp(),
                    "lastCheckSummary" to summary.take(400),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            appendAuditLog(
                activeUid,
                "VERIFICACAO_DNS",
                domain.domainName,
                summary.take(200),
                if (ownershipVerified && dnsConnected) AuditSeverity.SUCCESS else AuditSeverity.WARNING,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun linkDomainToWebsite(
        domain: CustomDomain,
        website: Website?,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/domains/${domain.id}"
        return try {
            val activeUid = requireUserId()
            val domainUpdate = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (website != null) {
                domainUpdate["websiteId"] = website.id
                domainUpdate["websiteName"] = website.name.take(80)
            } else {
                domainUpdate["websiteId"] = FieldValue.delete()
                domainUpdate["websiteName"] = FieldValue.delete()
            }
            userRoot(activeUid).collection("domains").document(domain.id).update(domainUpdate).await()

            // Clear old website link if present
            if (!domain.websiteId.isNullOrBlank() && domain.websiteId != website?.id) {
                runCatching {
                    userRoot(activeUid).collection("websites").document(domain.websiteId).update(
                        mapOf(
                            "customDomain" to FieldValue.delete(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            if (website != null) {
                userRoot(activeUid).collection("websites").document(website.id).update(
                    mapOf(
                        "customDomain" to domain.domainName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            appendAuditLog(
                activeUid,
                "ASSOCIAR_DOMINIO",
                domain.domainName,
                if (website != null) "Associado a ${website.name}" else "Desassociado do website",
                AuditSeverity.INFO,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDomain(domain: CustomDomain): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/domains/${domain.id}"
        return try {
            val activeUid = requireUserId()
            if (!domain.websiteId.isNullOrBlank()) {
                runCatching {
                    userRoot(activeUid).collection("websites").document(domain.websiteId).update(
                        mapOf(
                            "customDomain" to FieldValue.delete(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            userRoot(activeUid).collection("domains").document(domain.id).delete().await()
            appendAuditLog(activeUid, "REMOVER_DOMINIO", domain.domainName, "Domínio removido", AuditSeverity.WARNING)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCloudInfraSettings(
        cloudRunEndpointUrl: String,
        gcpProjectId: String,
        gcsBucketName: String,
        defaultCnameTarget: String,
        maxUploadSizeMb: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uid/settings/cloud_infra"
        return try {
            val activeUid = requireUserId()
            val docRef = userRoot(activeUid).collection("settings").document("cloud_infra")
            val existing = docRef.get().await()
            val boundedMb = maxUploadSizeMb.coerceIn(1L, 200L)
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "cloudRunEndpointUrl" to cloudRunEndpointUrl.trim().take(300),
                        "gcpProjectId" to gcpProjectId.trim().take(100),
                        "gcsBucketName" to gcsBucketName.trim().take(100),
                        "defaultCnameTarget" to defaultCnameTarget.trim().ifBlank { "ghs.googlehosted.com" }.take(253),
                        "maxUploadSizeMb" to boundedMb,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to activeUid,
                        "cloudRunEndpointUrl" to cloudRunEndpointUrl.trim().take(300),
                        "gcpProjectId" to gcpProjectId.trim().take(100),
                        "gcsBucketName" to gcsBucketName.trim().take(100),
                        "defaultCnameTarget" to defaultCnameTarget.trim().ifBlank { "ghs.googlehosted.com" }.take(253),
                        "maxUploadSizeMb" to boundedMb,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            appendAuditLog(activeUid, "DEFINICOES_INFRA", "Google Cloud", "Configuração de infraestrutura guardada", AuditSeverity.SUCCESS)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun appendAuditLog(
        userId: String,
        action: String,
        targetName: String,
        details: String,
        severity: AuditSeverity,
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$userId/audit_logs/$logId"
        try {
            userRoot(userId).collection("audit_logs").document(logId).set(
                mapOf(
                    "userId" to userId,
                    "action" to action.take(80),
                    "targetName" to targetName.take(120),
                    "details" to details.take(400),
                    "severity" to severity.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }
}
