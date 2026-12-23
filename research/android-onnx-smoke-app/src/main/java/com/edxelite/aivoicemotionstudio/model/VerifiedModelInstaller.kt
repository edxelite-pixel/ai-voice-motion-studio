// Research APK source copy of the production project's standalone installer. Keep in sync with app/src/main/java/com/edxelite/aivoicemotionstudio/model/VerifiedModelInstaller.kt.
package com.edxelite.aivoicemotionstudio.model

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * Safe, rollback-capable installer for an offline model archive.
 *
 * This utility is deliberately not wired into the production UI yet. It is the
 * foundation for the isolated model-import spike after model redistribution
 * and runtime licence gates are cleared.
 */
object VerifiedModelInstaller {
    data class Limits(
        val maxArchiveBytes: Long = 512L * 1024 * 1024,
        val maxExpandedBytes: Long = 1024L * 1024 * 1024,
        val maxEntries: Int = 256
    )

    data class Result(
        val modelDirectory: File,
        val archiveSha256: String,
        val verifiedFiles: Int
    )

    fun install(
        input: InputStream,
        targetDirectory: File,
        expectedArchiveSha256: String,
        limits: Limits = Limits()
    ): Result {
        require(expectedArchiveSha256.matches(Regex("[0-9a-fA-F]{64}"))) {
            "Expected SHA-256 must contain exactly 64 hexadecimal characters."
        }
        require(limits.maxArchiveBytes > 0 && limits.maxExpandedBytes > 0 && limits.maxEntries > 0)

        val parent = targetDirectory.absoluteFile.parentFile
            ?: throw IllegalArgumentException("Model target must have a parent directory.")
        if (!parent.exists() && !parent.mkdirs()) error("Could not create model storage directory.")

        val token = UUID.randomUUID().toString()
        val archive = File(parent, ".model-$token.zip")
        val staging = File(parent, ".model-$token.staging")
        val backup = File(parent, ".model-$token.backup")

        var activated = false
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var archiveBytes = 0L
            FileOutputStream(archive).use { output ->
                BufferedInputStream(input).use { source ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        archiveBytes += count
                        require(archiveBytes <= limits.maxArchiveBytes) { "Model archive is too large." }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                }
            }
            val actualSha = digest.digest().toHex()
            require(actualSha.equals(expectedArchiveSha256, ignoreCase = true)) {
                "Model archive SHA-256 does not match the approved package."
            }

            if (!staging.mkdirs()) error("Could not create temporary model directory.")
            var expandedBytes = 0L
            var entries = 0
            val seen = HashSet<String>()
            ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    require(entries <= limits.maxEntries) { "Model archive contains too many entries." }
                    val relative = safeRelativePath(entry.name)
                    if (relative.isEmpty()) {
                        zip.closeEntry()
                        continue
                    }
                    require(seen.add(relative)) { "Model archive contains duplicate paths." }
                    val outputFile = File(staging, relative).canonicalFile
                    val stagingCanonical = staging.canonicalFile
                    require(outputFile.toPath().startsWith(stagingCanonical.toPath())) {
                        "Model archive contains an unsafe path."
                    }
                    if (entry.isDirectory) {
                        require(outputFile.mkdirs() || outputFile.isDirectory) { "Could not create model folder." }
                    } else {
                        outputFile.parentFile?.let { require(it.mkdirs() || it.isDirectory) }
                        FileOutputStream(outputFile).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val count = zip.read(buffer)
                                if (count < 0) break
                                expandedBytes += count
                                require(expandedBytes <= limits.maxExpandedBytes) {
                                    "Expanded model is larger than the allowed limit."
                                }
                                output.write(buffer, 0, count)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }

            val modelRoot = locateModelRoot(staging)
            val manifestFiles = verifyManifest(modelRoot)
            val requiredFiles = verifyDviTtsNanoLayout(modelRoot)
            val manifestRequiredFiles = requiredFiles - setOf("config.json", "manifest.json")
            require(manifestRequiredFiles.all { it in manifestFiles }) {
                "Model manifest does not cover every required DviTTS-Nano asset."
            }
            val verified = manifestFiles.size

            // Keep the old installation untouched until the candidate is fully verified.
            if (targetDirectory.exists()) {
                require(targetDirectory.renameTo(backup)) { "Could not preserve the existing model." }
            }
            if (!modelRoot.renameTo(targetDirectory)) {
                if (backup.exists() && !backup.renameTo(targetDirectory)) {
                    error("Could not activate the verified model; the previous model is preserved at ${backup.absolutePath}.")
                }
                error("Could not activate the verified model.")
            }
            activated = true
            backup.deleteRecursively()
            return Result(targetDirectory, actualSha, verified)
        } catch (error: Throwable) {
            if (!targetDirectory.exists() && backup.exists() && !backup.renameTo(targetDirectory)) {
                throw IllegalStateException("Install failed and the previous model backup remains at ${backup.absolutePath}.", error)
            }
            throw error
        } finally {
            archive.delete()
            staging.deleteRecursively()
            if (activated) backup.deleteRecursively()
        }
    }

    private fun safeRelativePath(raw: String): String {
        require(raw.isNotBlank()) { "Model archive contains an empty path." }
        require(!raw.startsWith("/") && !raw.startsWith("\\") && !raw.contains(':')) {
            "Model archive contains an absolute path."
        }
        require(raw.none { it.code == 0 }) { "Model archive contains an invalid path." }
        val normalized = raw.replace('\\', '/').trimEnd('/')
        val parts = normalized.split('/')
        require(parts.none { it.isEmpty() || it == "." || it == ".." }) {
            "Model archive contains an unsafe path."
        }
        return parts.joinToString("/")
    }

    private fun locateModelRoot(staging: File): File {
        if (File(staging, "config.json").isFile && File(staging, "manifest.json").isFile) return staging
        val children = staging.listFiles()?.filter { it.isDirectory }.orEmpty()
        require(children.size == 1 && staging.listFiles()?.size == 1) {
            "Model archive must contain config.json and manifest.json at its root."
        }
        val root = children.single()
        require(File(root, "config.json").isFile && File(root, "manifest.json").isFile) {
            "Model archive is missing config.json or manifest.json."
        }
        return root
    }

    /**
     * Validate the actual DviTTS-Nano phone package contract used by the pinned Kotlin/Python runners:
     * config-declared ONNX graphs plus tokenizer, text map, constants and preset-voice assets.
     */
    private fun verifyDviTtsNanoLayout(root: File): Set<String> {
        val required = linkedSetOf("config.json", "manifest.json", "tokenizer.json", "text_map.json",
            "frontend_numwords.json", "consts.npz", "voices/index.json")
        val voiceFiles = File(root, "voices").listFiles()
            ?.filter { it.isFile && it.extension.equals("npz", ignoreCase = true) }.orEmpty()
        require(voiceFiles.isNotEmpty()) { "Model package is missing preset voice .npz files." }
        required += voiceFiles.map { "voices/${it.name}" }

        val configText = File(root, "config.json").readText(Charsets.UTF_8)
        val configJson = try {
            org.json.JSONObject(configText)
        } catch (error: org.json.JSONException) {
            throw IllegalArgumentException("config.json is not valid JSON.", error)
        }
        val filesObject = configJson.optJSONObject("files")
            ?: throw IllegalArgumentException("config.json is missing its files object.")
        val declared = linkedMapOf<String, String>()
        val fileKeys = filesObject.keys()
        while (fileKeys.hasNext()) {
            val key = fileKeys.next()
            val value = filesObject.optString(key).takeIf { it.isNotBlank() }
                ?: throw IllegalArgumentException("config.json has an invalid filename for: $key")
            declared[key] = value
        }
        for (key in listOf("s1", "mf", "dec", "wm", "vad")) {
            val name = declared[key]
                ?: throw IllegalArgumentException("config.json is missing required model file: $key")
            require(name.endsWith(".onnx", ignoreCase = true)) {
                "config.json has an unexpected file type for $key."
            }
            val relative = safeRelativePath(name)
            require(File(root, relative).isFile) { "Required DviTTS-Nano graph is missing: $name" }
            required += relative
        }
        for (name in required) {
            val file = File(root, name).canonicalFile
            require(file.toPath().startsWith(root.canonicalFile.toPath()) && file.isFile) {
                "Required DviTTS-Nano asset is missing or unsafe: $name"
            }
        }
        return required
    }

    /** Supports the publisher manifest shape: { "path": { "md5": "...", "laptop_only": true } }. */
    private fun verifyManifest(root: File): Set<String> {
        val manifestFile = File(root, "manifest.json")
        val json = manifestFile.readText(Charsets.UTF_8)
        // Use Android's platform JSON parser instead of a fragile regex. Manifest
        // paths may contain escaped characters, and Java's regex parser rejects
        // the previous nested character-class pattern on device.
        val manifest = try {
            org.json.JSONObject(json)
        } catch (error: org.json.JSONException) {
            throw IllegalArgumentException("manifest.json is not valid JSON.", error)
        }
        val checked = linkedSetOf<String>()
        val keys = manifest.keys()
        while (keys.hasNext()) {
            val name = keys.next()
            val metadata = manifest.optJSONObject(name)
                ?: throw IllegalArgumentException("Manifest entry has invalid metadata: $name")
            val relative = safeRelativePath(name)
            val file = File(root, relative).canonicalFile
            require(file.toPath().startsWith(root.canonicalFile.toPath())) {
                "Manifest contains an unsafe path."
            }
            val laptopOnly = metadata.optBoolean("laptop_only", false)
            // The phone-only package intentionally omits laptop_only files.
            // Verify them normally if they are present.
            if (laptopOnly && !file.exists()) continue
            val md5 = metadata.optString("md5").takeIf { it.matches(Regex("[0-9a-fA-F]{32}")) }
            require(md5 != null) { "Manifest entry is missing a valid MD5 checksum: $name" }
            require(file.isFile) { "Model file is missing: $name" }
            require(md5(file).equals(md5, ignoreCase = true)) {
                "Model file failed MD5 verification: $name"
            }
            checked += relative
        }
        require(checked.isNotEmpty()) { "Could not parse any model file checksums from manifest.json." }
        return checked
    }

    private fun md5(file: File): String {
        val digest = MessageDigest.getInstance("MD5")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
