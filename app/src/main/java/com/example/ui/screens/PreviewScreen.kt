package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.MimeTypeMap
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.Website
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.util.Locale

private enum class PreviewViewport { MOBILE, DESKTOP }
private enum class PreviewTab { RENDER, CODE_INSPECTOR }

@Composable
fun WebsitePreviewScreen(
    website: Website,
    sandboxDir: File?,
    sandboxFiles: List<String>,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBackToPanel: () -> Unit,
) {
    var viewport by remember { mutableStateOf(PreviewViewport.MOBILE) }
    var activeTab by remember {
        mutableStateOf(
            if (website.hasRunnableStaticBundle && sandboxDir != null) PreviewTab.RENDER else PreviewTab.CODE_INSPECTOR
        )
    }
    var currentVirtualUrl by remember { mutableStateOf("https://preview.siteforge.local/${website.entryPoint.substringAfterLast('/')}") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var selectedInspectFile by remember { mutableStateOf(sandboxFiles.firstOrNull()) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Preview Toolbar
        if (!isFullscreen) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = onBackToPanel,
                            modifier = Modifier.testTag("btn_preview_back_panel"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar ao painel")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = website.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Sandbox Isolada • v${website.currentVersionNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("btn_preview_fullscreen"),
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = "Ecrã completo")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = activeTab == PreviewTab.RENDER,
                                onClick = { activeTab = PreviewTab.RENDER },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                icon = { Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            ) {
                                Text("Site")
                            }
                            SegmentedButton(
                                selected = activeTab == PreviewTab.CODE_INSPECTOR,
                                onClick = { activeTab = PreviewTab.CODE_INSPECTOR },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                icon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            ) {
                                Text("Ficheiros")
                            }
                        }

                        if (activeTab == PreviewTab.RENDER) {
                            SingleChoiceSegmentedButtonRow {
                                SegmentedButton(
                                    selected = viewport == PreviewViewport.MOBILE,
                                    onClick = { viewport = PreviewViewport.MOBILE },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    modifier = Modifier.testTag("btn_viewport_mobile"),
                                ) {
                                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = "Telemóvel", modifier = Modifier.size(16.dp))
                                }
                                SegmentedButton(
                                    selected = viewport == PreviewViewport.DESKTOP,
                                    onClick = { viewport = PreviewViewport.DESKTOP },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    modifier = Modifier.testTag("btn_viewport_desktop"),
                                ) {
                                    Icon(Icons.Rounded.Computer, contentDescription = "Computador", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (activeTab == PreviewTab.RENDER) {
                        // Browser Navigation Bar
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { webViewRef?.goBack() },
                                    enabled = canGoBack,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Página anterior", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { webViewRef?.goForward() },
                                    enabled = canGoForward,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Página seguinte", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { webViewRef?.reload() },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Recarregar", modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = currentVirtualUrl.removePrefix("https://"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
        }

        // Main Preview Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (activeTab == PreviewTab.RENDER) {
                if (sandboxDir == null) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Ficheiros da sandbox local não encontrados neste dispositivo. Carrega uma nova versão ou volta ao painel.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (!website.hasRunnableStaticBundle) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Este projeto (${website.detectedTechLabel}) contém código-fonte por compilar. A compilação completa corre no Cloud Build ao publicar; abaixo vês a resposta estática do ponto de entrada.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(if (isFullscreen) 0.dp else 10.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            val containerModifier = when (viewport) {
                                PreviewViewport.MOBILE -> Modifier
                                    .width(390.dp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(if (isFullscreen) 0.dp else 18.dp))
                                    .border(
                                        width = if (isFullscreen) 0.dp else 1.dp,
                                        color = MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(if (isFullscreen) 0.dp else 18.dp),
                                    )
                                PreviewViewport.DESKTOP -> Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(if (isFullscreen) 0.dp else 12.dp))
                                    .border(
                                        width = if (isFullscreen) 0.dp else 1.dp,
                                        color = MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(if (isFullscreen) 0.dp else 12.dp),
                                    )
                            }

                            Box(modifier = containerModifier) {
                                IsolatedProjectWebView(
                                    sandboxDir = sandboxDir,
                                    entryHtmlFile = resolveEntryHtml(sandboxDir, website.entryPoint),
                                    isDesktopMode = viewport == PreviewViewport.DESKTOP,
                                    onUrlChanged = { url, back, forward ->
                                        currentVirtualUrl = url
                                        canGoBack = back
                                        canGoForward = forward
                                    },
                                    onWebViewCreated = { webViewRef = it },
                                )
                            }
                        }
                    }
                }
            } else {
                // Code / Structure Inspector Tab
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Card(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            items(sandboxFiles) { relPath ->
                                val selected = relPath == selectedInspectFile
                                Surface(
                                    onClick = { selectedInspectFile = relPath },
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = relPath,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    Card(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    ) {
                        val fileContent = remember(selectedInspectFile, sandboxDir) {
                            val rel = selectedInspectFile ?: return@remember "Seleciona um ficheiro."
                            val dir = sandboxDir ?: return@remember "Sandbox indisponível."
                            val target = File(dir, rel)
                            if (!target.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
                                "Acesso bloqueado fora da sandbox."
                            } else if (!target.exists() || target.length() > 512_000L) {
                                "Ficheiro binário ou superior a 512 KB."
                            } else {
                                runCatching { target.readText() }.getOrDefault("Erro ao ler ficheiro.")
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp),
                        ) {
                            Text(
                                text = fileContent,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (isFullscreen) {
                FilledTonalButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .testTag("btn_exit_fullscreen"),
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sair Ecrã Completo")
                }
            }
        }
    }
}

private fun resolveEntryHtml(sandboxDir: File, entryPoint: String): String {
    val normalized = entryPoint.substringAfterLast('/')
    if (File(sandboxDir, entryPoint).exists()) return entryPoint
    if (File(sandboxDir, normalized).exists()) return normalized
    if (File(sandboxDir, "index.html").exists()) return "index.html"
    return sandboxDir.walkTopDown()
        .firstOrNull { it.isFile && it.extension.equals("html", ignoreCase = true) }
        ?.relativeTo(sandboxDir)?.path?.replace(File.separatorChar, '/')
        ?: "index.html"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun IsolatedProjectWebView(
    sandboxDir: File,
    entryHtmlFile: String,
    isDesktopMode: Boolean,
    onUrlChanged: (String, Boolean, Boolean) -> Unit,
    onWebViewCreated: (WebView) -> Unit,
) {
    val sandboxCanonical = remember(sandboxDir) { sandboxDir.canonicalPath }
    val virtualOrigin = "https://preview.siteforge.local"
    val startUrl = "$virtualOrigin/$entryHtmlFile"

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    @Suppress("DEPRECATION")
                    allowFileAccessFromFileURLs = false
                    @Suppress("DEPRECATION")
                    allowUniversalAccessFromFileURLs = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    builtInZoomControls = true
                    displayZoomControls = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): WebResourceResponse? {
                        val url = request?.url ?: return null
                        if (url.host != "preview.siteforge.local") {
                            return super.shouldInterceptRequest(view, request)
                        }
                        val rawPath = url.path?.trimStart('/')?.ifBlank { entryHtmlFile } ?: entryHtmlFile
                        val candidate = File(sandboxDir, rawPath)
                        val resolvedFile = when {
                            candidate.canonicalPath.startsWith(sandboxCanonical + File.separator) && candidate.isFile -> candidate
                            File(sandboxDir, "$rawPath/index.html").let {
                                it.canonicalPath.startsWith(sandboxCanonical + File.separator) && it.isFile
                            } -> File(sandboxDir, "$rawPath/index.html")
                            else -> {
                                // SPA fallback to entry HTML for client-side routes without file extensions
                                val hasExt = rawPath.substringAfterLast('/').contains('.')
                                val fallback = File(sandboxDir, entryHtmlFile)
                                if (!hasExt && fallback.isFile && fallback.canonicalPath.startsWith(sandboxCanonical + File.separator)) {
                                    fallback
                                } else null
                            }
                        }

                        if (resolvedFile == null) {
                            return WebResourceResponse(
                                "text/plain",
                                "utf-8",
                                404,
                                "Not Found",
                                emptyMap(),
                                ByteArrayInputStream("404 - Recurso não encontrado na sandbox.".toByteArray())
                            )
                        }

                        val mime = guessMimeType(resolvedFile.name)
                        return WebResourceResponse(
                            mime,
                            if (mime.startsWith("text/") || mime.contains("javascript") || mime.contains("json")) "utf-8" else null,
                            FileInputStream(resolvedFile)
                        )
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (view != null) {
                            onUrlChanged(url ?: startUrl, view.canGoBack(), view.canGoForward())
                        }
                    }
                }
                loadUrl(startUrl)
                onWebViewCreated(this)
            }
        },
        update = { webView ->
            val targetUa = if (isDesktopMode) {
                "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36"
            } else {
                null
            }
            if (webView.settings.userAgentString != targetUa && isDesktopMode) {
                webView.settings.userAgentString = targetUa
                webView.setInitialScale(60)
                webView.reload()
            } else if (!isDesktopMode && webView.settings.userAgentString?.contains("X11; Linux") == true) {
                webView.settings.userAgentString = null
                webView.setInitialScale(0)
                webView.reload()
            }
        },
    )
}

private fun guessMimeType(fileName: String): String {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
        "html", "htm" -> "text/html"
        "css" -> "text/css"
        "js", "mjs" -> "application/javascript"
        "json" -> "application/json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        "txt", "md" -> "text/plain"
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }
}
