package com.edxelite.aivoicemotionstudio.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class VerifiedModelInstallerTest {
    @Test
    fun installsVerifiedArchiveAndReplacesOldModel() {
        val root = Files.createTempDirectory("model-installer-").toFile()
        try {
            val old = File(root, "active")
            old.mkdirs()
            File(old, "old.txt").writeText("keep until verified")
            val archive = validArchive()
            val sha = sha256(archive)

            val result = VerifiedModelInstaller.install(
                ByteArrayInputStream(archive), old, sha
            )

            assertEquals(11, result.verifiedFiles)
            assertTrue(File(old, "config.json").isFile)
            assertTrue(File(old, "s1.onnx").readText() == "approved model bytes")
            assertFalse(File(old, "old.txt").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsWrongArchiveHashAndPreservesExistingModel() {
        val root = Files.createTempDirectory("model-installer-").toFile()
        try {
            val old = File(root, "active")
            old.mkdirs()
            File(old, "keep.txt").writeText("working model")
            val error = runCatching {
                VerifiedModelInstaller.install(ByteArrayInputStream(validArchive()), old, "0".repeat(64))
            }.exceptionOrNull()

            assertTrue(error is IllegalArgumentException)
            assertEquals("working model", File(old, "keep.txt").readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsZipSlipAndPreservesExistingModel() {
        val root = Files.createTempDirectory("model-installer-").toFile()
        try {
            val old = File(root, "active")
            old.mkdirs()
            File(old, "keep.txt").writeText("working model")
            val archive = zipOf("../escape.txt" to "bad")
            val error = runCatching {
                VerifiedModelInstaller.install(ByteArrayInputStream(archive), old, sha256(archive))
            }.exceptionOrNull()

            assertTrue(error != null)
            assertEquals("working model", File(old, "keep.txt").readText())
            assertFalse(File(root, "escape.txt").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun rejectsCorruptManifestAndPreservesExistingModel() {
        val root = Files.createTempDirectory("model-installer-").toFile()
        try {
            val old = File(root, "active")
            old.mkdirs()
            File(old, "keep.txt").writeText("working model")
            val archive = zipOf(
                "config.json" to """{"name":"test"}""",
                "manifest.json" to """{"weights.bin":{"md5":"00000000000000000000000000000000"}}""",
                "weights.bin" to "not the expected bytes"
            )
            val error = runCatching {
                VerifiedModelInstaller.install(ByteArrayInputStream(archive), old, sha256(archive))
            }.exceptionOrNull()

            assertTrue(error != null)
            assertEquals("working model", File(old, "keep.txt").readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun installsRealPhoneOnlyPackageWhenArchiveIsProvided() {
        val archivePath = System.getenv("DVITTS_MODEL_ARCHIVE")
        val expectedSha = System.getenv("DVITTS_MODEL_SHA256")
        assumeTrue("Real model archive is supplied only by the dedicated CI audit job.", !archivePath.isNullOrBlank() && !expectedSha.isNullOrBlank())

        val archive = File(requireNotNull(archivePath))
        assertTrue("Downloaded real model archive is missing.", archive.isFile)
        val root = Files.createTempDirectory("real-dvitts-installer-").toFile()
        try {
            val target = File(root, "active-model")
            val result = FileInputStream(archive).use { input ->
                VerifiedModelInstaller.install(input, target, requireNotNull(expectedSha))
            }

            assertEquals(expectedSha!!.lowercase(), result.archiveSha256)
            assertTrue(result.verifiedFiles > 10)
            assertTrue(File(target, "config.json").isFile)
            assertTrue(File(target, "manifest.json").isFile)
            assertTrue(File(target, "frontend_numwords.json").isFile)
            assertTrue(File(target, "voices/index.json").isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun validArchive(): ByteArray {
        val assets = linkedMapOf(
            "tokenizer.json" to """{"version":"1.0"}""",
            "text_map.json" to """{"keep":[1],"fb":{}}""",
            "frontend_numwords.json" to """{"en":{},"hi":{}}""",
            "consts.npz" to "synthetic constants",
            "voices/index.json" to """{"ananya":{"lang":"hi"}}""",
            "voices/ananya.npz" to "synthetic voice",
            "s1.onnx" to "approved model bytes",
            "mf.onnx" to "synthetic meanflow graph",
            "dec.onnx" to "synthetic decoder graph",
            "wm.onnx" to "synthetic watermark graph",
            "vad.onnx" to "synthetic vad graph"
        )
        val config = """{"name":"test","files":{"s1":"s1.onnx","mf":"mf.onnx","dec":"dec.onnx","wm":"wm.onnx","vad":"vad.onnx"}}"""
        val manifestEntries = assets.entries.map { (name, value) ->
            val md5 = MessageDigest.getInstance("MD5").digest(value.toByteArray())
                .joinToString("") { "%02x".format(it) }
            "\"$name\":{\"md5\":\"$md5\"}"
        } + "\"dec_lite_fp32.onnx\":{\"md5\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\",\"laptop_only\":true}"
        val manifest = manifestEntries.joinToString(prefix = "{", postfix = "}")
        val files = linkedMapOf("dvitts/config.json" to config, "dvitts/manifest.json" to manifest)
        assets.forEach { (name, value) -> files["dvitts/$name"] = value }
        return zipOf(*files.toList().toTypedArray())
    }

    private fun zipOf(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            files.forEach { (name, value) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(value.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
