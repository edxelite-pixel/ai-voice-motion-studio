package com.edxelite.aivoicemotionstudio.tts

import android.content.Context
import android.net.Uri
import android.util.Xml
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import org.xmlpull.v1.XmlPullParser

object TextImport {
    private const val MAX_COMPRESSED_BYTES = 5 * 1024 * 1024
    private const val MAX_XML_BYTES = 15 * 1024 * 1024

    fun read(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use {
            readLimited(it, MAX_COMPRESSED_BYTES)
        } ?: error("File open nahi ho payi.")

        val mime = context.contentResolver.getType(uri).orEmpty()
        val name = uri.lastPathSegment.orEmpty().lowercase()
        val isDocx = mime.contains("wordprocessingml") || name.endsWith(".docx")
        val result = if (isDocx) readDocx(bytes) else decodeText(bytes)
        return result.trim()
    }

    private fun decodeText(bytes: ByteArray): String = when {
        bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() ->
            bytes.copyOfRange(3, bytes.size).toString(Charsets.UTF_8)

        bytes.size >= 2 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xFE.toByte() ->
            bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16LE)

        bytes.size >= 2 &&
            bytes[0] == 0xFE.toByte() &&
            bytes[1] == 0xFF.toByte() ->
            bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16BE)

        else -> bytes.toString(Charsets.UTF_8)
    }

    private fun readDocx(bytes: ByteArray): String {
        val documentXml = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var found: ByteArray? = null
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "word/document.xml") {
                    found = readLimited(zip, MAX_XML_BYTES)
                    break
                }
            }
            found ?: error("DOCX ke andar document text nahi mila.")
        }

        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(ByteArrayInputStream(documentXml), "UTF-8")
        val output = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "tab" -> output.append('\t')
                    "br" -> output.append('\n')
                }
                XmlPullParser.TEXT -> output.append(parser.text)
                XmlPullParser.END_TAG -> if (parser.name == "p") output.append("\n\n")
            }
            event = parser.next()
        }
        return output.toString()
    }

    private fun readLimited(input: InputStream, limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= limit) { "File allowed size se badi hai." }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
