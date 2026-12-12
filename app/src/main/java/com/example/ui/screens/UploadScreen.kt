package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Website
import com.example.ui.components.TechBadge
import com.example.ui.components.formatBytes
import com.example.ui.viewmodel.UploadDraftState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadWebsiteScreen(
    draftState: UploadDraftState,
    existingWebsite: Website?,
    maxUploadMb: Long,
    onFilesSelected: (List<Uri>) -> Unit,
    onNameChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onConfirmSave: () -> Unit,
    onClearDraft: () -> Unit,
) {
    // Zero-permission Storage Access Framework pickers (Play Policy compliant)
    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) onFilesSelected(listOf(uri))
        }
    )

    val multiFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) onFilesSelected(uris)
        }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (existingWebsite != null) {
                        "Atualizar Código: ${existingWebsite.name}"
                    } else {
                        "Novo Website & Upload de Código"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = if (existingWebsite != null) {
                        "A versão atual (v${existingWebsite.currentVersionNumber}) será preservada automaticamente para recuperação em caso de falha."
                    } else {
                        "Importa projetos ZIP ou ficheiros individuais (HTML, CSS, JS, TS, React, Next.js, Vite) gerados no Gemini ou noutras ferramentas."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Drag-and-drop / SAF upload zone
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f))
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.large,
                    )
                    .padding(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = "Selecionar Projeto ou Ficheiros Web",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Suporta .zip, .html, .css, .js, .ts, .tsx, .jsx, .json • Limite: $maxUploadMb MB • Originais preservados intactos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                            },
                            enabled = !draftState.isImporting,
                            modifier = Modifier.testTag("btn_pick_zip"),
                        ) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar Projeto ZIP")
                        }
                        FilledTonalButton(
                            onClick = {
                                multiFilePicker.launch(
                                    arrayOf("text/*", "application/javascript", "application/json", "*/*")
                                )
                            },
                            enabled = !draftState.isImporting,
                            modifier = Modifier.testTag("btn_pick_files"),
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Selecionar Ficheiros")
                        }
                    }

                    if (draftState.isImporting) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text("A extrair, analisar estrutura e verificar segurança...")
                        }
                    }
                }
            }
        }

        if (!draftState.errorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = draftState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }

        val analysis = draftState.analysis
        if (analysis != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Análise Automática Concluída", style = MaterialTheme.typography.titleLarge)
                            TechBadge(label = analysis.detectedTechLabel)
                        }

                        OutlinedTextField(
                            value = draftState.customSiteName,
                            onValueChange = onNameChange,
                            label = { Text("Nome do Website") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_website_name"),
                        )

                        OutlinedTextField(
                            value = draftState.releaseNotes,
                            onValueChange = onNotesChange,
                            label = { Text("Notas desta versão") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Ponto de entrada: ${analysis.entryPoint}", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = "Origem: ${analysis.sourceFileName} • ${analysis.fileCount} ficheiros • ${formatBytes(analysis.storageBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "SHA-256: ${analysis.sha256Checksum.take(24)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (analysis.needsCloudBuild && !analysis.hasRunnableStaticBundle) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Projeto fonte (${analysis.detectedTechLabel}): requer compilação no Cloud Build ao publicar. Podes inspecionar todos os ficheiros e dependências na plataforma.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Bundle estático pronto para pré-visualização imediata na sandbox isolada.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }
                        }

                        if (analysis.dependenciesSummary.isNotEmpty()) {
                            HorizontalDivider()
                            Text(
                                text = "Dependências (package.json - ${analysis.dependenciesCount}):",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                analysis.dependenciesSummary.forEach { dep ->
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

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (analysis.securityFindings.isEmpty()) Icons.Rounded.CheckCircle else Icons.Rounded.Security,
                                contentDescription = null,
                                tint = if (analysis.securityFindings.isEmpty()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                            )
                            Text(
                                text = if (analysis.securityFindings.isEmpty()) {
                                    "Verificação de segurança aprovada (sem binários nem padrões maliciosos)."
                                } else {
                                    "${analysis.securityFindings.size} aviso(s) de auditoria encontrados nos ficheiros."
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }

                        analysis.securityFindings.take(5).forEach { finding ->
                            Text(
                                text = "• ${finding.filePath}: ${finding.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }

                        HorizontalDivider()

                        Text(
                            text = "Estrutura extraída (${analysis.fileTreePreview.size} ficheiros):",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                analysis.fileTreePreview.take(16).forEach { path ->
                                    Text(
                                        text = path,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (analysis.fileTreePreview.size > 16) {
                                    Text(
                                        text = "… e mais ${analysis.fileTreePreview.size - 16} ficheiros",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onClearDraft,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Limpar")
                            }
                            Button(
                                onClick = onConfirmSave,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("btn_save_imported_website"),
                            ) {
                                Text(if (existingWebsite != null) "Guardar Nova Versão" else "Guardar Projeto")
                            }
                        }
                    }
                }
            }
        }
    }
}
