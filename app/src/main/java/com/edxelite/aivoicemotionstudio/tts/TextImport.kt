package com.edxelite.aivoicemotionstudio.tts

import android.content.Context
import android.net.Uri
import android.util.Xml
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import org.xmlpull.v1.XmlPullParser

object TextImport {
    private const val MAX_COMPRESSED_BYTES = 5 * 1024 * 1024
    private const val MAX_XML_BYTES = 15 * 1024 * 1024

    fun read(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = input.readNBytes(MAX_COMPRESSED_BYTES + 1)
            require(output.size <= MAX_COMPRESSED_BYTES) { "File 5 MB se badi hai." }
            output
        } ?: error("File open nahi ho payi.")

        val mime = context.contentResolver.getType(uri).orEmpty()
        val name = uri.lastPathSegment.orEmpty().lowercase()
        val isDocx = mime.contains("wordprocessingml") || name.endsWith(".docx")

        val result = if (isDocx) readDocx(bytes) else bytes.toString(Charsets.UTF_8)
        return result.removePrefix("\uFEFF").trim()
    }

    private fun readDocx(bytes: ByteArray): String {
        val documentXml = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var found: ByteArray? = null
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == "word/document.xml") {
                    val out = zip.readNBytes(MAX_XML_BYTES + 1)
                    require(out.size <= MAX_XML_BYTES) { "DOCX document bahut bada hai." }
                    found = out
                    break
                }
            }
            found ?: error("DOCX ke andar document text nahi mila.")
        }

        val parser = Xml.newPullParser()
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
}
