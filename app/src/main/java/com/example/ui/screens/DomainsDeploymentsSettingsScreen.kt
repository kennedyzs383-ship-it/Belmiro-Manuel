package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AuditLogEntry
import com.example.data.model.AuditSeverity
import com.example.data.model.CloudInfraSettings
import com.example.data.model.CustomDomain
import com.example.data.model.DeploymentRecord
import com.example.data.model.PublishStatus
import com.example.data.model.UiState
import com.example.data.model.Website
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PublishStatusBadge
import com.example.ui.components.formatTimestampPt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DomainsScreen(
    domainsState: UiState<List<CustomDomain>>,
    websites: List<Website>,
    verifyingDomainId: String?,
    onAddDomain: (String, Website?) -> Unit,
    onVerifyDomain: (CustomDomain) -> Unit,
    onLinkWebsite: (CustomDomain, Website?) -> Unit,
    onDeleteDomain: (CustomDomain) -> Unit,
) {
    var domainInput by remember { mutableStateOf("") }
    var selectedWebsiteForNew by remember { mutableStateOf<Website?>(null) }
    var showNewSiteMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Domínios Próprios & SSL", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Liga os teus próprios domínios sem necessidade de compra na plataforma. Todas as verificações TXT, CNAME/A e TLS são consultadas em tempo real.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Add Domain Form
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
                    Text("Adicionar Novo Domínio", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        label = { Text("Nome do domínio (ex: meusite.pt ou app.empresa.com)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_custom_domain"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box {
                            OutlinedButton(onClick = { showNewSiteMenu = true }) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(selectedWebsiteForNew?.name ?: "Associar website (opcional)")
                            }
                            DropdownMenu(
                                expanded = showNewSiteMenu,
                                onDismissRequest = { showNewSiteMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Nenhum por enquanto") },
                                    onClick = {
                                        selectedWebsiteForNew = null
                                        showNewSiteMenu = false
                                    },
                                )
                                websites.forEach { site ->
                                    DropdownMenuItem(
                                        text = { Text(site.name) },
                                        onClick = {
                                            selectedWebsiteForNew = site
                                            showNewSiteMenu = false
                                        },
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(1f))

                        Button(
                            onClick = {
                                if (domainInput.isNotBlank()) {
                                    onAddDomain(domainInput, selectedWebsiteForNew)
                                    domainInput = ""
                                }
                            },
                            modifier = Modifier.testTag("btn_add_domain"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Adicionar")
                        }
                    }
                }
            }
        }

        when (domainsState) {
            UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    EmptyStatePanel(title = "Erro", description = domainsState.message)
                }
            }
            is UiState.Success -> {
                if (domainsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Dns,
                            title = "Nenhum domínio configurado",
                            description = "Adiciona o teu domínio acima para gerar os registos TXT e CNAME e verificar a propagação DNS real.",
                        )
                    }
                } else {
                    items(domainsState.data, key = { it.id }) { domain ->
                        DomainCard(
                            domain = domain,
                            websites = websites,
                            isVerifying = verifyingDomainId == domain.id,
                            onVerify = { onVerifyDomain(domain) },
                            onLinkWebsite = { site -> onLinkWebsite(domain, site) },
                            onDelete = { onDeleteDomain(domain) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DomainCard(
    domain: CustomDomain,
    websites: List<Website>,
    isVerifying: Boolean,
    onVerify: () -> Unit,
    onLinkWebsite: (Website?) -> Unit,
    onDelete: () -> Unit,
) {
    var showSitePicker by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = domain.domainName,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = domain.websiteName?.let { "Associado a: $it" } ?: "Sem website associado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Remover domínio",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            // Real verification pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VerificationPill(
                    label = if (domain.ownershipVerified) "Propriedade TXT OK" else "TXT Pendente",
                    verified = domain.ownershipVerified,
                )
                VerificationPill(
                    label = if (domain.dnsConnected) "DNS Ligado" else "DNS Pendente",
                    verified = domain.dnsConnected,
                )
                VerificationPill(
                    label = domain.sslEnum.labelPt,
                    verified = domain.sslActive,
                    isSsl = true,
                )
            }

            // DNS Setup Instructions
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Instruções de Configuração DNS:", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "1. Registo TXT (Verificação):\nNome: _siteforge.${domain.domainName}\nValor: ${domain.verificationToken}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = "2. Registo CNAME (Tráfego & SSL):\nNome: ${domain.domainName}\nDestino: ${domain.cnameTarget}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }

            if (domain.lastCheckSummary.isNotBlank()) {
                Text(
                    text = "Última verificação: ${domain.lastCheckSummary}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onVerify,
                    enabled = !isVerifying,
                    modifier = Modifier.testTag("btn_verify_dns_${domain.id}"),
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("A consultar DNS...")
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verificar DNS & SSL")
                    }
                }

                Box {
                    OutlinedButton(onClick = { showSitePicker = true }) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Associar Site")
                    }
                    DropdownMenu(
                        expanded = showSitePicker,
                        onDismissRequest = { showSitePicker = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Desassociar website") },
                            onClick = {
                                onLinkWebsite(null)
                                showSitePicker = false
                            },
                        )
                        websites.forEach { site ->
                            DropdownMenuItem(
                                text = { Text(site.name) },
                                onClick = {
                                    onLinkWebsite(site)
                                    showSitePicker = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VerificationPill(
    label: String,
    verified: Boolean,
    isSsl: Boolean = false,
) {
    val bg = if (verified) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (verified) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(color = bg, shape = RoundedCornerShape(999.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = when {
                    verified && isSsl -> Icons.Rounded.Https
                    verified -> Icons.Rounded.CheckCircle
                    else -> Icons.Rounded.HourglassTop
                },
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp),
            )
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}

@Composable
fun DeploymentsScreen(
    deploymentsState: UiState<List<DeploymentRecord>>,
) {
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Publicações na Nuvem", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Acompanha o estado real de construção (Cloud Build), armazenamento isolado (Cloud Storage) e publicação (Cloud Run).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when (deploymentsState) {
            UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item { EmptyStatePanel(title = "Erro", description = deploymentsState.message) }
            }
            is UiState.Success -> {
                if (deploymentsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Public,
                            title = "Sem publicações registadas",
                            description = "Quando publicares um website com o backend Google Cloud configurado, cada execução do pipeline aparecerá aqui com logs reais.",
                        )
                    }
                } else {
                    items(deploymentsState.data, key = { it.id }) { dep ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${dep.websiteName} (v${dep.versionNumber})",
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = formatTimestampPt(dep.createdAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    PublishStatusBadge(status = dep.statusEnum)
                                }

                                if (dep.logSummary.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = dep.logSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                }

                                if (!dep.errorMessage.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = dep.errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }

                                if (!dep.publicUrl.isNullOrBlank() && dep.statusEnum == PublishStatus.PUBLISHED) {
                                    FilledTonalButton(onClick = { uriHandler.openUri(dep.publicUrl) }) {
                                        Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(dep.publicUrl)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    ownerEmail: String?,
    ownerName: String?,
    infraSettings: CloudInfraSettings?,
    auditLogsState: UiState<List<AuditLogEntry>>,
    backendHealthMessage: String?,
    onSaveSettings: (String, String, String, String, Long) -> Unit,
    onTestBackend: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    var endpointUrl by remember { mutableStateOf(infraSettings?.cloudRunEndpointUrl.orEmpty()) }
    var projectId by remember { mutableStateOf(infraSettings?.gcpProjectId.orEmpty()) }
    var bucketName by remember { mutableStateOf(infraSettings?.gcsBucketName.orEmpty()) }
    var defaultCname by remember { mutableStateOf(infraSettings?.defaultCnameTarget ?: "ghs.googlehosted.com") }
    var maxUploadMb by remember { mutableStateOf((infraSettings?.maxUploadSizeMb ?: 50L).toString()) }

    LaunchedEffect(infraSettings) {
        if (infraSettings != null) {
            endpointUrl = infraSettings.cloudRunEndpointUrl
            projectId = infraSettings.gcpProjectId
            bucketName = infraSettings.gcsBucketName
            defaultCname = infraSettings.defaultCnameTarget
            maxUploadMb = infraSettings.maxUploadSizeMb.toString()
        }
    }

    val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Definições & Infraestrutura", style = MaterialTheme.typography.headlineMedium)
        }

        // Owner session card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ownerName ?: "Proprietário SiteForge", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = ownerEmail ?: "Sessão Google ativa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("btn_sign_out"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sair")
                    }
                }
            }
        }

        // Google Cloud Run / Build / Storage connection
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
                    Text("Infraestrutura Google Cloud", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Liga o serviço backend incluído em /cloud-backend (Cloud Run + Cloud Build + Cloud Storage) para construir e publicar projetos React/Next.js/Vite/HTML online.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = endpointUrl,
                        onValueChange = { endpointUrl = it },
                        label = { Text("URL do Backend Cloud Run (HTTPS)") },
                        placeholder = { Text("https://siteforge-api-xxxxx.run.app") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_cloud_run_url"),
                    )

                    OutlinedTextField(
                        value = projectId,
                        onValueChange = { projectId = it },
                        label = { Text("ID do Projeto Google Cloud") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = bucketName,
                        onValueChange = { bucketName = it },
                        label = { Text("Bucket Google Cloud Storage") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = defaultCname,
                        onValueChange = { defaultCname = it },
                        label = { Text("Destino CNAME padrão para domínios") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = maxUploadMb,
                        onValueChange = { maxUploadMb = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Limite de tamanho por upload (MB, 1–200)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (!backendHealthMessage.isNullOrBlank()) {
                        Text(
                            text = backendHealthMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (backendHealthMessage.startsWith("Ligado")) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onTestBackend(endpointUrl) },
                            enabled = endpointUrl.isNotBlank(),
                        ) {
                            Text("Testar Ligação")
                        }
                        Button(
                            onClick = {
                                val parsedMb = maxUploadMb.toLongOrNull()?.coerceIn(1L, 200L) ?: 50L
                                onSaveSettings(endpointUrl, projectId, bucketName, defaultCname, parsedMb)
                            },
                            modifier = Modifier.testTag("btn_save_cloud_settings"),
                        ) {
                            Text("Guardar Definições")
                        }
                    }
                }
            }
        }

        // Security Audit Log
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Registos de Operações & Segurança", style = MaterialTheme.typography.titleLarge)
            }
        }

        if (logs.isEmpty()) {
            item {
                Text(
                    text = "Sem operações registadas ainda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(logs.take(20), key = { it.id }) { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${entry.action} • ${entry.targetName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = when (entry.severityEnum) {
                                    AuditSeverity.ERROR -> MaterialTheme.colorScheme.error
                                    AuditSeverity.WARNING -> MaterialTheme.colorScheme.tertiary
                                    AuditSeverity.SUCCESS -> MaterialTheme.colorScheme.secondary
                                    AuditSeverity.INFO -> MaterialTheme.colorScheme.primary
                                },
                            )
                            Text(
                                text = formatTimestampPt(entry.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = entry.details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
