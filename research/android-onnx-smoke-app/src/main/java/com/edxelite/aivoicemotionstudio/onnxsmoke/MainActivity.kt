package com.edxelite.aivoicemotionstudio.onnxsmoke

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.edxelite.aivoicemotionstudio.model.VerifiedModelInstaller
import ai.dvitts.DviTTS
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.lang.reflect.Array
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * Isolated research-only probe for the real DviTTS-Nano phone package.
 * It is intentionally not wired into the production TTS app.
 */
class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var importButton: Button
    private lateinit var loadButton: Button
    private lateinit var generateButton: Button
    private lateinit var textInput: EditText

    private val modelDirectory: File
        get() = File(filesDir, "verified-dvitts-nano")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply {
            textSize = 15f
            text = "REAL DviTTS-Nano Android probe\n\n1. Select a ZIP made from the official phone-only model snapshot.\n2. The app checks the ZIP SHA-256 during import and verifies the publisher manifest.\n3. Load the five real ONNX graphs with Android ONNX Runtime.\n4. Run a small real Silero VAD CPU inference.\n\nThis is a research-only app; it does not change the production TTS app."
        }
        importButton = Button(this).apply {
            text = "Select and verify model ZIP"
            setOnClickListener { chooseModelArchive() }
        }
        loadButton = Button(this).apply {
            text = "Load real ONNX graphs + run VAD"
            isEnabled = modelDirectory.isDirectory
            setOnClickListener { runRealModelProbe() }
        }

        textInput = EditText(this).apply {
            setText("नमस्ते, आप कैसे हैं?")
            hint = "Hindi text to speak"
            minLines = 2
        }
        generateButton = Button(this).apply {
            text = "Generate Hindi speech (offline)"
            isEnabled = modelDirectory.isDirectory
            setOnClickListener { runSpeechGeneration() }
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(24, 28, 24, 24)
            addView(importButton, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(loadButton, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(textInput, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(generateButton, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(status, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        setContentView(ScrollView(this).apply { addView(content) })
    }

    private fun chooseModelArchive() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream",
            ))
        }
        startActivityForResult(intent, REQUEST_MODEL_ZIP)
    }

    @Deprecated("Used for broad Android API 26+ compatibility in this test-only app.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_MODEL_ZIP || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        importButton.isEnabled = false
        loadButton.isEnabled = false
        status.text = "ZIP copy aur SHA-256 verification chal rahi hai..."
        executor.execute {
            val outcome = runCatching { importSelectedArchive(uri) }
            runOnUiThread {
                importButton.isEnabled = true
                loadButton.isEnabled = outcome.isSuccess
                generateButton.isEnabled = outcome.isSuccess
                status.text = outcome.fold(
                    onSuccess = { it },
                    onFailure = { error -> failureText("IMPORT", error) },
                )
            }
        }
    }

    private fun importSelectedArchive(uri: Uri): String {
        val stagedArchive = File(cacheDir, "selected-dvitts-model.zip")
        val digest = MessageDigest.getInstance("SHA-256")
        var copiedBytes = 0L
        contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(stagedArchive).use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    copiedBytes += count
                    check(copiedBytes <= 512L * 1024 * 1024) {
                        "Selected ZIP is larger than the 512 MB test limit."
                    }
                    digest.update(buffer, 0, count)
                    output.write(buffer, 0, count)
                }
            }
        } ?: error("Android could not open the selected ZIP.")
        check(copiedBytes > 0L) { "Selected ZIP is empty." }

        val archiveSha256 = digest.digest().toHex()
        try {
            val installed = VerifiedModelInstaller.install(
                input = FileInputStream(stagedArchive),
                targetDirectory = modelDirectory,
                expectedArchiveSha256 = archiveSha256,
            )
            return "PASS: real DviTTS-Nano package imported.\n\nZIP bytes: $copiedBytes\nSelected ZIP SHA-256: $archiveSha256\nManifest-verified files: ${installed.verifiedFiles}\nModel directory: ${installed.modelDirectory.absolutePath}\n\nNext tap: Load real ONNX graphs + run VAD."
        } finally {
            stagedArchive.delete()
        }
    }

    private fun runRealModelProbe() {
        importButton.isEnabled = false
        loadButton.isEnabled = false
        generateButton.isEnabled = false
        status.text = "Real ONNX graphs load ho rahe hain; VAD inference bhi chalega..."
        executor.execute {
            val outcome = runCatching { executeRealModelProbe() }
            runOnUiThread {
                importButton.isEnabled = true
                loadButton.isEnabled = true
                generateButton.isEnabled = true
                status.text = outcome.fold(
                    onSuccess = { it },
                    onFailure = { error -> failureText("ONNX", error) },
                )
            }
        }
    }

    private fun executeRealModelProbe(): String {
        check(modelDirectory.isDirectory) { "Verified model package is not installed. Select its ZIP first." }
        val config = JSONObject(File(modelDirectory, "config.json").readText(Charsets.UTF_8))
        val files = config.getJSONObject("files")
        val environment = OrtEnvironment.getEnvironment()
        val report = StringBuilder()
        report.append("DviTTS-Nano real Android ONNX probe\n")
        report.append("ONNX Runtime Android: 1.32.0\n")
        report.append("CPU threads: 4\n\n")

        for (key in listOf("s1", "mf", "dec", "wm", "vad")) {
            val relative = files.getString(key)
            val graph = File(modelDirectory, relative).canonicalFile
            check(graph.toPath().startsWith(modelDirectory.canonicalFile.toPath()) && graph.isFile) {
                "Unsafe or missing graph for $key: $relative"
            }
            val options = OrtSession.SessionOptions()
            options.setIntraOpNumThreads(4)
            val started = SystemClock.elapsedRealtime()
            try {
                environment.createSession(graph.absolutePath, options).use { session ->
                    val elapsed = SystemClock.elapsedRealtime() - started
                    report.append("PASS $key: session created in ${elapsed} ms\n")
                    report.append("  file: $relative (${graph.length()} bytes)\n")
                    report.append("  inputs: ${session.inputNames.joinToString()}\n")
                    report.append("  outputs: ${session.outputNames.joinToString()}\n")
                    if (key == "vad") {
                        runVadInference(environment, session)
                        report.append("  real VAD CPU inference: PASS (output and state finite)\n")
                    }
                }
            } catch (error: Throwable) {
                throw IllegalStateException(
                    "Android ONNX Runtime failed while loading/running '$key' ($relative): ${error.javaClass.simpleName}: ${error.message}",
                    error,
                )
            } finally {
                options.close()
            }
            report.append("\n")
        }

        report.append("PASS: all five real DviTTS-Nano ONNX sessions were created on this Android device.\n")
        report.append("PASS: real Silero VAD graph executed on CPU with finite outputs.\n\n")
        report.append("Boundary: this is not yet the full DviTTS speech pipeline. S1, MF, decoder and waveform graphs were session-load tested only; their full pipeline inputs/outputs and generated speech are not tested here.")
        val message = report.toString()
        Log.i("DviTTSRealAndroidProbe", message)
        return message
    }

    private fun runSpeechGeneration() {
        val text = textInput.text.toString().trim()
        if (text.isEmpty()) { status.text = "Pehle Hindi text likho."; return }
        importButton.isEnabled = false
        loadButton.isEnabled = false
        generateButton.isEnabled = false
        status.text = "Streaming mode: chhote text chunks generate karke ek WAV file ban rahi hai..."
        executor.execute {
            var engine: DviTTS? = null
            val output = File(filesDir, "dvitts-nano-streaming.wav")
            val outcome = runCatching {
                val started = SystemClock.elapsedRealtime()
                engine = DviTTS(modelDirectory, threads = 4, watermark = true, trim = true, memMode = "all")
                val voice = engine!!.index.entries.firstOrNull { it.value["lang"] == "hi" }?.key
                    ?: engine!!.voices().firstOrNull()
                    ?: error("No preset voice found in the imported model.")
                val duration = writeStreamingWav(output, text, voice, engine!!)
                check(duration > 0.0) { "Streaming output is empty." }
                val elapsed = SystemClock.elapsedRealtime() - started
                "PASS: chunked speech generated into one WAV file.\n\nVoice: $voice\nSample rate: ${engine!!.sr} Hz mono\nAudio duration: %.2f seconds\nGeneration + model load: ${elapsed} ms\nMode: sequential chunks; one chunk held in memory at a time\nWAV: ${output.absolutePath}".format(duration)
            }
            engine?.close()
            runOnUiThread {
                importButton.isEnabled = true
                loadButton.isEnabled = true
                generateButton.isEnabled = true
                status.text = outcome.fold(
                    onSuccess = { message -> playWavFile(output); message + "\n\nPlayback started from the saved WAV file." },
                    onFailure = { error -> failureText("SPEECH", error) },
                )
            }
        }
    }

    /**
     * Generates sentence/word-bounded requests sequentially and appends each result directly
     * to one PCM WAV. It deliberately never concatenates the complete document in a FloatArray.
     */
    private fun writeStreamingWav(file: File, text: String, voice: String, engine: DviTTS): Double {
        val chunks = splitTextForStreaming(text, maxChars = 180)
        require(chunks.isNotEmpty()) { "No speakable text was found." }
        val sampleRate = engine.sr
        var totalSamples = 0L
        FileOutputStream(file).use { out ->
            out.write(ByteArray(44)) // reserve the standard PCM WAV header
            for ((index, chunk) in chunks.withIndex()) {
                val audio = engine.say(chunk, voice, seed = index.toLong())
                check(audio.isNotEmpty() && audio.any { it.isFinite() && it != 0f }) {
                    "Chunk ${index + 1}/${chunks.size} produced empty or silent audio."
                }
                val pcm = java.nio.ByteBuffer.allocate(16 * 1024).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                for (sample in audio) {
                    if (pcm.remaining() < 2) {
                        out.write(pcm.array(), 0, pcm.position())
                        pcm.clear()
                    }
                    pcm.putShort((sample.coerceIn(-1f, 1f) * 32767).toInt().toShort())
                }
                if (pcm.position() > 0) out.write(pcm.array(), 0, pcm.position())
                totalSamples += audio.size.toLong()
                // Keep the same short inter-chunk pause used by the model's built-in splitter.
                if (index < chunks.lastIndex) {
                    val silenceSamples = (sampleRate * 0.2).toInt()
                    val silence = ByteArray(8192)
                    var remainingBytes = silenceSamples * 2
                    while (remainingBytes > 0) {
                        val count = minOf(remainingBytes, silence.size)
                        out.write(silence, 0, count)
                        remainingBytes -= count
                    }
                    totalSamples += silenceSamples.toLong()
                }
                // Drop the completed chunk before the next model call.
            }
            val dataBytes = totalSamples * 2L
            check(dataBytes <= 0xFFFFFFFFL - 36L) { "WAV exceeds the standard 4 GB RIFF limit." }
            val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray()).putInt((36L + dataBytes).toInt()).put("WAVE".toByteArray())
                .put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
                .putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
                .put("data".toByteArray()).putInt(dataBytes.toInt())
            out.flush()
            java.io.RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0)
                raf.write(header.array())
            }
        }
        return totalSamples.toDouble() / sampleRate
    }

    private fun splitTextForStreaming(text: String, maxChars: Int): List<String> {
        val sentences = text.trim().split(Regex("(?<=[।!?。])\\s+|(?<=[.!?])\\s+"))
            .filter { it.isNotBlank() }
        val result = ArrayList<String>()
        var current = StringBuilder()
        fun flush() {
            if (current.isNotEmpty()) {
                result.add(current.toString().trim())
                current = StringBuilder()
            }
        }
        for (sentence in sentences) {
            val words = sentence.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            for (word in words) {
                val extra = if (current.isEmpty()) word.length else word.length + 1
                if (current.isNotEmpty() && current.length + extra > maxChars) flush()
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            }
            flush()
        }
        flush()
        return result
    }

    private fun playWavFile(file: File) {
        val player = android.media.MediaPlayer()
        try {
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener { it.release() }
            player.setOnErrorListener { mp, _, _ -> mp.release(); true }
            player.prepare()
            player.start()
        } catch (error: Throwable) {
            player.release()
            status.text = status.text.toString() + "\nPlayback error: ${error.message}"
        }
    }

    private fun runVadInference(environment: OrtEnvironment, session: OrtSession) {
        check(session.inputNames == setOf("input", "state", "sr")) {
            "Unexpected VAD inputs: ${session.inputNames}"
        }
        check(session.outputNames == setOf("output", "stateN")) {
            "Unexpected VAD outputs: ${session.outputNames}"
        }

        val audio = OnnxTensor.createTensor(
            environment,
            FloatBuffer.wrap(FloatArray(512)),
            longArrayOf(1, 512),
        )
        val state = OnnxTensor.createTensor(
            environment,
            FloatBuffer.wrap(FloatArray(2 * 1 * 128)),
            longArrayOf(2, 1, 128),
        )
        val sampleRate = OnnxTensor.createTensor(
            environment,
            LongBuffer.wrap(longArrayOf(16_000L)),
            longArrayOf(),
        )
        try {
            session.run(mapOf("input" to audio, "state" to state, "sr" to sampleRate)).use { result ->
                check(result.size() == 2) { "Expected two VAD outputs, got ${result.size()}" }
                for (entry in result) {
                    val tensor = entry.value as? OnnxTensor
                        ?: error("VAD output ${entry.key} is not a tensor.")
                    assertFiniteValues(tensor.value, entry.key)
                }
            }
        } finally {
            audio.close()
            state.close()
            sampleRate.close()
        }
    }

    private fun assertFiniteValues(value: Any?, outputName: String) {
        check(value != null) { "Output $outputName is null." }
        when (value) {
            is Number -> check(value.toDouble().isFinite()) {
                "Non-finite value in output $outputName."
            }
            else -> if (value.javaClass.isArray) {
                for (index in 0 until Array.getLength(value)) {
                    assertFiniteValues(Array.get(value, index), outputName)
                }
            }
        }
    }

    private fun failureText(stage: String, error: Throwable): String =
        "FAIL [$stage]: ${error.javaClass.simpleName}: ${error.message ?: "unknown error"}\n\nPlease share this full message."

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_MODEL_ZIP = 701
    }
}
