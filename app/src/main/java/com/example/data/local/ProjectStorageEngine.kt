package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.WebsiteTech
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class SecurityFinding(
    val filePath: String,
    val reason: String,
    val blocked: Boolean,
)

data class ImportedProjectAnalysis(
    val suggestedName: String,
    val sourceFileName: String,
    val sourceKind: String,
    val detectedTech: WebsiteTech,
    val detectedTechLabel: String,
    val entryPoint: String,
    val previewRootRelativePath: String,
    val packageName: String?,
    val dependenciesCount: Int,
    val dependenciesSummary: List<String>,
    val storageBytes: Long,
    val fileCount: Int,
    val sha256Checksum: String,
    val preservedOriginalPath: String,
    val extractedPath: String,
    val hasRunnableStaticBundle: Boolean,
    val needsCloudBuild: Boolean,
    val securityFindings: List<SecurityFinding>,
    val fileTreePreview: List<String>,
)

class ProjectStorageEngine(private val appContext: Context) {

    private val vaultRoot: File
        get() = File(appContext.filesDir, "siteforge_vault").apply { mkdirs() }

    companion object {
        private const val MAX_FILE_COUNT = 8000
        private val BLOCKED_BINARY_EXTENSIONS = setOf(
            "exe", "dll", "so", "dex", "jar", "apk", "bat", "cmd", "msi", "dmg", "bin", "sh"
        )
        private val CODE_SCAN_EXTENSIONS = setOf(
            "js", "mjs", "cjs", "ts", "tsx", "jsx", "html", "htm", "json"
        )
        private val SUSPICIOUS_PATTERNS = listOf(
            Regex("""child_process\s*['")\]]""") to "Referência a execução de processos do sistema (child_process)",
            Regex("""eval\s*\(\s*atob\s*\(""") to "Ofuscação de payload detetada (eval/atob)",
            Regex("""Function\s*\(\s*['"]return process['"]\s*\)""") to "Tentativa de acesso a processo Node (Function return process)",
            Regex("""<script[^>]+src\s*=\s*['"]http://""", RegexOption.IGNORE_CASE) to "Script externo inseguro via HTTP não encriptado"
        )
    }

