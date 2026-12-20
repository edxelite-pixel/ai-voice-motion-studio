package com.edxelite.aivoicemotionstudio

import android.content.ContentValues
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edxelite.aivoicemotionstudio.history.AudioHistory
import com.edxelite.aivoicemotionstudio.history.AudioHistoryEntry
import com.edxelite.aivoicemotionstudio.tts.TextImport
import com.edxelite.aivoicemotionstudio.tts.TextMetrics
import com.edxelite.aivoicemotionstudio.subtitles.SpeechRange
import com.edxelite.aivoicemotionstudio.subtitles.SubtitleCue
import com.edxelite.aivoicemotionstudio.subtitles.SubtitleFormat
import com.edxelite.aivoicemotionstudio.subtitles.SubtitleFormatter
import com.edxelite.aivoicemotionstudio.subtitles.SubtitleGenerator
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    StudioHome()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioHome() {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var text by rememberSaveable { mutableStateOf("") }
    val settings = remember(context) { context.getSharedPreferences("studio_settings", android.content.Context.MODE_PRIVATE) }
    var language by rememberSaveable { mutableStateOf(settings.getString("language", "Hindi") ?: "Hindi") }
    var speed by rememberSaveable { mutableFloatStateOf(settings.getFloat("speech_speed", 1f).coerceIn(0.7f, 1.3f)) }
    var availableVoices by remember { mutableStateOf(emptyList<Voice>()) }
    var selectedVoiceName by rememberSaveable { mutableStateOf(settings.getString("voice_name", "") ?: "") }
    var voiceMenuExpanded by remember { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var commaPause by rememberSaveable { mutableIntStateOf(220) }
    var sentencePause by rememberSaveable { mutableIntStateOf(300) }
    var paragraphPause by rememberSaveable { mutableIntStateOf(600) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var importing by rememberSaveable { mutableStateOf(false) }
    var ttsInitialized by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var generating by remember { mutableStateOf(false) }
    var generatedAudioUri by remember { mutableStateOf<Uri?>(null) }
    var generatedAudioFile by remember { mutableStateOf<File?>(null) }
    var generatedAudioName by remember { mutableStateOf<String?>(null) }
    val audioHistoryStore = remember(context) { AudioHistory(context) }
    var audioHistory by remember { mutableStateOf(audioHistoryStore.load()) }
    var subtitleCues by remember { mutableStateOf(emptyList<SubtitleCue>()) }
    var subtitleFormat by rememberSaveable { mutableStateOf(SubtitleFormat.SRT) }
    val speechRanges = remember { mutableListOf<SpeechRange>() }
    val speechSampleRate = remember { java.util.concurrent.atomic.AtomicInteger(0) }
    var pendingAudioUri by remember { mutableStateOf<Uri?>(null) }
    var pendingAudioFile by remember { mutableStateOf<File?>(null) }
    var pendingAudioName by remember { mutableStateOf<String?>(null) }
    var pendingSpeechText by remember { mutableStateOf("") }
    var pendingAudioDescriptor by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var audioPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var ttsStatus by remember { mutableStateOf("Phone ka text-to-speech engine start ho raha hai...") }
    var batchVoices by remember { mutableStateOf(emptyList<Voice>()) }
    var batchQueue by remember { mutableStateOf(emptyList<BatchSpeechItem>()) }
    var batchIndex by remember { mutableIntStateOf(0) }
    var batchCompleted by remember { mutableIntStateOf(0) }
    var batchRunning by remember { mutableStateOf(false) }
    var stopBatchAfterCurrent by remember { mutableStateOf(false) }
    var batchFileStamp by remember { mutableStateOf("") }
    var pendingAudioLanguage by remember { mutableStateOf(language) }
    var batchAudioParts by remember { mutableStateOf(emptyList<BatchAudioPart>()) }
    var mergingBatch by remember { mutableStateOf(false) }
    var batchMergeMessage by remember { mutableStateOf<String?>(null) }

    val tts = remember(context) {
        TextToSpeech(context.applicationContext) { result ->
            if (result == TextToSpeech.SUCCESS) {
                ttsInitialized = true
                ttsStatus = "Speech engine ready. Offline voice check ho raha hai..."
            } else {
                ttsReady = false
                ttsStatus = "Phone ka text-to-speech engine start nahi ho paya."
            }
        }
    }


    val startNextBatchItem: () -> Unit = {
        if (!batchRunning) {
            Unit
        } else if (batchIndex >= batchQueue.size) {
            batchRunning = false
            generating = false
            tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
            tts.setSpeechRate(speed)
            ttsStatus = "Batch complete: $batchCompleted audio files save hui."
        } else {
            val item = batchQueue[batchIndex]
            val voice = tts.voices.orEmpty().firstOrNull {
                it.name == item.voiceName && !it.isNetworkConnectionRequired
            }
            if (voice == null) {
                batchRunning = false
                generating = false
                tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                tts.setSpeechRate(speed)
                ttsStatus = "Batch ${batchIndex + 1} ke liye selected offline voice ab available nahi hai."
            } else {
                val safeVoiceName = voice.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
                val fileName = "AI_Voice_Studio_Batch_${batchFileStamp}_${(batchIndex + 1).toString().padStart(2, '0')}_$safeVoiceName.wav"
                var outputUri: Uri? = null
                var outputFile: File? = null
                var outputDescriptor: ParcelFileDescriptor? = null
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val values = ContentValues().apply {
                            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/AI Voice Motion Studio")
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                        outputUri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                            ?: throw IllegalStateException("Phone storage mein batch audio file create nahi ho payi.")
                        outputDescriptor = context.contentResolver.openFileDescriptor(outputUri, "w")
                            ?: throw IllegalStateException("Batch audio file write ke liye open nahi hui.")
                    } else {
                        val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "AI Voice Motion Studio")
                        if (!folder.exists() && !folder.mkdirs()) throw IllegalStateException("Audio folder create nahi ho paya.")
                        outputFile = File(folder, fileName)
                    }
                    tts.stop()
                    tts.voice = voice
                    tts.setSpeechRate(speed)
                    pendingAudioUri = outputUri
                    pendingAudioFile = outputFile
                    pendingAudioName = fileName
                    pendingAudioDescriptor = outputDescriptor
                    pendingSpeechText = item.text
                    pendingAudioLanguage = when (voice.locale.language) {
                        "hi" -> "Hindi"
                        "en" -> "English"
                        else -> voice.locale.getDisplayLanguage(Locale.ENGLISH)
                    }
                    synchronized(speechRanges) { speechRanges.clear() }
                    speechSampleRate.set(0)
                    generatedAudioUri = null
                    generatedAudioFile = null
                    generatedAudioName = null
                    subtitleCues = emptyList()
                    generating = true
                    ttsStatus = "Batch ${batchIndex + 1}/${batchQueue.size}: ${voice.name} voice se audio ban rahi hai..."
                    val utteranceId = "batch-file-" + System.currentTimeMillis().toString()
                    val result = if (outputDescriptor != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        tts.synthesizeToFile(item.text, Bundle(), outputDescriptor!!, utteranceId)
                    } else {
                        tts.synthesizeToFile(item.text, Bundle(), outputFile!!, utteranceId)
                    }
                    if (result != TextToSpeech.SUCCESS) {
                        runCatching { outputDescriptor?.close() }
                        outputUri?.let { context.contentResolver.delete(it, null, null) }
                        outputFile?.delete()
                        pendingAudioUri = null
                        pendingAudioFile = null
                        pendingAudioName = null
                        pendingAudioDescriptor = null
                        pendingSpeechText = ""
                        generating = false
                        batchRunning = false
                        tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                        tts.setSpeechRate(speed)
                        ttsStatus = "Batch ${batchIndex + 1} par TTS error aaya; baaki audio nahi banayi gayi."
                    }
                } catch (error: Exception) {
                    runCatching { outputDescriptor?.close() }
                    outputUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
                    outputFile?.delete()
                    pendingAudioUri = null
                    pendingAudioFile = null
                    pendingAudioName = null
                    pendingAudioDescriptor = null
                    pendingSpeechText = ""
                    generating = false
                    batchRunning = false
                    tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                    tts.setSpeechRate(speed)
                    ttsStatus = error.message ?: "Batch audio file create nahi ho payi."
                }
            }
        }
    }
    val latestStartNextBatchItem = rememberUpdatedState(startNextBatchItem)

    val mergeBatchAudio: () -> Unit = {
        if (!mergingBatch && batchAudioParts.size >= 2 && batchAudioParts.size == batchQueue.size) {
            mergingBatch = true
            batchMergeMessage = "Story audio merge ho rahi hai..."
            val partsToMerge = batchAudioParts.toList()
            val storyFileName = "AI_Voice_Studio_Story_" +
                SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".wav"
            Thread({
                val tempFile = File(context.cacheDir, "story_merge_${System.currentTimeMillis()}.wav")
                val result = runCatching {
                    WavMerger.merge(context, partsToMerge, tempFile)
                    val validMergedWav = tempFile.exists() && tempFile.inputStream().use {
                        WavFileValidator.isValidPcm16(it)
                    }
                    if (!validMergedWav) {
                        throw IllegalStateException("Merged story WAV check pass nahi hua; incomplete file save nahi ki.")
                    }
                    var savedUri: Uri? = null
                    var savedFile: File? = null
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val values = ContentValues().apply {
                            put(MediaStore.Audio.Media.DISPLAY_NAME, storyFileName)
                            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                            put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/AI Voice Motion Studio")
                            put(MediaStore.MediaColumns.IS_PENDING, 1)
                        }
                        val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                            ?: throw IllegalStateException("Merged story ke liye storage file create nahi hui.")
                        try {
                            context.contentResolver.openOutputStream(uri, "w")?.use { output ->
                                tempFile.inputStream().use { input -> input.copyTo(output) }
                            } ?: throw IllegalStateException("Merged story file write ke liye open nahi hui.")
                            val validSavedWav = context.contentResolver.openInputStream(uri)?.use {
                                WavFileValidator.isValidPcm16(it)
                            } ?: false
                            if (!validSavedWav) {
                                throw IllegalStateException("Merged story file storage mein verify nahi hui.")
                            }
                            val published = context.contentResolver.update(
                                uri,
                                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                                null,
                                null
                            )
                            if (published <= 0) throw IllegalStateException("Merged story file publish nahi ho payi.")
                            savedUri = uri
                        } catch (error: Exception) {
                            runCatching { context.contentResolver.delete(uri, null, null) }
                            throw error
                        }
                    } else {
                        val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "AI Voice Motion Studio")
                        if (!folder.exists() && !folder.mkdirs()) {
                            throw IllegalStateException("Story audio folder create nahi ho paya.")
                        }
                        savedFile = File(folder, storyFileName)
                        tempFile.copyTo(savedFile!!, overwrite = true)
                        val validSavedWav = savedFile!!.inputStream().use {
                            WavFileValidator.isValidPcm16(it)
                        }
                        if (!validSavedWav) {
                            savedFile!!.delete()
                            throw IllegalStateException("Merged story file storage mein verify nahi hui.")
                        }
                    }
                    Pair(savedUri, savedFile)
                }
                tempFile.delete()
                mainHandler.post {
                    mergingBatch = false
                    result.onSuccess { (uri, file) ->
                        generatedAudioUri = uri
                        generatedAudioFile = file
                        generatedAudioName = storyFileName
                        subtitleCues = emptyList()
                        audioHistory = audioHistoryStore.add(
                            AudioHistoryEntry(
                                id = System.currentTimeMillis(),
                                title = storyFileName,
                                uri = uri?.toString(),
                                filePath = file?.absolutePath,
                                createdAt = System.currentTimeMillis(),
                                language = "Mixed voices",
                                wordCount = batchQueue.sumOf { TextMetrics.wordCount(it.text) }
                            )
                        )
                        batchMergeMessage = "Complete story audio Recent Audio mein save ho gayi."
                        ttsStatus = "Story audio ready: $storyFileName"
                    }.onFailure { error ->
                        batchMergeMessage = error.message ?: "Story audio merge nahi ho payi."
                    }
                }
            }, "batch-story-audio-merge").start()
        }
    }

    DisposableEffect(tts) {
        var disposed = false
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onBeginSynthesis(
                utteranceId: String?,
                sampleRateInHz: Int,
                audioFormat: Int,
                channelCount: Int
            ) {
                speechSampleRate.set(sampleRateInHz)
            }

            override fun onRangeStart(
                utteranceId: String?,
                start: Int,
                end: Int,
                frame: Int
            ) {
                synchronized(speechRanges) {
                    speechRanges.add(SpeechRange(start, end, frame))
                }
            }

            override fun onStart(utteranceId: String?) {
                mainHandler.post {
                    if (disposed) return@post
                    speaking = true
                    ttsStatus = "Awaaz chal rahi hai..."
                }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (disposed) return@post
                    speaking = false
                    ttsStatus = "Speech complete."
                    if (generating) {
                        runCatching { pendingAudioDescriptor?.close() }
                        pendingAudioDescriptor = null
                        val audioSaved = when {
                            pendingAudioUri != null -> {
                                val uri = pendingAudioUri!!
                                val validWav = runCatching {
                                    context.contentResolver.openInputStream(uri)?.use {
                                        WavFileValidator.isValidPcm16(it)
                                    } ?: false
                                }.getOrDefault(false)
                                val values = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                                val publishedRows = if (validWav) {
                                    runCatching {
                                        context.contentResolver.update(uri, values, null, null)
                                    }.getOrDefault(0)
                                } else {
                                    0
                                }
                                if (publishedRows > 0) {
                                    generatedAudioUri = uri
                                    true
                                } else {
                                    runCatching { context.contentResolver.delete(uri, null, null) }
                                    false
                                }
                            }
                            pendingAudioFile != null -> {
                                val file = pendingAudioFile!!
                                val validWav = file.exists() && runCatching {
                                    file.inputStream().use { WavFileValidator.isValidPcm16(it) }
                                }.getOrDefault(false)
                                if (validWav) {
                                    generatedAudioFile = file
                                    true
                                } else {
                                    runCatching { file.delete() }
                                    false
                                }
                            }
                            else -> false
                        }
                        if (!audioSaved) {
                            pendingAudioUri = null
                            pendingAudioFile = null
                            pendingAudioName = null
                            pendingSpeechText = ""
                            generating = false
                            subtitleCues = emptyList()
                            if (batchRunning) {
                                batchRunning = false
                                tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                                tts.setSpeechRate(speed)
                                ttsStatus = "Batch ${batchIndex + 1} ki audio save nahi ho payi; batch rok di gayi."
                            } else {
                                ttsStatus = "Audio bani, lekin phone mein save/publish nahi ho payi. Dobara try karo."
                            }
                            return@post
                        }
                        generatedAudioName = pendingAudioName ?: pendingAudioFile?.name ?: "AI Voice Studio audio.wav"
                        audioHistory = audioHistoryStore.add(
                            AudioHistoryEntry(
                                id = System.currentTimeMillis(),
                                title = generatedAudioName ?: "AI Voice Studio audio.wav",
                                uri = generatedAudioUri?.toString(),
                                filePath = generatedAudioFile?.absolutePath,
                                createdAt = System.currentTimeMillis(),
                                language = pendingAudioLanguage,
                                wordCount = TextMetrics.wordCount(pendingSpeechText)
                            )
                        )
                        if (batchRunning) {
                            batchAudioParts = batchAudioParts + BatchAudioPart(
                                generatedAudioUri,
                                generatedAudioFile,
                                generatedAudioName ?: "Batch segment ${batchIndex + 1}.wav"
                            )
                        }
                        val audioDuration = readAudioDurationMs(context, generatedAudioUri, generatedAudioFile)
                            .takeIf { it > 0L }
                            ?: (TextMetrics.estimateSeconds(TextMetrics.wordCount(pendingSpeechText), speed) * 1000L).coerceAtLeast(1000L)
                        val capturedRanges = synchronized(speechRanges) { speechRanges.toList() }
                        val sampleRate = speechSampleRate.get()
                        subtitleCues = SubtitleGenerator.generateBestEffort(
                            pendingSpeechText.trim(),
                            audioDuration,
                            sampleRate,
                            capturedRanges
                        )
                        pendingAudioUri = null
                        pendingAudioFile = null
                        pendingAudioName = null
                        pendingSpeechText = ""
                        generating = false
                        if (batchRunning) {
                            batchCompleted += 1
                            batchIndex += 1
                            if (stopBatchAfterCurrent) {
                                stopBatchAfterCurrent = false
                                batchRunning = false
                                tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                                tts.setSpeechRate(speed)
                                ttsStatus = "Batch roki gayi: $batchCompleted/${batchQueue.size} WAV files save hui."
                            } else if (batchIndex < batchQueue.size) {
                                mainHandler.post { latestStartNextBatchItem.value.invoke() }
                            } else {
                                batchRunning = false
                                stopBatchAfterCurrent = false
                                tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                                tts.setSpeechRate(speed)
                                ttsStatus = "Batch complete: $batchCompleted/${batchQueue.size} alag WAV files save hui."
                            }
                        } else {
                            ttsStatus = "Audio file save ho gayi: " + (generatedAudioName ?: "audio.wav")
                        }
                    }
                }
            }

            @Deprecated("Deprecated in Android API")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    if (disposed) return@post
                    speaking = false
                    ttsStatus = "Speech/audio generate nahi ho payi. Phone ki voice settings check karo."
                    if (generating) {
                        runCatching { pendingAudioDescriptor?.close() }
                        pendingAudioUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
                        pendingAudioFile?.let { runCatching { it.delete() } }
                        pendingAudioDescriptor = null
                        pendingAudioUri = null
                        pendingAudioFile = null
                        pendingAudioName = null
                        pendingSpeechText = ""
                        generating = false
                        if (batchRunning) {
                            batchRunning = false
                            tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                            tts.setSpeechRate(speed)
                            ttsStatus = "Batch ${batchIndex + 1} par speech error aaya; baaki files nahi banayi gayi."
                        }
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    if (disposed) return@post
                    speaking = false
                    ttsStatus = "Speech/audio error (" + errorCode + "). Phone ki voice settings check karo."
                    if (generating) {
                        runCatching { pendingAudioDescriptor?.close() }
                        pendingAudioUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
                        pendingAudioFile?.let { runCatching { it.delete() } }
                        pendingAudioDescriptor = null
                        pendingAudioUri = null
                        pendingAudioFile = null
                        pendingAudioName = null
                        pendingSpeechText = ""
                        generating = false
                        if (batchRunning) {
                            batchRunning = false
                            tts.voice = tts.voices.orEmpty().firstOrNull { it.name == selectedVoiceName }
                            tts.setSpeechRate(speed)
                            ttsStatus = "Batch ${batchIndex + 1} par speech error aaya; baaki files nahi banayi gayi."
                        }
                    }
                }
            }
        })
        onDispose {
            disposed = true
            tts.stop()
            runCatching { pendingAudioDescriptor?.close() }
            pendingAudioDescriptor = null
            pendingAudioUri?.let { runCatching { context.contentResolver.delete(it, null, null) } }
            pendingAudioFile?.let { runCatching { it.delete() } }
            pendingAudioUri = null
            pendingAudioFile = null
            pendingAudioName = null
            pendingSpeechText = ""
            tts.shutdown()
            audioPlayer?.release()
        }
    }

    LaunchedEffect(ttsInitialized, language) {
        if (ttsInitialized) {
            ttsReady = false
            tts.stop()
            val requestedLocale = if (language == "Hindi") Locale.forLanguageTag("hi-IN")
                else Locale.forLanguageTag("en-US")
            val matchingVoices = tts.voices.orEmpty()
                .filter { it.locale.language == requestedLocale.language && !it.isNetworkConnectionRequired }
                .sortedWith(
                    compareBy<Voice> { if (it.locale.country == requestedLocale.country) 0 else 1 }
                        .thenBy { it.name.lowercase(Locale.ROOT) }
                )
            availableVoices = matchingVoices
            val selected = matchingVoices.firstOrNull { it.name == selectedVoiceName }
                ?: matchingVoices.firstOrNull()
            if (selected != null) {
                selectedVoiceName = selected.name
                tts.voice = selected
                tts.setSpeechRate(speed)
                ttsReady = true
                ttsStatus = "Offline " + language + " voice ready: " + selected.name
            } else {
                selectedVoiceName = ""
                ttsStatus = "Is language ki offline voice phone mein installed nahi hai. Android Settings mein Text-to-speech voice download karo."
            }
        }
    }

    LaunchedEffect(ttsInitialized) {
        if (ttsInitialized) {
            batchVoices = tts.voices.orEmpty()
                .filter { !it.isNetworkConnectionRequired }
                .sortedWith(compareBy<Voice> { it.locale.language }.thenBy { it.name.lowercase(Locale.ROOT) })
        }
    }

    LaunchedEffect(speed, ttsInitialized) {
        if (ttsInitialized) tts.setSpeechRate(speed)
    }

    LaunchedEffect(language, speed, selectedVoiceName) {
        settings.edit().putString("language", language)
            .putFloat("speech_speed", speed)
            .putString("voice_name", selectedVoiceName)
            .apply()
    }

    val writeSubtitle: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            runCatching {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("Subtitle file save nahi ho payi.")
                output.bufferedWriter(Charsets.UTF_8).use {
                    it.write(SubtitleFormatter.format(subtitleCues, subtitleFormat))
                }
            }.onSuccess {
                ttsStatus = "Subtitle file save ho gayi."
            }.onFailure {
                ttsStatus = it.message ?: "Subtitle file save nahi ho payi."
            }
        }
    }
    val saveSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip"),
        onResult = writeSubtitle
    )
    val saveVttLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vtt"),
        onResult = writeSubtitle
    )

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && !importing) {
            importing = true
            val appContext = context.applicationContext
            val handler = Handler(Looper.getMainLooper())
            Thread({
                val result = runCatching { TextImport.read(appContext, uri) }
                handler.post {
                    importing = false
                    result.onSuccess {
                        text = it
                        importMessage = "File se text import ho gaya."
                    }.onFailure {
                        importMessage = it.message ?: "File read nahi ho payi."
                    }
                }
            }, "document-import").start()
        }
    }

    val words = TextMetrics.wordCount(text)
    val chars = TextMetrics.characterCount(text)
    val estimate = TextMetrics.estimateLabel(words, speed)

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Text("AI Voice & Motion Studio", fontWeight = FontWeight.Bold)
            })
        }
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Text to Speech",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Hindi aur English text ko phone ki installed offline voice se suno.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Language", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = language == "Hindi",
                            enabled = !generating && !speaking,
                            onClick = { language = "Hindi" },
                            label = { Text("हिन्दी") }
                        )
                        FilterChip(
                            selected = language == "English",
                            enabled = !generating && !speaking,
                            onClick = { language = "English" },
                            label = { Text("English") }
                        )
                    }
                    Text("Voice status", style = MaterialTheme.typography.titleSmall)
                    Text(
                        ttsStatus,
                        color = if (ttsReady) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Installed offline voice", style = MaterialTheme.typography.titleSmall)
                    Box {
                        OutlinedButton(
                            enabled = availableVoices.isNotEmpty() && !speaking && !generating,
                            onClick = { voiceMenuExpanded = true }
                        ) {
                            Text(availableVoices.firstOrNull { it.name == selectedVoiceName }?.let {
                                it.name + " (" + it.locale.displayName + ")"
                            } ?: "No offline voice available")
                        }
                        DropdownMenu(
                            expanded = voiceMenuExpanded,
                            onDismissRequest = { voiceMenuExpanded = false }
                        ) {
                            availableVoices.forEach { voice ->
                                DropdownMenuItem(
                                    text = { Text(voice.name + " • " + voice.locale.displayName) },
                                    onClick = {
                                        voiceMenuExpanded = false
                                        tts.stop()
                                        val result = tts.setVoice(voice)
                                        if (result == TextToSpeech.SUCCESS) {
                                            selectedVoiceName = voice.name
                                            ttsReady = true
                                            ttsStatus = "Selected offline voice: " + voice.name
                                        } else {
                                            ttsStatus = "Ye voice select nahi ho payi."
                                        }
                                    }
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        enabled = ttsReady && !speaking && !generating,
                        onClick = {
                            val sample = if (language == "Hindi")
                                "नमस्ते! यह आपकी चुनी हुई हिंदी आवाज़ का नमूना है।"
                            else "Hello! This is a preview of your selected English voice."
                            val result = tts.speak(sample, TextToSpeech.QUEUE_FLUSH, Bundle(), "voice-preview")
                            ttsStatus = if (result == TextToSpeech.SUCCESS)
                                "Selected voice preview chal raha hai..."
                            else "Voice preview start nahi ho paya."
                        }
                    ) { Text("Preview voice") }
                    Text(
                        "Voice ka naam Android TTS provider deta hai. Male/Female label tabhi dikhaya ja sakta hai jab provider reliable gender metadata de; app naam se gender guess nahi karti.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Your text", style = MaterialTheme.typography.titleMedium)
                        Text("$words words", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        enabled = !generating,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 7,
                        placeholder = { Text("Yahan apna text likho ya paste karo...") }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { text = ""; importMessage = null }) {
                            Text("Clear")
                        }
                        OutlinedButton(
                            enabled = !importing,
                            onClick = {
                                importLauncher.launch(
                                    arrayOf(
                                        "text/plain",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                    )
                                )
                            }
                        ) {
                            Text(if (importing) "Importing..." else "Import TXT / DOCX")
                        }
                    }
                    Text(
                        "Characters: $chars    •    Estimated audio: $estimate",
                        style = MaterialTheme.typography.bodySmall
                    )
                    importMessage?.let {
                        Text(it, color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Voice settings", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Speaking speed")
                        Text("%.2f×".format(speed))
                    }
                    Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.7f..1.3f, enabled = !generating)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Advanced pause settings")
                        Switch(checked = advanced, onCheckedChange = { advanced = it })
                    }
                    if (advanced) {
                        PauseControl("Comma pause", commaPause) { commaPause = it }
                        PauseControl("Sentence pause", sentencePause) { sentencePause = it }
                        PauseControl("Paragraph pause", paragraphPause) { paragraphPause = it }
                    }
                    Text(
                        "Custom pause controls abhi device TTS par apply nahi hote; punctuation pauses voice engine handle karta hai.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                        val fileName = "AI_Voice_Studio_$stamp.wav"
                        val speechText = text.trim()
                        pendingSpeechText = speechText
                        pendingAudioLanguage = language
                        tts.stop()
                        generatedAudioUri = null
                        generatedAudioFile = null
                        generatedAudioName = null
                        subtitleCues = emptyList()
                        synchronized(speechRanges) { speechRanges.clear() }
                        speechSampleRate.set(0)
                        var outputUri: Uri? = null
                        var outputFile: File? = null
                        var outputDescriptor: ParcelFileDescriptor? = null
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val values = ContentValues().apply {
                                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/AI Voice Motion Studio")
                                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                                }
                                outputUri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                                    ?: throw IllegalStateException("Phone storage mein audio file create nahi ho payi.")
                                outputDescriptor = context.contentResolver.openFileDescriptor(outputUri, "w")
                                    ?: throw IllegalStateException("Audio file write ke liye open nahi hui.")
                            } else {
                                val folder = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "AI Voice Motion Studio")
                                if (!folder.exists() && !folder.mkdirs()) throw IllegalStateException("Audio folder create nahi ho paya.")
                                outputFile = File(folder, fileName)
                            }
                            pendingAudioUri = outputUri
                            pendingAudioFile = outputFile
                            pendingAudioName = fileName
                            pendingAudioDescriptor = outputDescriptor
                            generating = true
                            ttsStatus = "Audio file ban rahi hai..."
                            val utteranceId = "file-" + System.currentTimeMillis().toString()
                            val result = when {
                                outputDescriptor != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                                    tts.synthesizeToFile(speechText, Bundle(), outputDescriptor!!, utteranceId)
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                                    tts.synthesizeToFile(speechText, Bundle(), outputFile!!, utteranceId)
                                else ->
                                    tts.synthesizeToFile(
                                        speechText,
                                        Bundle(),
                                        outputFile!!,
                                        utteranceId
                                    )
                            }
                            if (result != TextToSpeech.SUCCESS) {
                                generating = false
                                runCatching { outputDescriptor?.close() }
                                outputUri?.let { context.contentResolver.delete(it, null, null) }
                                outputFile?.delete()
                                pendingAudioUri = null
                                pendingAudioFile = null
                                pendingAudioName = null
                                pendingAudioDescriptor = null
                                pendingSpeechText = ""
                                ttsStatus = "TTS provider audio file generate nahi kar paya."
                            }
                        } catch (error: Exception) {
                            generating = false
                            runCatching { outputDescriptor?.close() }
                            outputUri?.let { context.contentResolver.delete(it, null, null) }
                            outputFile?.delete()
                            pendingAudioUri = null
                            pendingAudioFile = null
                            pendingAudioName = null
                            pendingAudioDescriptor = null
                            pendingSpeechText = ""
                            ttsStatus = error.message ?: "Audio file create nahi ho payi."
                        }
                    },
                    enabled = ttsReady && text.isNotBlank() && !speaking && !generating,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (generating) "Audio ban rahi hai..." else "Awaaz banao", modifier = Modifier.padding(vertical = 7.dp))
                }
                OutlinedButton(
                    onClick = {
                        tts.stop()
                        speaking = false
                        ttsStatus = "Speech rok di gayi."
                    },
                    enabled = speaking
                ) {
                    Text("Stop")
                }
            }
            BatchGenerationCard(
                availableVoices = batchVoices,
                initialVoiceName = selectedVoiceName,
                enabled = ttsReady && !speaking && !generating,
                running = batchRunning,
                stopAfterCurrentPending = stopBatchAfterCurrent,
                onStopAfterCurrent = {
                    if (batchRunning && !stopBatchAfterCurrent) {
                        stopBatchAfterCurrent = true
                        ttsStatus = "Current segment save hone ke baad batch ruk jayegi."
                    }
                },
                completed = batchCompleted,
                total = batchQueue.size,
                mergeAvailable = batchCompleted == batchQueue.size &&
                    batchQueue.size >= 2 && batchAudioParts.size == batchQueue.size && !batchRunning,
                merging = mergingBatch,
                mergeMessage = batchMergeMessage,
                onSourceChanged = {
                    batchAudioParts = emptyList()
                    batchQueue = emptyList()
                    batchIndex = 0
                    batchCompleted = 0
                    batchMergeMessage = null
                },
                onMergeBatch = { mergeBatchAudio() },
                onStartBatch = { items ->
                    batchQueue = items
                    batchIndex = 0
                    batchCompleted = 0
                    stopBatchAfterCurrent = false
                    batchAudioParts = emptyList()
                    batchMergeMessage = null
                    batchFileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                    batchRunning = true
                    generatedAudioUri = null
                    generatedAudioFile = null
                    generatedAudioName = null
                    subtitleCues = emptyList()
                    startNextBatchItem()
                }
            )

            if (audioHistory.isNotEmpty()) {
                Card {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Recent audio", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = {
                                audioHistoryStore.clear()
                                audioHistory = emptyList()
                            }) { Text("Clear list") }
                        }
                        Text(
                            "Isse sirf Recent Audio ki list clear hogi. Saved WAV files Music folder mein rahengi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        audioHistory.take(10).forEach { entry ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.title, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        entry.language + " • " + entry.wordCount + " words • " +
                                            SimpleDateFormat("dd MMM, HH:mm", LocalLocale.current.platformLocale)
                                                .format(Date(entry.createdAt)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = {
                                    val file = entry.filePath?.let(::File)
                                    if (entry.uri != null || file?.exists() == true) {
                                        generatedAudioUri = entry.uri?.let(Uri::parse)
                                        generatedAudioFile = file
                                        generatedAudioName = entry.title
                                        ttsStatus = "History se audio select ho gayi."
                                    } else {
                                        audioHistory = audioHistoryStore.remove(entry.id)
                                        ttsStatus = "Audio file nahi mili; history entry hata di."
                                    }
                                }) { Text("Open") }
                                OutlinedButton(onClick = {
                                    audioHistory = audioHistoryStore.remove(entry.id)
                                }) { Text("Remove from list") }
                            }
                        }
                    }
                }
            }

            generatedAudioName?.let { name ->
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Generated audio", style = MaterialTheme.typography.titleMedium)
                        Text(name, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "Saved location: Music/AI Voice Motion Studio"
                            else "Saved location: " + (generatedAudioFile?.absolutePath ?: "App Music folder"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                runCatching {
                                    audioPlayer?.release()
                                    val player = MediaPlayer()
                                    val uri = generatedAudioUri
                                    if (uri != null) player.setDataSource(context, uri)
                                    else player.setDataSource(generatedAudioFile!!.absolutePath)
                                    player.setOnCompletionListener { it.release(); audioPlayer = null }
                                    player.prepare()
                                    player.start()
                                    audioPlayer = player
                                    ttsStatus = "Saved audio play ho rahi hai."
                                }.onFailure { ttsStatus = it.message ?: "Audio play nahi ho payi." }
                            }) { Text("Play file") }
                            if (generatedAudioUri != null) {
                                OutlinedButton(onClick = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "audio/wav"
                                        putExtra(Intent.EXTRA_STREAM, generatedAudioUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share audio file"))
                                }) { Text("Share") }
                            }
                        }
                    }
                }
            }
            if (subtitleCues.isNotEmpty()) {
                Card {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Subtitles", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Audio duration ke hisaab se sentence-wise timing. Exact word-level sync abhi available nahi hai.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = subtitleFormat == SubtitleFormat.SRT,
                                onClick = { subtitleFormat = SubtitleFormat.SRT },
                                label = { Text("SRT") }
                            )
                            FilterChip(
                                selected = subtitleFormat == SubtitleFormat.VTT,
                                onClick = { subtitleFormat = SubtitleFormat.VTT },
                                label = { Text("VTT") }
                            )
                        }
                        Text("${subtitleCues.size} subtitle cues ready", style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(
                            onClick = {
                                val baseName = (generatedAudioName ?: "AI_Voice_Studio").removeSuffix(".wav")
                                if (subtitleFormat == SubtitleFormat.SRT) {
                                    saveSrtLauncher.launch("$baseName.srt")
                                } else {
                                    saveVttLauncher.launch("$baseName.vtt")
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save ${subtitleFormat.name} subtitle")
                        }
                    }
                }
            }
            Text(
                "Ye pehla device-voice mode hai. Voice phone ke TTS provider ki hai; app model ya voice files bundle nahi karti. Offline availability phone aur downloaded voice par depend karti hai.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PauseControl(label: String, value: Int, onValueChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label)
            Text("$value ms", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 0f..3000f
        )
    }
}


private fun readAudioDurationMs(
    context: android.content.Context,
    uri: Uri?,
    file: File?
): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        if (uri != null) retriever.setDataSource(context, uri)
        else if (file != null) retriever.setDataSource(file.absolutePath)
        else return 0L
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        runCatching { retriever.release() }
    }
}
