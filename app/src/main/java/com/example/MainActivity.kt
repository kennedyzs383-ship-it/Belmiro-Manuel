package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.ProjectStorageEngine
import com.example.data.model.UiState
import com.example.data.network.CloudPublishClient
import com.example.data.network.DnsVerificationService
import com.example.data.repository.SiteForgeRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutOwner
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeploymentsScreen
import com.example.ui.screens.DomainsScreen
import com.example.ui.screens.MyWebsitesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UploadWebsiteScreen
import com.example.ui.screens.WebsitePanelScreen
import com.example.ui.screens.WebsitePreviewScreen
import com.example.ui.theme.SiteForgeTheme
import com.example.ui.viewmodel.AppSection
import com.example.ui.viewmodel.SiteForgeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SiteForgeTheme {
                SiteForgeRoot()
            }
        }
    }
}

@Composable
private fun SiteForgeRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: SiteForgeViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        SiteForgeViewModel(
                            repository = SiteForgeRepository(db),
                            storageEngine = ProjectStorageEngine(app),
                            dnsService = DnsVerificationService(),
                            cloudClient = CloudPublishClient(),
                            currentUserId = uid,
                        )
                    }
                }
            )
            SiteForgeShell(
                ownerEmail = user.email,
                ownerName = user.displayName,
                viewModel = viewModel,
            )
        }
    }
}

