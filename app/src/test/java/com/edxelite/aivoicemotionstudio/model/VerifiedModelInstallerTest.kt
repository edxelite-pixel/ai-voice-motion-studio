package com.edxelite.aivoicemotionstudio.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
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

            assertEquals(1, result.verifiedFiles)
            assertTrue(File(old, "config.json").isFile)
            assertTrue(File(old, "weights.bin").readText() == "approved model bytes")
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

    private fun validArchive(): ByteArray {
        val weight = "approved model bytes"
        val md5 = MessageDigest.getInstance("MD5").digest(weight.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return zipOf(
            "dvitts/config.json" to """{"name":"test"}""",
            "dvitts/manifest.json" to """{"weights.bin":{"md5":"$md5"}}""",
            "dvitts/weights.bin" to weight
        )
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
