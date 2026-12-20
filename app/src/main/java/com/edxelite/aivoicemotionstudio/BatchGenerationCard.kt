package com.edxelite.aivoicemotionstudio

import android.os.Handler
import android.os.Looper
import android.speech.tts.Voice
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.edxelite.aivoicemotionstudio.tts.TextImport

data class BatchSpeechItem(
    val text: String,
    val voiceName: String
)

private enum class BatchSplitMode {
    PARAGRAPHS,
    LINES
}

@Composable
fun BatchGenerationCard(
    availableVoices: List<Voice>,
    initialVoiceName: String,
    enabled: Boolean,
    running: Boolean,
    stopAfterCurrentPending: Boolean,
    onStopAfterCurrent: () -> Unit,
    completed: Int,
    total: Int,
    mergeAvailable: Boolean,
    merging: Boolean,
    mergeMessage: String?,
    onSourceChanged: () -> Unit,
    onMergeBatch: () -> Unit,
    onStartBatch: (List<BatchSpeechItem>) -> Unit
) {
    val context = LocalContext.current
    val handler = remember { Handler(Looper.getMainLooper()) }
    var splitMode by remember { mutableStateOf(BatchSplitMode.PARAGRAPHS) }
    var sourceText by remember { mutableStateOf("") }
    var fileLabel by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf(emptyList<BatchSpeechItem>()) }
    var importing by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var expandedVoiceIndex by remember { mutableIntStateOf(-1) }

    fun rebuildItems(source: String, mode: BatchSplitMode, previous: List<BatchSpeechItem>) {
        val parts = splitBatchText(source, mode)
        items = parts.mapIndexed { index, part ->
            BatchSpeechItem(
                text = part,
                voiceName = previous.getOrNull(index)?.voiceName
                    ?.takeIf { name -> availableVoices.any { it.name == name } }
                    ?: initialVoiceName.takeIf { name -> availableVoices.any { it.name == name } }
                    ?: availableVoices.firstOrNull()?.name.orEmpty()
            )
        }
        importMessage = if (parts.isEmpty()) "Is mode mein koi text segment nahi mila." else null
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            importing = true
            importMessage = null
            val appContext = context.applicationContext
            Thread({
                val result = runCatching { TextImport.read(appContext, uri) }
                handler.post {
                    importing = false
                    result.onSuccess { imported ->
                        sourceText = imported
                        fileLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected file"
                        onSourceChanged()
                        rebuildItems(imported, splitMode, emptyList())
                    }.onFailure {
                        importMessage = it.message ?: "File read nahi ho payi."
                        items = emptyList()
                    }
                }
            }, "batch-document-import").start()
        }
    }

    Card {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Batch generation", style = MaterialTheme.typography.titleMedium)
            Text(
                "Ek TXT/DOCX file upload karo. Har paragraph ya line ke liye alag voice select karo; har segment ki alag WAV file banegi.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = splitMode == BatchSplitMode.PARAGRAPHS,
                    onClick = {
                        splitMode = BatchSplitMode.PARAGRAPHS
                        onSourceChanged()
                        if (sourceText.isNotBlank()) rebuildItems(sourceText, BatchSplitMode.PARAGRAPHS, items)
                    },
                    enabled = !running && !importing,
                    label = { Text("Paragraphs") }
                )
                FilterChip(
                    selected = splitMode == BatchSplitMode.LINES,
                    onClick = {
                        splitMode = BatchSplitMode.LINES
                        onSourceChanged()
                        if (sourceText.isNotBlank()) rebuildItems(sourceText, BatchSplitMode.LINES, items)
                    },
                    enabled = !running && !importing,
                    label = { Text("Lines") }
                )
            }
            OutlinedButton(
                onClick = {
                    importLauncher.launch(
                        arrayOf(
                            "text/plain",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    )
                },
                enabled = enabled && !running && !importing,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (importing) "File read ho rahi hai..." else "Upload TXT / DOCX file")
            }
            fileLabel?.let {
                Text("$it • ${items.size} segments", style = MaterialTheme.typography.bodySmall)
            }
            if (availableVoices.isEmpty()) {
                Text(
                    "Koi offline voice available nahi hai. Phone settings mein Hindi/English TTS voices install karo.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            items.forEachIndexed { index, item ->
                Card {
                    Column(
                        Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text(
                            "${if (splitMode == BatchSplitMode.PARAGRAPHS) "Paragraph" else "Line"} ${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            item.text,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        val selectedVoice = availableVoices.firstOrNull { it.name == item.voiceName }
                        val menuExpanded = expandedVoiceIndex == index
                        OutlinedButton(
                            onClick = { expandedVoiceIndex = index },
                            enabled = enabled && !running && availableVoices.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                selectedVoice?.let(::batchVoiceLabel) ?: "Select voice",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { expandedVoiceIndex = -1 }
                        ) {
                            availableVoices.forEach { voice ->
                                DropdownMenuItem(
                                    text = { Text(batchVoiceLabel(voice)) },
                                    onClick = {
                                        items = items.toMutableList().also { updated ->
                                            updated[index] = item.copy(voiceName = voice.name)
                                        }
                                        expandedVoiceIndex = -1
                                    }
                                )
                            }
                        }
                    }
                }
            }
            importMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (running || completed > 0) {
                Text("Generated: $completed / $total", style = MaterialTheme.typography.bodySmall)
            }
            if (running) {
                OutlinedButton(
                    onClick = onStopAfterCurrent,
                    enabled = !stopAfterCurrentPending,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (stopAfterCurrentPending) "Current segment ke baad batch rukegi..." else "Stop after current segment")
                }
            }
            mergeMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
            }
            if (mergeAvailable && !running) {
                Button(
                    onClick = onMergeBatch,
                    enabled = !merging,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (merging) "Story audio merge ho rahi hai..." else "Merge into One Story Audio")
                }
            }
            Button(
                onClick = { onStartBatch(items) },
                enabled = enabled && !running && items.isNotEmpty() &&
                    items.all { item -> availableVoices.any { it.name == item.voiceName } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Generate assigned voices")
            }
        }
    }
}

private fun splitBatchText(source: String, mode: BatchSplitMode): List<String> {
    val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
    val parts = when (mode) {
        BatchSplitMode.PARAGRAPHS -> normalized.split(Regex("\\n[\\t ]*\\n+"))
        BatchSplitMode.LINES -> normalized.lineSequence().toList()
    }
    return parts.map { it.trim() }.filter { it.isNotEmpty() }
}

private fun batchVoiceLabel(voice: Voice): String {
    val language = when (voice.locale.language) {
        "hi" -> "Hindi"
        "en" -> "English"
        else -> voice.locale.getDisplayLanguage(java.util.Locale.ENGLISH)
    }
    return "$language • ${voice.name}"
}