private data class NavMenuItem(
    val title: String,
    val icon: ImageVector,
    val section: AppSection,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SiteForgeShell(
    ownerEmail: String?,
    ownerName: String?,
    viewModel: SiteForgeViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val currentSection by viewModel.currentSection.collectAsStateWithLifecycle()
    val websitesState by viewModel.websitesState.collectAsStateWithLifecycle()
    val domainsState by viewModel.domainsState.collectAsStateWithLifecycle()
    val deploymentsState by viewModel.deploymentsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val infraSettings by viewModel.infraSettings.collectAsStateWithLifecycle()
    val uploadDraft by viewModel.uploadDraft.collectAsStateWithLifecycle()
    val selectedVersions by viewModel.selectedWebsiteVersions.collectAsStateWithLifecycle()
    val verifyingDomainId by viewModel.verifyingDomainId.collectAsStateWithLifecycle()
    val publishingWebsiteId by viewModel.publishingWebsiteId.collectAsStateWithLifecycle()
    val backendHealthMessage by viewModel.backendHealthMessage.collectAsStateWithLifecycle()
    val missingBackendTarget by viewModel.showMissingBackendDialog.collectAsStateWithLifecycle()

    var isPreviewFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(currentSection) {
        if (currentSection !is AppSection.Preview) {
            isPreviewFullscreen = false
        }
    }

    BackHandler(enabled = currentSection != AppSection.Dashboard) {
        if (isPreviewFullscreen) {
            isPreviewFullscreen = false
        } else if (!viewModel.navigateBack()) {
            viewModel.navigateTo(AppSection.Dashboard)
        }
    }

    val websitesList = (websitesState as? UiState.Success)?.data.orEmpty()
    val sidebarItems = remember {
        listOf(
            NavMenuItem("Dashboard", Icons.Rounded.Dashboard, AppSection.Dashboard),
            NavMenuItem("Novo Website", Icons.Rounded.AddCircleOutline, AppSection.NewWebsite),
            NavMenuItem("Upload de Código", Icons.Rounded.CloudUpload, AppSection.UploadCode),
            NavMenuItem("Meus Websites", Icons.Rounded.Web, AppSection.MyWebsites),
            NavMenuItem("Domínios", Icons.Rounded.Dns, AppSection.Domains),
            NavMenuItem("Publicações", Icons.Rounded.RocketLaunch, AppSection.Deployments),
            NavMenuItem("Definições", Icons.Rounded.Settings, AppSection.Settings),
        )
    }

    val bottomNavItems = remember {
        listOf(
            NavMenuItem("Dashboard", Icons.Rounded.Dashboard, AppSection.Dashboard),
            NavMenuItem("Websites", Icons.Rounded.Web, AppSection.MyWebsites),
            NavMenuItem("Upload", Icons.Rounded.CloudUpload, AppSection.NewWebsite),
            NavMenuItem("Domínios", Icons.Rounded.Dns, AppSection.Domains),
            NavMenuItem("Definições", Icons.Rounded.Settings, AppSection.Settings),
        )
    }

    val activeTitle = when (currentSection) {
        AppSection.Dashboard -> "SiteForge Cloud"
        AppSection.NewWebsite -> "Novo Website"
        AppSection.UploadCode -> "Upload de Código"
        AppSection.MyWebsites -> "Meus Websites"
        is AppSection.WebsitePanel -> "Painel do Website"
        is AppSection.Preview -> "Pré-visualização"
        AppSection.Domains -> "Domínios Próprios"
        AppSection.Deployments -> "Publicações"
        AppSection.Settings -> "Definições"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp
        val isMedium = maxWidth in 600.dp..839.dp

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (!isPreviewFullscreen && currentSection !is AppSection.Preview) {
                        TopAppBar(
                            title = { Text(activeTitle) },
                            navigationIcon = {
                                if (!isExpanded && !isMedium) {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Rounded.Menu, contentDescription = "Abrir menu lateral")
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && !isMedium && !isPreviewFullscreen && currentSection !is AppSection.Preview) {
                        NavigationBar {
                            bottomNavItems.forEach { item ->
                                val selected = currentSection == item.section ||
                                    (item.section == AppSection.MyWebsites && currentSection is AppSection.WebsitePanel) ||
                                    (item.section == AppSection.NewWebsite && currentSection == AppSection.UploadCode)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (item.section == AppSection.NewWebsite) {
                                            viewModel.startNewUploadForWebsite(null)
                                        } else {
                                            viewModel.navigateTo(item.section)
                                        }
                                    },
                                    icon = { Icon(item.icon, contentDescription = item.title) },
                                    label = { Text(item.title, maxLines = 1) },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isMedium && !isPreviewFullscreen) {
                        NavigationRail {
                            sidebarItems.forEach { item ->
                                NavigationRailItem(
                                    selected = currentSection == item.section,
                                    onClick = {
                                        if (item.section == AppSection.NewWebsite) {
                                            viewModel.startNewUploadForWebsite(null)
                                        } else {
                                            viewModel.navigateTo(item.section)
                                        }
                                    },
                                    icon = { Icon(item.icon, contentDescription = item.title) },
                                    label = { Text(item.title, maxLines = 1) },
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (val section = currentSection) {
                            AppSection.Dashboard -> DashboardScreen(
                                websitesState = websitesState,
                                domainsState = domainsState,
                                deploymentsState = deploymentsState,
                                infraSettings = infraSettings,
                                publishingWebsiteId = publishingWebsiteId,
                                onNewWebsite = { viewModel.startNewUploadForWebsite(null) },
                                onGoToWebsites = { viewModel.navigateTo(AppSection.MyWebsites) },
                                onGoToDomains = { viewModel.navigateTo(AppSection.Domains) },
                                onGoToSettings = { viewModel.navigateTo(AppSection.Settings) },
                                onOpenWebsitePanel = { site -> viewModel.navigateTo(AppSection.WebsitePanel(site.id)) },
                                onPreviewWebsite = { site -> viewModel.navigateTo(AppSection.Preview(site.id)) },
                                onPublishWebsite = { site ->
                                    val versions = if (selectedVersions is UiState.Success) {
                                        (selectedVersions as UiState.Success).data
                                    } else emptyList()
                                    viewModel.publishWebsite(site, versions)
                                },
                                onUpdateWebsite = { site -> viewModel.startNewUploadForWebsite(site.id) },
                                onDeleteWebsite = { site -> viewModel.deleteWebsite(site) },
                            )

                            AppSection.NewWebsite, AppSection.UploadCode -> {
                                val targetSite = uploadDraft.targetWebsiteId?.let { tid ->
                                    websitesList.firstOrNull { it.id == tid }
                                }
                                UploadWebsiteScreen(
                                    draftState = uploadDraft,
                                    existingWebsite = targetSite,
                                    maxUploadMb = infraSettings?.maxUploadSizeMb ?: 50L,
                                    onFilesSelected = { uris -> viewModel.importProjectFiles(uris, targetSite) },
                                    onNameChange = viewModel::updateDraftName,
                                    onNotesChange = viewModel::updateDraftNotes,
                                    onConfirmSave = { viewModel.confirmSaveImportedProject(targetSite) },
                                    onClearDraft = viewModel::clearUploadDraft,
                                )
                            }

                            AppSection.MyWebsites -> MyWebsitesScreen(
                                websitesState = websitesState,
                                publishingWebsiteId = publishingWebsiteId,
                                onNewWebsite = { viewModel.startNewUploadForWebsite(null) },
                                onOpenWebsitePanel = { site -> viewModel.navigateTo(AppSection.WebsitePanel(site.id)) },
                                onPreviewWebsite = { site -> viewModel.navigateTo(AppSection.Preview(site.id)) },
                                onPublishWebsite = { site -> viewModel.publishWebsite(site, emptyList()) },
                                onUpdateWebsite = { site -> viewModel.startNewUploadForWebsite(site.id) },
                                onDeleteWebsite = { site -> viewModel.deleteWebsite(site) },
                            )

                            is AppSection.WebsitePanel -> {
                                val site = websitesList.firstOrNull { it.id == section.websiteId }
                                if (site == null) {
                                    LaunchedEffect(Unit) { viewModel.navigateTo(AppSection.MyWebsites) }
                                } else {
                                    WebsitePanelScreen(
                                        website = site,
                                        versionsState = selectedVersions,
                                        isPublishing = publishingWebsiteId == site.id,
                                        onBack = {
                                            if (!viewModel.navigateBack()) viewModel.navigateTo(AppSection.MyWebsites)
                                        },
                                        onPreview = { viewModel.navigateTo(AppSection.Preview(site.id)) },
                                        onPublish = { vers -> viewModel.publishWebsite(site, vers) },
                                        onUploadNewVersion = { viewModel.startNewUploadForWebsite(site.id) },
                                        onRollbackVersion = { ver -> viewModel.rollbackToVersion(site, ver) },
                                        onOpenDomains = { viewModel.navigateTo(AppSection.Domains) },
                                        onDelete = { viewModel.deleteWebsite(site) },
                                    )
                                }
                            }

                            is AppSection.Preview -> {
                                val site = websitesList.firstOrNull { it.id == section.websiteId }
                                if (site == null) {
                                    LaunchedEffect(Unit) { viewModel.navigateTo(AppSection.MyWebsites) }
                                } else {
                                    val sandboxDir = remember(site.localSandboxPath) {
                                        viewModel.getSandboxDir(site.localSandboxPath)
                                    }
                                    val sandboxFiles = remember(site.localSandboxPath) {
                                        viewModel.getSandboxFiles(site.localSandboxPath)
                                    }
                                    WebsitePreviewScreen(
                                        website = site,
                                        sandboxDir = sandboxDir,
                                        sandboxFiles = sandboxFiles,
                                        isFullscreen = isPreviewFullscreen,
                                        onToggleFullscreen = { isPreviewFullscreen = !isPreviewFullscreen },
                                        onBackToPanel = {
                                            isPreviewFullscreen = false
                                            viewModel.navigateTo(AppSection.WebsitePanel(site.id))
                                        },
                                    )
                                }
                            }

                            AppSection.Domains -> DomainsScreen(
                                domainsState = domainsState,
                                websites = websitesList,
                                verifyingDomainId = verifyingDomainId,
                                onAddDomain = viewModel::addDomain,
                                onVerifyDomain = viewModel::verifyDomainLive,
                                onLinkWebsite = viewModel::linkDomainToWebsite,
                                onDeleteDomain = viewModel::deleteDomain,
                            )

                            AppSection.Deployments -> DeploymentsScreen(
                                deploymentsState = deploymentsState,
                            )

                            AppSection.Settings -> SettingsScreen(
                                ownerEmail = ownerEmail,
                                ownerName = ownerName,
                                infraSettings = infraSettings,
                                auditLogsState = auditLogsState,
                                backendHealthMessage = backendHealthMessage,
                                onSaveSettings = viewModel::saveCloudSettings,
                                onTestBackend = viewModel::testBackendConnection,
                                onSignOut = {
                                    signOutOwner(credentialManager, scope)
                                },
                            )
                        }
                    }
                }
            }
        }

        if (isExpanded && !isPreviewFullscreen) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(modifier = Modifier.width(260.dp)) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "SiteForge Cloud",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(8.dp))
                        sidebarItems.forEach { item ->
                            NavigationDrawerItem(
                                label = { Text(item.title) },
                                icon = { Icon(item.icon, contentDescription = null) },
                                selected = currentSection == item.section,
                                onClick = {
                                    if (item.section == AppSection.NewWebsite) {
                                        viewModel.startNewUploadForWebsite(null)
                                    } else {
                                        viewModel.navigateTo(item.section)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }
                    }
                },
                content = mainContent,
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = !isPreviewFullscreen && currentSection !is AppSection.Preview,
                drawerContent = {
                    ModalDrawerSheet {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "SiteForge Cloud",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        )
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(8.dp))
                        sidebarItems.forEach { item ->
                            NavigationDrawerItem(
                                label = { Text(item.title) },
                                icon = { Icon(item.icon, contentDescription = null) },
                                selected = currentSection == item.section,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    if (item.section == AppSection.NewWebsite) {
                                        viewModel.startNewUploadForWebsite(null)
                                    } else {
                                        viewModel.navigateTo(item.section)
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }
                    }
                },
                content = mainContent,
            )
        }
    }

    missingBackendTarget?.let { site ->
        AlertDialog(
            onDismissRequest = viewModel::dismissMissingBackendDialog,
            icon = { Icon(Icons.Rounded.Public, contentDescription = null) },
            title = { Text("Backend Cloud Run Necessário") },
            text = {
                Text(
                    "Para publicar '${site.name}' realmente online e obter um URL público com SSL, configura o endpoint do teu serviço Google Cloud Run (código completo disponível em /cloud-backend) nas Definições. A plataforma nunca marca um website como publicado sem ligação real."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissMissingBackendDialog()
                        viewModel.navigateTo(AppSection.Settings)
                    }
                ) {
                    Text("Ir para Definições")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissMissingBackendDialog) {
                    Text("Fechar")
                }
            },
        )
    }
}
