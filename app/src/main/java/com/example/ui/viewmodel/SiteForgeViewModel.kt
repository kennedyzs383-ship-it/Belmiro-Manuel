package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ImportedProjectAnalysis
import com.example.data.local.ProjectStorageEngine
import com.example.data.model.AuditLogEntry
import com.example.data.model.CloudInfraSettings
import com.example.data.model.CustomDomain
import com.example.data.model.DeploymentRecord
import com.example.data.model.PublishStatus
import com.example.data.model.UiState
import com.example.data.model.Website
import com.example.data.model.WebsiteVersion
import com.example.data.network.CloudPublishClient
import com.example.data.network.DnsVerificationService
import com.example.data.repository.SiteForgeRepository
import com.example.data.repository.unwrapFirestoreException
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Locale
import java.util.UUID

sealed interface AppSection {
    data object Dashboard : AppSection
    data object NewWebsite : AppSection
    data object UploadCode : AppSection
    data object MyWebsites : AppSection
    data class WebsitePanel(val websiteId: String) : AppSection
    data class Preview(val websiteId: String) : AppSection
    data object Domains : AppSection
    data object Deployments : AppSection
    data object Settings : AppSection
}

data class UploadDraftState(
    val isImporting: Boolean = false,
    val targetWebsiteId: String? = null,
    val analysis: ImportedProjectAnalysis? = null,
    val customSiteName: String = "",
    val releaseNotes: String = "",
    val errorMessage: String? = null,
)