    suspend fun importAndAnalyze(
        userId: String,
        websiteId: String,
        versionNumber: Long,
        uris: List<Uri>,
        maxUploadMb: Long,
    ): Result<ImportedProjectAnalysis> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Seleciona pelo menos um ficheiro ou arquivo ZIP."))
        }

        val maxBytes = maxUploadMb.coerceIn(1L, 200L) * 1024L * 1024L
        val versionDir = File(vaultRoot, "$userId/$websiteId/v$versionNumber")
        val originalDir = File(versionDir, "original").apply { mkdirs() }
        val workspaceDir = File(versionDir, "workspace").apply { mkdirs() }

        try {
            val firstUri = uris.first()
            val firstName = resolveFileName(firstUri)
            val isSingleZip = uris.size == 1 && firstName.lowercase(Locale.ROOT).endsWith(".zip")

            var totalBytes = 0L
            val findings = mutableListOf<SecurityFinding>()

            if (isSingleZip) {
                val preservedZip = File(originalDir, sanitizeFileName(firstName))
                copyUriWithLimit(firstUri, preservedZip, maxBytes)
                totalBytes = preservedZip.length()
                val extractedBytes = extractZipSafely(preservedZip, workspaceDir, maxBytes, findings)
                totalBytes = maxOf(totalBytes, extractedBytes)
            } else {
                for (uri in uris) {
                    val safeName = sanitizeFileName(resolveFileName(uri))
                    val ext = safeName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (ext in BLOCKED_BINARY_EXTENSIONS) {
                        throw SecurityException("Tipo de ficheiro bloqueado por segurança: $safeName")
                    }
                    val preservedFile = File(originalDir, safeName)
                    copyUriWithLimit(uri, preservedFile, maxBytes)
                    totalBytes += preservedFile.length()
                    if (totalBytes > maxBytes) {
                        throw IllegalArgumentException("Tamanho total excede o limite de $maxUploadMb MB.")
                    }
                    val workspaceFile = File(workspaceDir, safeName)
                    preservedFile.copyTo(workspaceFile, overwrite = true)
                }
            }

            // Unwrap single top-level directory if present (common in Gemini / GitHub ZIP exports)
            val effectiveRoot = resolveEffectiveProjectRoot(workspaceDir)

            // Run security scan over all extracted files
            val allFiles = effectiveRoot.walkTopDown().filter { it.isFile }.toList()
            if (allFiles.isEmpty()) {
                throw IllegalArgumentException("O projeto importado não contém ficheiros válidos.")
            }

            for (file in allFiles) {
                val rel = file.relativeTo(effectiveRoot).path.replace(File.separatorChar, '/')
                val ext = file.extension.lowercase(Locale.ROOT)
                if (ext in BLOCKED_BINARY_EXTENSIONS) {
                    findings += SecurityFinding(rel, "Binário executável não permitido em hospedagem web", blocked = true)
                } else if (ext in CODE_SCAN_EXTENSIONS && file.length() <= 1_048_576L) {
                    val content = runCatching { file.readText() }.getOrDefault("")
                    for ((regex, reason) in SUSPICIOUS_PATTERNS) {
                        if (regex.containsMatchIn(content)) {
                            findings += SecurityFinding(rel, reason, blocked = false)
                        }
                    }
                }
            }

            val blockedFindings = findings.filter { it.blocked }
            if (blockedFindings.isNotEmpty()) {
                throw SecurityException(
                    "Ficheiros bloqueados pela verificação de segurança: ${blockedFindings.joinToString { it.filePath }}"
                )
            }

            val checksum = if (isSingleZip) {
                sha256File(File(originalDir, sanitizeFileName(firstName)))
            } else {
                sha256Directory(originalDir)
            }

            val analysis = analyzeProjectDirectory(
                effectiveRoot = effectiveRoot,
                sourceFileName = if (isSingleZip) firstName else "${uris.size} ficheiros selecionados",
                sourceKind = if (isSingleZip) "ZIP" else "SINGLE_FILES",
                totalStorageBytes = allFiles.sumOf { it.length() }.coerceAtLeast(totalBytes),
                sha256 = checksum,
                preservedOriginalRelPath = originalDir.relativeTo(appContext.filesDir).path,
                extractedRelPath = effectiveRoot.relativeTo(appContext.filesDir).path,
                findings = findings,
            )

            Result.success(analysis)
        } catch (e: Exception) {
            versionDir.deleteRecursively()
            Result.failure(e)
        }
    }

    fun resolveSandboxDirectory(relativePath: String): File? {
        if (relativePath.isBlank()) return null
        val target = File(appContext.filesDir, relativePath)
        val canonicalVault = vaultRoot.canonicalPath
        val canonicalTarget = target.canonicalPath
        if (!canonicalTarget.startsWith(canonicalVault + File.separator)) return null
        return if (target.exists() && target.isDirectory) target else null
    }

    fun resolveOriginalZipOrBundle(
        preservedOriginalRelPath: String,
        extractedRelPath: String,
        tempZipOut: File,
    ): File? {
        val originalDir = resolveSandboxDirectory(preservedOriginalRelPath) ?: return null
        val existingZip = originalDir.listFiles()?.firstOrNull {
            it.isFile && it.name.lowercase(Locale.ROOT).endsWith(".zip")
        }
        if (existingZip != null) return existingZip

        val extractedDir = resolveSandboxDirectory(extractedRelPath) ?: return null
        ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZipOut))).use { zos ->
            extractedDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val entryName = file.relativeTo(extractedDir).path.replace(File.separatorChar, '/')
                zos.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        return tempZipOut
    }

    fun listSandboxFiles(relativePath: String): List<String> {
        val dir = resolveSandboxDirectory(relativePath) ?: return emptyList()
        return dir.walkTopDown()
            .filter { it.isFile }
            .map { it.relativeTo(dir).path.replace(File.separatorChar, '/') }
            .sorted()
            .take(150)
            .toList()
    }

    fun deleteWebsiteFiles(userId: String, websiteId: String) {
        val siteDir = File(vaultRoot, "$userId/$websiteId")
        val canonicalVault = vaultRoot.canonicalPath
        if (siteDir.canonicalPath.startsWith(canonicalVault + File.separator)) {
            siteDir.deleteRecursively()
        }
    }

    private fun extractZipSafely(
        zipFile: File,
        destDir: File,
        maxBytes: Long,
        findings: MutableList<SecurityFinding>,
    ): Long {
        val destCanonical = destDir.canonicalPath
        var totalUncompressed = 0L
        var entryCount = 0

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            val buffer = ByteArray(8192)
            while (entry != null) {
                val entryName = entry.name
                // Ignore macOS metadata folders
                if (!entryName.startsWith("__MACOSX/") && !entryName.endsWith(".DS_Store")) {
                    val outFile = File(destDir, entryName)
                    val outCanonical = outFile.canonicalPath
                    if (!outCanonical.startsWith(destCanonical + File.separator) && outCanonical != destCanonical) {
                        throw SecurityException("Violação de caminho Zip-Slip detetada: $entryName")
                    }

                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        entryCount++
                        if (entryCount > MAX_FILE_COUNT) {
                            throw IllegalArgumentException("O ZIP excede o máximo de $MAX_FILE_COUNT ficheiros.")
                        }
                        val ext = outFile.extension.lowercase(Locale.ROOT)
                        if (ext in BLOCKED_BINARY_EXTENSIONS) {
                            findings += SecurityFinding(entryName, "Binário bloqueado no arquivo ZIP", blocked = true)
                        }
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            var read: Int
                            while (zis.read(buffer).also { read = it } != -1) {
                                totalUncompressed += read
                                if (totalUncompressed > maxBytes * 2) {
                                    throw IllegalArgumentException("Tamanho descomprimido excede o limite de segurança.")
                                }
                                fos.write(buffer, 0, read)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return totalUncompressed
    }

    private fun resolveEffectiveProjectRoot(workspaceDir: File): File {
        val children = workspaceDir.listFiles()?.filter { it.name != "__MACOSX" } ?: return workspaceDir
        return if (children.size == 1 && children.first().isDirectory) {
            children.first()
        } else {
            workspaceDir
        }
    }

    private fun analyzeProjectDirectory(
        effectiveRoot: File,
        sourceFileName: String,
        sourceKind: String,
        totalStorageBytes: Long,
        sha256: String,
        preservedOriginalRelPath: String,
        extractedRelPath: String,
        findings: List<SecurityFinding>,
    ): ImportedProjectAnalysis {
        val allFiles = effectiveRoot.walkTopDown()
            .filter { it.isFile }
            .map { it.relativeTo(effectiveRoot).path.replace(File.separatorChar, '/') }
            .sorted()
            .toList()

        val pkgFile = File(effectiveRoot, "package.json")
        var pkgName: String? = null
        val depsList = mutableListOf<String>()
        var hasNext = false
        var hasVite = false
        var hasReact = false
        var hasTailwind = false
        var hasTs = allFiles.any { it.endsWith(".ts") || it.endsWith(".tsx") || it == "tsconfig.json" }

        if (pkgFile.exists()) {
            runCatching {
                val json = JSONObject(pkgFile.readText())
                pkgName = json.optString("name").takeIf { it.isNotBlank() }
                val deps = json.optJSONObject("dependencies")
                val devDeps = json.optJSONObject("devDependencies")
                deps?.keys()?.forEach { depsList += it }
                devDeps?.keys()?.forEach { if (!depsList.contains(it)) depsList += it }
                hasNext = depsList.any { it == "next" }
                hasVite = depsList.any { it == "vite" }
                hasReact = depsList.any { it == "react" || it == "react-dom" }
                hasTailwind = depsList.any { it == "tailwindcss" }
            }
        }

        if (!hasNext && allFiles.any { it.startsWith("next.config.") }) hasNext = true
        if (!hasVite && allFiles.any { it.startsWith("vite.config.") }) hasVite = true

        val (tech, techLabel) = when {
            hasNext -> WebsiteTech.NEXTJS to if (hasTs) "Next.js (TypeScript)" else "Next.js"
            hasVite && hasReact -> WebsiteTech.VITE to buildString {
                append("Vite + React")
                if (hasTs) append(" (TS)")
                if (hasTailwind) append(" + Tailwind")
            }
            hasVite -> WebsiteTech.VITE to if (hasTs) "Vite (TypeScript)" else "Vite"
            hasReact -> WebsiteTech.REACT to if (hasTs) "React (TypeScript)" else "React"
            hasTs -> WebsiteTech.TYPESCRIPT to "TypeScript Web"
            allFiles.any { it.endsWith(".html", ignoreCase = true) } -> WebsiteTech.HTML_CSS_JS to "HTML / CSS / JS"
            else -> WebsiteTech.UNKNOWN to "Projeto Web"
        }

        // Check if a pre-built static directory (dist/, out/, build/) exists for preview
        val builtDirCandidates = listOf("dist", "out", "build")
        val builtPreviewSubdir = builtDirCandidates.firstOrNull { dir ->
            File(effectiveRoot, "$dir/index.html").exists()
        }

        val rootIndexFile = File(effectiveRoot, "index.html")
        val rootIndexContent = if (rootIndexFile.exists()) runCatching { rootIndexFile.readText() }.getOrDefault("") else ""
        val rootIndexUsesTsxModule = rootIndexContent.contains(".tsx") || rootIndexContent.contains(".jsx") || rootIndexContent.contains("/src/main.ts")

        val entryPoint = when {
            builtPreviewSubdir != null -> "$builtPreviewSubdir/index.html"
            rootIndexFile.exists() -> "index.html"
            allFiles.contains("src/main.tsx") -> "src/main.tsx"
            allFiles.contains("src/index.tsx") -> "src/index.tsx"
            allFiles.contains("app/page.tsx") -> "app/page.tsx"
            allFiles.contains("pages/index.tsx") -> "pages/index.tsx"
            else -> allFiles.firstOrNull { it.endsWith(".html", ignoreCase = true) } ?: allFiles.first()
        }

        val previewSubdirRel = if (builtPreviewSubdir != null) {
            File(effectiveRoot, builtPreviewSubdir).relativeTo(appContext.filesDir).path
        } else {
            extractedRelPath
        }

        val canRunStaticLocally = when {
            builtPreviewSubdir != null -> true
            rootIndexFile.exists() && !rootIndexUsesTsxModule -> true
            allFiles.any { it.endsWith(".html", ignoreCase = true) } && !hasNext && !hasVite && !hasReact -> true
            else -> false
        }

        val needsCloudBuild = hasNext || hasVite || hasReact || hasTs || rootIndexUsesTsxModule

        val suggestedName = (pkgName ?: sourceFileName.substringBeforeLast('.'))
            .replace('-', ' ')
            .replace('_', ' ')
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            .ifBlank { "Meu Website" }
            .take(60)

        return ImportedProjectAnalysis(
            suggestedName = suggestedName,
            sourceFileName = sourceFileName,
            sourceKind = sourceKind,
            detectedTech = tech,
            detectedTechLabel = techLabel.take(60),
            entryPoint = entryPoint.take(200),
            previewRootRelativePath = previewSubdirRel,
            packageName = pkgName?.take(120),
            dependenciesCount = depsList.size,
            dependenciesSummary = depsList.take(25),
            storageBytes = totalStorageBytes,
            fileCount = allFiles.size,
            sha256Checksum = sha256,
            preservedOriginalPath = preservedOriginalRelPath,
            extractedPath = extractedRelPath,
            hasRunnableStaticBundle = canRunStaticLocally,
            needsCloudBuild = needsCloudBuild,
            securityFindings = findings,
            fileTreePreview = allFiles.take(80),
        )
    }

    private fun copyUriWithLimit(uri: Uri, dest: File, maxBytes: Long) {
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                val buffer = ByteArray(8192)
                var total = 0L
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    total += read
                    if (total > maxBytes) {
                        throw IllegalArgumentException("O ficheiro excede o limite de upload configurado.")
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: throw IllegalStateException("Não foi possível ler o ficheiro selecionado.")
    }

    private fun resolveFileName(uri: Uri): String {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "website_bundle.zip"
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("""[^a-zA-Z0-9._\-]"""), "_")
        return cleaned.ifBlank { "file.bin" }.take(120)
    }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(8192)
            var n: Int
            while (fis.read(buf).also { n = it } != -1) {
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256Directory(dir: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        dir.walkTopDown().filter { it.isFile }.sortedBy { it.name }.forEach { file ->
            digest.update(file.name.toByteArray())
            FileInputStream(file).use { fis ->
                val buf = ByteArray(8192)
                var n: Int
                while (fis.read(buf).also { n = it } != -1) {
                    digest.update(buf, 0, n)
                }
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
