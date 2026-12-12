package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CloudInfraSettings
import com.example.data.model.CustomDomain
import com.example.data.model.DeploymentRecord
import com.example.data.model.PublishStatus
import com.example.data.model.UiState
import com.example.data.model.Website
import com.example.data.model.WebsiteVersion
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricCard
import com.example.ui.components.PublishStatusBadge
import com.example.ui.components.TechBadge
import com.example.ui.components.WebsiteCard
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimestampPt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    websitesState: UiState<List<Website>>,
    domainsState: UiState<List<CustomDomain>>,
    deploymentsState: UiState<List<DeploymentRecord>>,
    infraSettings: CloudInfraSettings?,
    publishingWebsiteId: String?,
    onNewWebsite: () -> Unit,
    onGoToWebsites: () -> Unit,
    onGoToDomains: () -> Unit,
    onGoToSettings: () -> Unit,
    onOpenWebsitePanel: (Website) -> Unit,
    onPreviewWebsite: (Website) -> Unit,
    onPublishWebsite: (Website) -> Unit,
    onUpdateWebsite: (Website) -> Unit,
    onDeleteWebsite: (Website) -> Unit,
) {
    val websites = (websitesState as? UiState.Success)?.data.orEmpty()
    val domains = (domainsState as? UiState.Success)?.data.orEmpty()
    val deployments = (deploymentsState as? UiState.Success)?.data.orEmpty()
    val publishedCount = websites.count { it.statusEnum == PublishStatus.PUBLISHED }
    val verifiedDomains = domains.count { it.ownershipVerified && it.dnsConnected }
    val totalStorage = websites.sumOf { it.storageBytes }
    val cloudConnected = !infraSettings?.cloudRunEndpointUrl.isNullOrBlank()

    var pendingDelete by remember { mutableStateOf<Website?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_banner),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Centro de Controlo Cloud",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Hospeda websites criados no Gemini ou por código próprio, com pré-visualização isolada e publicação real.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onNewWebsite,
                                modifier = Modifier.testTag("dashboard_new_website_btn"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Novo Website")
                            }
                            FilledTonalButton(onClick = onGoToDomains) {
                                Icon(Icons.Rounded.Dns, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Configurar Domínio")
                            }
                        }
                    }
                }
            }
        }

        // Cloud Backend connection status banner
        item {
            Card(
                onClick = onGoToSettings,
                colors = CardDefaults.cardColors(
                    containerColor = if (cloudConnected) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                    }
                ),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = if (cloudConnected) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (cloudConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (cloudConnected) "Backend Cloud Run Ligado" else "Backend de Publicação Não Configurado",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = if (cloudConnected) {
                                infraSettings?.cloudRunEndpointUrl.orEmpty()
                            } else {
                                "Importação e pré-visualização funcionam localmente. Configura o endpoint Cloud Run em Definições para publicar online."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = onGoToSettings) {
                        Text("Configurar")
                    }
                }
            }
        }

        // Metrics Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard(
                    title = "WEBSITES",
                    value = websites.size.toString(),
                    subtitle = "$publishedCount publicados online",
                    icon = Icons.Rounded.Web,
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    title = "DOMÍNIOS",
                    value = "$verifiedDomains/${domains.size}",
                    subtitle = "Verificados por DNS",
                    icon = Icons.Rounded.Language,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MetricCard(
                    title = "ARMAZENAMENTO",
                    value = formatBytes(totalStorage),
                    subtitle = "Projetos isolados",
                    icon = Icons.Rounded.Storage,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    title = "PUBLICAÇÕES",
                    value = deployments.size.toString(),
                    subtitle = "Histórico Cloud Build",
                    icon = Icons.Rounded.Publish,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Recent Websites Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Websites Recentes",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (websites.isNotEmpty()) {
                    TextButton(onClick = onGoToWebsites) {
                        Text("Ver todos")
                    }
                }
            }
        }

        when (websitesState) {
            UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStatePanel(
                        title = "Erro ao carregar projetos",
                        description = websitesState.message,
                    )
                }
            }
            is UiState.Success -> {
                if (websites.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.CloudUpload,
                            title = "Ainda não carregaste nenhum website",
                            description = "Importa um ficheiro ZIP ou códigos HTML/CSS/JS/React/Vite/Next.js gerados pelo Gemini para pré-visualizar e publicar.",
                            actionLabel = "Carregar Primeiro Website",
                            onAction = onNewWebsite,
                        )
                    }
                } else {
                    items(websites.take(4), key = { it.id }) { site ->
                        WebsiteCard(
                            website = site,
                            isPublishing = publishingWebsiteId == site.id,
                            onOpenPanel = { onOpenWebsitePanel(site) },
                            onPreview = { onPreviewWebsite(site) },
                            onPublish = { onPublishWebsite(site) },
                            onUpdateCode = { onUpdateWebsite(site) },
                            onDelete = { pendingDelete = site },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        DeleteWebsiteDialog(
            website = target,
            onConfirm = {
                onDeleteWebsite(target)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
fun MyWebsitesScreen(
    websitesState: UiState<List<Website>>,
    publishingWebsiteId: String?,
    onNewWebsite: () -> Unit,
    onOpenWebsitePanel: (Website) -> Unit,
    onPreviewWebsite: (Website) -> Unit,
    onPublishWebsite: (Website) -> Unit,
    onUpdateWebsite: (Website) -> Unit,
    onDeleteWebsite: (Website) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Website?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Pesquisar websites ou tecnologias...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_websites_input"),
            )
            Button(
                onClick = onNewWebsite,
                modifier = Modifier.height(52.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Novo")
            }
        }

        when (websitesState) {
            UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStatePanel(title = "Erro", description = websitesState.message)
                }
            }
            is UiState.Success -> {
                val filtered = websitesState.data.filter {
                    searchQuery.isBlank() ||
                        it.name.contains(searchQuery, ignoreCase = true) ||
                        it.detectedTechLabel.contains(searchQuery, ignoreCase = true) ||
                        (it.customDomain?.contains(searchQuery, ignoreCase = true) == true)
                }
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStatePanel(
                            title = if (searchQuery.isBlank()) "Sem websites registados" else "Nenhum resultado encontrado",
                            description = "Importa um projeto web em ZIP ou ficheiros individuais para começar.",
                            actionLabel = if (searchQuery.isBlank()) "Novo Website" else null,
                            onAction = if (searchQuery.isBlank()) onNewWebsite else null,
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filtered, key = { it.id }) { site ->
                            WebsiteCard(
                                website = site,
                                isPublishing = publishingWebsiteId == site.id,
                                onOpenPanel = { onOpenWebsitePanel(site) },
                                onPreview = { onPreviewWebsite(site) },
                                onPublish = { onPublishWebsite(site) },
                                onUpdateCode = { onUpdateWebsite(site) },
                                onDelete = { pendingDelete = site },
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        DeleteWebsiteDialog(
            website = target,
            onConfirm = {
                onDeleteWebsite(target)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebsitePanelScreen(
    website: Website,
    versionsState: UiState<List<WebsiteVersion>>,
    isPublishing: Boolean,
    onBack: () -> Unit,
    onPreview: () -> Unit,
    onPublish: (List<WebsiteVersion>) -> Unit,
    onUploadNewVersion: () -> Unit,
    onRollbackVersion: (WebsiteVersion) -> Unit,
    onOpenDomains: () -> Unit,
    onDelete: () -> Unit,
) {
    val versions = (versionsState as? UiState.Success)?.data.orEmpty()
    var showDeleteDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = website.name,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Painel de gestão independente • /${website.slug}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PublishStatusBadge(status = website.statusEnum)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.medium,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Resumo Técnico", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TechBadge(label = website.detectedTechLabel)
                        AssistChip(onClick = {}, label = { Text("Entrada: ${website.entryPoint}") })
                        AssistChip(onClick = {}, label = { Text("${website.fileCount} ficheiros") })
                        AssistChip(onClick = {}, label = { Text(formatBytes(website.storageBytes)) })
                        AssistChip(onClick = {}, label = { Text("Versão ativa: v${website.currentVersionNumber}") })
                    }

                    if (website.dependenciesSummary.isNotEmpty()) {
                        Text(
                            text = "Dependências identificadas (${website.dependenciesCount}):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            website.dependenciesSummary.take(12).forEach { dep ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = dep,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Domínio associado: ${website.customDomain ?: "Nenhum domínio ligado"}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Endereço público: ${website.publicUrl ?: "Ainda não publicado online"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (!website.publicUrl.isNullOrBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!website.lastError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Último erro: ${website.lastError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(onClick = onPreview) {
                            Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pré-visualizar")
                        }
                        Button(onClick = { onPublish(versions) }, enabled = !isPublishing) {
                            Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPublishing) "A publicar..." else "Publicar na Nuvem")
                        }
                        OutlinedButton(onClick = onUploadNewVersion) {
                            Icon(Icons.Rounded.Update, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Carregar Nova Versão")
                        }
                        OutlinedButton(onClick = onOpenDomains) {
                            Icon(Icons.Rounded.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Domínios")
                        }
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Eliminar")
                        }
                    }
                }
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Histórico de Versões & Recuperação",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }

        when (versionsState) {
            UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(versionsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                items(versions, key = { it.id }) { ver ->
                    val isActive = ver.versionNumber == website.currentVersionNumber
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Versão v${ver.versionNumber}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (isActive) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = "ATIVA",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = ver.statusEnum.labelPt,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "${ver.sourceFileName} • ${formatBytes(ver.storageBytes)} • ${ver.fileCount} ficheiros",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (ver.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = ver.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Text(
                                    text = "SHA-256: ${ver.sha256Checksum.take(16)}… • ${formatTimestampPt(ver.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!isActive) {
                                OutlinedButton(onClick = { onRollbackVersion(ver) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Recuperar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        DeleteWebsiteDialog(
            website = website,
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Composable
private fun DeleteWebsiteDialog(
    website: Website,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar '${website.name}'?") },
        text = {
            Text("Esta ação remove os ficheiros locais preservados e os metadados do projeto. Domínios ligados serão desassociados automaticamente.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