class SiteForgeViewModel(
    private val repository: SiteForgeRepository,
    private val storageEngine: ProjectStorageEngine,
    private val dnsService: DnsVerificationService,
    private val cloudClient: CloudPublishClient,
    private val currentUserId: String,
) : ViewModel() {

    private val _currentSection = MutableStateFlow<AppSection>(AppSection.Dashboard)
    val currentSection: StateFlow<AppSection> = _currentSection.asStateFlow()

    private val _sectionBackStack = mutableListOf<AppSection>()

    private val _uploadDraft = MutableStateFlow(UploadDraftState())
    val uploadDraft: StateFlow<UploadDraftState> = _uploadDraft.asStateFlow()

    private val _verifyingDomainId = MutableStateFlow<String?>(null)
    val verifyingDomainId: StateFlow<String?> = _verifyingDomainId.asStateFlow()

    private val _publishingWebsiteId = MutableStateFlow<String?>(null)
    val publishingWebsiteId: StateFlow<String?> = _publishingWebsiteId.asStateFlow()

    private val _backendHealthMessage = MutableStateFlow<String?>(null)
    val backendHealthMessage: StateFlow<String?> = _backendHealthMessage.asStateFlow()

    private val _showMissingBackendDialog = MutableStateFlow<Website?>(null)
    val showMissingBackendDialog: StateFlow<Website?> = _showMissingBackendDialog.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val websitesState: StateFlow<UiState<List<Website>>> = repository.observeWebsites(currentUserId)
        .map<List<Website>, UiState<List<Website>>> { UiState.Success(it) }
        .catch { error ->
            val root = error.unwrapFirestoreException()
            if (root == error && error is CancellationException) throw error
            Log.w(TAG, "Error observing websites", root)
            emit(UiState.Error(root.message ?: "Erro ao carregar websites."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val domainsState: StateFlow<UiState<List<CustomDomain>>> = repository.observeDomains(currentUserId)
        .map<List<CustomDomain>, UiState<List<CustomDomain>>> { UiState.Success(it) }
        .catch { error ->
            val root = error.unwrapFirestoreException()
            if (root == error && error is CancellationException) throw error
            Log.w(TAG, "Error observing domains", root)
            emit(UiState.Error(root.message ?: "Erro ao carregar domínios."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val deploymentsState: StateFlow<UiState<List<DeploymentRecord>>> = repository.observeDeployments(currentUserId)
        .map<List<DeploymentRecord>, UiState<List<DeploymentRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = error.unwrapFirestoreException()
            if (root == error && error is CancellationException) throw error
            Log.w(TAG, "Error observing deployments", root)
            emit(UiState.Error(root.message ?: "Erro ao carregar publicações."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> = repository.observeAuditLogs(currentUserId)
        .map<List<AuditLogEntry>, UiState<List<AuditLogEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = error.unwrapFirestoreException()
            if (root == error && error is CancellationException) throw error
            Log.w(TAG, "Error observing audit logs", root)
            emit(UiState.Error(root.message ?: "Erro ao carregar registos."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val infraSettings: StateFlow<CloudInfraSettings?> = repository.observeInfraSettings(currentUserId)
        .catch { error ->
            val root = error.unwrapFirestoreException()
            if (root == error && error is CancellationException) throw error
            Log.w(TAG, "Error observing infra settings", root)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _selectedWebsiteId = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedWebsiteVersions: StateFlow<UiState<List<WebsiteVersion>>> = _selectedWebsiteId
        .flatMapLatest { siteId ->
            if (siteId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeWebsiteVersions(currentUserId, siteId)
                    .map<List<WebsiteVersion>, UiState<List<WebsiteVersion>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = error.unwrapFirestoreException()
                        if (root == error && error is CancellationException) throw error
                        emit(UiState.Error(root.message ?: "Erro ao carregar versões."))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun navigateTo(section: AppSection) {
        val current = _currentSection.value
        if (current != section) {
            _sectionBackStack.add(current)
            if (_sectionBackStack.size > 20) _sectionBackStack.removeAt(0)
            _currentSection.value = section
            when (section) {
                is AppSection.WebsitePanel -> _selectedWebsiteId.value = section.websiteId
                is AppSection.Preview -> _selectedWebsiteId.value = section.websiteId
                else -> Unit
            }
        }
    }

    fun navigateBack(): Boolean {
        val prev = _sectionBackStack.removeLastOrNull() ?: return false
        _currentSection.value = prev
        if (prev is AppSection.WebsitePanel) {
            _selectedWebsiteId.value = prev.websiteId
        }
        return true
    }

    fun startNewUploadForWebsite(websiteId: String?) {
        _uploadDraft.value = UploadDraftState(targetWebsiteId = websiteId)
        navigateTo(if (websiteId == null) AppSection.NewWebsite else AppSection.UploadCode)
    }

    fun updateDraftName(name: String) {
        _uploadDraft.value = _uploadDraft.value.copy(customSiteName = name)
    }

    fun updateDraftNotes(notes: String) {
        _uploadDraft.value = _uploadDraft.value.copy(releaseNotes = notes)
    }

    fun clearUploadDraft() {
        _uploadDraft.value = UploadDraftState()
    }

    fun importProjectFiles(uris: List<Uri>, existingWebsite: Website? = null) {
        if (uris.isEmpty()) return
        val maxMb = infraSettings.value?.maxUploadSizeMb ?: 50L
        val targetId = existingWebsite?.id ?: "site_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val nextVersion = (existingWebsite?.currentVersionNumber ?: 0L) + 1L

        viewModelScope.launch {
            _uploadDraft.value = _uploadDraft.value.copy(
                isImporting = true,
                targetWebsiteId = existingWebsite?.id,
                errorMessage = null,
            )
            val result = storageEngine.importAndAnalyze(
                userId = currentUserId,
                websiteId = targetId,
                versionNumber = nextVersion,
                uris = uris,
                maxUploadMb = maxMb,
            )
            result.onSuccess { analysis ->
                _uploadDraft.value = _uploadDraft.value.copy(
                    isImporting = false,
                    analysis = analysis,
                    customSiteName = existingWebsite?.name ?: analysis.suggestedName,
                    releaseNotes = if (existingWebsite == null) "Versão inicial" else "Atualização v$nextVersion",
                    errorMessage = null,
                )
                _snackbarEvents.tryEmit("Projeto analisado: ${analysis.detectedTechLabel} (${analysis.fileCount} ficheiros)")
            }.onFailure { err ->
                _uploadDraft.value = _uploadDraft.value.copy(
                    isImporting = false,
                    errorMessage = err.localizedMessage ?: "Falha ao importar ficheiros.",
                )
            }
        }
    }

    fun confirmSaveImportedProject(existingWebsite: Website? = null) {
        val draft = _uploadDraft.value
        val analysis = draft.analysis ?: return
        val cleanName = draft.customSiteName.trim().ifBlank { analysis.suggestedName }.take(80)
        val notes = draft.releaseNotes.trim().take(300)

        viewModelScope.launch {
            if (existingWebsite == null) {
                val extractedFolder = analysis.extractedPath
                // Pattern: siteforge_vault/<uid>/<websiteId>/v1/workspace
                val parts = extractedFolder.split('/')
                val websiteId = parts.getOrNull(2) ?: "site_${UUID.randomUUID().toString().replace("-", "").take(14)}"
                val slug = cleanName.lowercase(Locale.ROOT)
                    .replace(Regex("[^a-z0-9]+"), "-")
                    .trim('-')
                    .ifBlank { "website" }
                    .take(60)

                val newSite = Website(
                    id = websiteId,
                    userId = currentUserId,
                    name = cleanName,
                    slug = slug,
                    detectedTech = analysis.detectedTech.name,
                    detectedTechLabel = analysis.detectedTechLabel,
                    entryPoint = analysis.entryPoint,
                    packageName = analysis.packageName,
                    dependenciesCount = analysis.dependenciesCount.toLong(),
                    dependenciesSummary = analysis.dependenciesSummary,
                    storageBytes = analysis.storageBytes,
                    fileCount = analysis.fileCount.toLong(),
                    currentVersionNumber = 1L,
                    publishStatus = PublishStatus.DRAFT.name,
                    localSandboxPath = analysis.previewRootRelativePath,
                    hasRunnableStaticBundle = analysis.hasRunnableStaticBundle,
                )
                val v1 = WebsiteVersion(
                    userId = currentUserId,
                    websiteId = websiteId,
                    versionNumber = 1L,
                    sourceFileName = analysis.sourceFileName,
                    sourceKind = analysis.sourceKind,
                    detectedTechLabel = analysis.detectedTechLabel,
                    entryPoint = analysis.entryPoint,
                    storageBytes = analysis.storageBytes,
                    fileCount = analysis.fileCount.toLong(),
                    sha256Checksum = analysis.sha256Checksum,
                    releaseNotes = notes,
                    preservedOriginalPath = analysis.preservedOriginalPath,
                    extractedPath = analysis.extractedPath,
                )
                repository.createWebsiteWithInitialVersion(websiteId, newSite, v1)
                    .onSuccess {
                        _uploadDraft.value = UploadDraftState()
                        _snackbarEvents.tryEmit("Website '$cleanName' guardado com sucesso!")
                        navigateTo(AppSection.WebsitePanel(websiteId))
                    }
                    .onFailure { err ->
                        _uploadDraft.value = _uploadDraft.value.copy(
                            errorMessage = err.localizedMessage ?: "Erro ao guardar website."
                        )
                    }
            } else {
                val newVerNum = existingWebsite.currentVersionNumber + 1L
                val updatedSite = existingWebsite.copy(
                    name = cleanName,
                    detectedTech = analysis.detectedTech.name,
                    detectedTechLabel = analysis.detectedTechLabel,
                    entryPoint = analysis.entryPoint,
                    packageName = analysis.packageName,
                    dependenciesCount = analysis.dependenciesCount.toLong(),
                    dependenciesSummary = analysis.dependenciesSummary,
                    storageBytes = analysis.storageBytes,
                    fileCount = analysis.fileCount.toLong(),
                    localSandboxPath = analysis.previewRootRelativePath,
                    hasRunnableStaticBundle = analysis.hasRunnableStaticBundle,
                )
                val newVer = WebsiteVersion(
                    userId = currentUserId,
                    websiteId = existingWebsite.id,
                    versionNumber = newVerNum,
                    sourceFileName = analysis.sourceFileName,
                    sourceKind = analysis.sourceKind,
                    detectedTechLabel = analysis.detectedTechLabel,
                    entryPoint = analysis.entryPoint,
                    storageBytes = analysis.storageBytes,
                    fileCount = analysis.fileCount.toLong(),
                    sha256Checksum = analysis.sha256Checksum,
                    releaseNotes = notes,
                    preservedOriginalPath = analysis.preservedOriginalPath,
                    extractedPath = analysis.extractedPath,
                )
                repository.addWebsiteVersionUpdate(updatedSite, newVer)
                    .onSuccess {
                        _uploadDraft.value = UploadDraftState()
                        _snackbarEvents.tryEmit("Versão v$newVerNum guardada! Versão anterior preservada.")
                        navigateTo(AppSection.WebsitePanel(existingWebsite.id))
                    }
                    .onFailure { err ->
                        _uploadDraft.value = _uploadDraft.value.copy(
                            errorMessage = err.localizedMessage ?: "Erro ao atualizar versão."
                        )
                    }
            }
        }
    }

    fun rollbackToVersion(website: Website, targetVersion: WebsiteVersion) {
        viewModelScope.launch {
            repository.rollbackWebsiteVersion(website, targetVersion)
                .onSuccess {
                    _snackbarEvents.tryEmit("Recuperado para a versão v${targetVersion.versionNumber}")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit("Erro na recuperação: ${err.localizedMessage}")
                }
        }
    }

    fun deleteWebsite(website: Website) {
        viewModelScope.launch {
            repository.deleteWebsite(website)
                .onSuccess {
                    storageEngine.deleteWebsiteFiles(currentUserId, website.id)
                    _snackbarEvents.tryEmit("Website '${website.name}' eliminado.")
                    if (_currentSection.value is AppSection.WebsitePanel || _currentSection.value is AppSection.Preview) {
                        navigateTo(AppSection.MyWebsites)
                    }
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit("Erro ao eliminar: ${err.localizedMessage}")
                }
        }
    }

    fun dismissMissingBackendDialog() {
        _showMissingBackendDialog.value = null
    }

    fun publishWebsite(website: Website, versions: List<WebsiteVersion>) {
        val settings = infraSettings.value
        val endpoint = settings?.cloudRunEndpointUrl?.trim().orEmpty()
        if (endpoint.isBlank()) {
            _showMissingBackendDialog.value = website
            return
        }

        val activeVersion = versions.firstOrNull { it.versionNumber == website.currentVersionNumber }
            ?: WebsiteVersion(
                userId = currentUserId,
                websiteId = website.id,
                versionNumber = website.currentVersionNumber,
                preservedOriginalPath = "siteforge_vault/$currentUserId/${website.id}/v${website.currentVersionNumber}/original",
                extractedPath = website.localSandboxPath,
            )

        viewModelScope.launch {
            _publishingWebsiteId.value = website.id
            val deploymentId = "dep_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val tempZip = File.createTempFile("siteforge_pub_", ".zip")

            try {
                val createRes = repository.createDeployment(
                    deploymentId = deploymentId,
                    website = website,
                    initialLog = "1/4 A preparar bundle v${website.currentVersionNumber} para Cloud Run ($endpoint)...",
                )
                if (createRes.isFailure) {
                    _snackbarEvents.tryEmit("Erro ao iniciar registo de publicação.")
                    return@launch
                }

                val bundleFile = storageEngine.resolveOriginalZipOrBundle(
                    preservedOriginalRelPath = activeVersion.preservedOriginalPath,
                    extractedRelPath = activeVersion.extractedPath.ifBlank { website.localSandboxPath },
                    tempZipOut = tempZip,
                ) ?: run {
                    repository.updateDeploymentAndWebsiteState(
                        deploymentId = deploymentId,
                        websiteId = website.id,
                        websiteName = website.name,
                        versionNumber = website.currentVersionNumber,
                        status = PublishStatus.ERROR,
                        publicUrl = null,
                        logSummary = "Ficheiros locais do projeto não encontrados neste dispositivo.",
                        errorMessage = "Ficheiros de origem não encontrados na sandbox.",
                    )
                    return@launch
                }

                val idToken = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                if (idToken.isNullOrBlank()) {
                    repository.updateDeploymentAndWebsiteState(
                        deploymentId = deploymentId,
                        websiteId = website.id,
                        websiteName = website.name,
                        versionNumber = website.currentVersionNumber,
                        status = PublishStatus.ERROR,
                        publicUrl = null,
                        logSummary = "Falha de autenticação Firebase ID Token.",
                        errorMessage = "Sessão inválida. Inicia sessão novamente.",
                    )
                    return@launch
                }

                repository.updateDeploymentAndWebsiteState(
                    deploymentId = deploymentId,
                    websiteId = website.id,
                    websiteName = website.name,
                    versionNumber = website.currentVersionNumber,
                    status = PublishStatus.BUILDING,
                    publicUrl = null,
                    logSummary = "2/4 A enviar código autenticado e a iniciar construção no Cloud Build...",
                    errorMessage = null,
                )

                val submitRes = cloudClient.submitPublishJob(
                    endpointUrl = endpoint,
                    firebaseIdToken = idToken,
                    websiteId = website.id,
                    websiteName = website.name,
                    slug = website.slug,
                    versionNumber = website.currentVersionNumber,
                    detectedTech = website.detectedTech,
                    customDomain = website.customDomain,
                    archiveZipFile = bundleFile,
                )

                if (submitRes.isFailure) {
                    val errText = submitRes.exceptionOrNull()?.localizedMessage ?: "Falha na ligação ao Cloud Run."
                    repository.updateDeploymentAndWebsiteState(
                        deploymentId = deploymentId,
                        websiteId = website.id,
                        websiteName = website.name,
                        versionNumber = website.currentVersionNumber,
                        status = PublishStatus.ERROR,
                        publicUrl = null,
                        logSummary = "Erro ao contactar backend Cloud Run: $errText",
                        errorMessage = errText,
                    )
                    _snackbarEvents.tryEmit("Erro na publicação: $errText")
                    return@launch
                }

                var latest = submitRes.getOrThrow()
                val remoteDepId = latest.deploymentId.ifBlank { deploymentId }

                // Poll remote Cloud Build / Cloud Storage publishing pipeline
                var attempts = 0
                while (latest.status in listOf("PREPARING", "BUILDING", "PUBLISHING") && attempts < 30) {
                    val mappedStatus = PublishStatus.fromRaw(latest.status)
                    repository.updateDeploymentAndWebsiteState(
                        deploymentId = deploymentId,
                        websiteId = website.id,
                        websiteName = website.name,
                        versionNumber = website.currentVersionNumber,
                        status = mappedStatus,
                        publicUrl = latest.publicUrl,
                        logSummary = latest.logSummary,
                        errorMessage = null,
                    )
                    delay(2500L)
                    attempts++
                    val pollRes = cloudClient.pollDeploymentStatus(endpoint, idToken, remoteDepId)
                    if (pollRes.isSuccess) {
                        latest = pollRes.getOrThrow()
                    }
                }

                val finalStatus = if (latest.status == "PUBLISHED" && !latest.publicUrl.isNullOrBlank()) {
                    PublishStatus.PUBLISHED
                } else {
                    PublishStatus.ERROR
                }
                repository.updateDeploymentAndWebsiteState(
                    deploymentId = deploymentId,
                    websiteId = website.id,
                    websiteName = website.name,
                    versionNumber = website.currentVersionNumber,
                    status = finalStatus,
                    publicUrl = latest.publicUrl,
                    logSummary = latest.logSummary,
                    errorMessage = if (finalStatus == PublishStatus.ERROR) {
                        latest.errorMessage ?: "O backend não devolveu um endereço público ativo."
                    } else null,
                )
                _snackbarEvents.tryEmit(
                    if (finalStatus == PublishStatus.PUBLISHED) {
                        "Publicado na nuvem: ${latest.publicUrl}"
                    } else {
                        "Publicação falhou: ${latest.errorMessage ?: "Erro no build"}"
                    }
                )
            } finally {
                tempZip.delete()
                _publishingWebsiteId.value = null
            }
        }
    }

    fun addDomain(domainName: String, website: Website?) {
        val defaultTarget = infraSettings.value?.defaultCnameTarget ?: "ghs.googlehosted.com"
        viewModelScope.launch {
            repository.addCustomDomain(domainName, defaultTarget, website)
                .onSuccess { _snackbarEvents.tryEmit("Domínio adicionado. Configura os registos DNS indicados.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Domínio inválido.") }
        }
    }

    fun verifyDomainLive(domain: CustomDomain) {
        viewModelScope.launch {
            _verifyingDomainId.value = domain.id
            try {
                val res = dnsService.verifyDomainLive(
                    domainName = domain.domainName,
                    expectedTxtToken = domain.verificationToken,
                    expectedCnameTarget = domain.cnameTarget,
                )
                repository.saveDomainVerificationResult(
                    domain = domain,
                    ownershipVerified = res.ownershipVerified,
                    dnsConnected = res.dnsConnected,
                    sslActive = res.sslActive,
                    summary = res.summary,
                )
                _snackbarEvents.tryEmit("Verificação DNS concluída para ${domain.domainName}")
            } finally {
                _verifyingDomainId.value = null
            }
        }
    }

    fun linkDomainToWebsite(domain: CustomDomain, website: Website?) {
        viewModelScope.launch {
            repository.linkDomainToWebsite(domain, website)
                .onSuccess {
                    _snackbarEvents.tryEmit(
                        if (website != null) "${domain.domainName} ligado a ${website.name}"
                        else "${domain.domainName} desassociado"
                    )
                }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Erro ao associar domínio.") }
        }
    }

    fun deleteDomain(domain: CustomDomain) {
        viewModelScope.launch {
            repository.deleteDomain(domain)
                .onSuccess { _snackbarEvents.tryEmit("Domínio removido.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Erro ao remover domínio.") }
        }
    }

    fun saveCloudSettings(
        endpointUrl: String,
        projectId: String,
        bucketName: String,
        defaultCname: String,
        maxUploadMb: Long,
    ) {
        viewModelScope.launch {
            repository.saveCloudInfraSettings(endpointUrl, projectId, bucketName, defaultCname, maxUploadMb)
                .onSuccess { _snackbarEvents.tryEmit("Definições de nuvem guardadas.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Erro ao guardar definições.") }
        }
    }

    fun testBackendConnection(endpointUrl: String) {
        viewModelScope.launch {
            _backendHealthMessage.value = "A verificar ligação..."
            cloudClient.checkBackendHealth(endpointUrl)
                .onSuccess { msg -> _backendHealthMessage.value = "Ligado: $msg" }
                .onFailure { err -> _backendHealthMessage.value = "Erro: ${err.localizedMessage}" }
        }
    }

    fun getSandboxDir(relativePath: String): File? = storageEngine.resolveSandboxDirectory(relativePath)

    fun getSandboxFiles(relativePath: String): List<String> = storageEngine.listSandboxFiles(relativePath)

    companion object {
        private const val TAG = "SiteForgeVM"
    }
}
