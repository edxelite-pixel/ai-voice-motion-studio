package com.edxelite.aivoicemotionstudio.onnxsmoke

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.lang.reflect.Array
import java.nio.LongBuffer
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var runButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply {
            textSize = 16f
            text = "Test-only app. This checks a tiny synthetic VITS graph, not a Hindi/English voice model.\n\nTap the button to test ONNX Runtime CPU inference on this phone."
        }
        runButton = Button(this).apply {
            text = "Run Android CPU inference test"
            setOnClickListener { runInferenceTest() }
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            setPadding(24, 32, 24, 24)
            addView(runButton, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            addView(status, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        setContentView(ScrollView(this).apply { addView(content) })
    }

    private fun runInferenceTest() {
        runButton.isEnabled = false
        status.text = "Model load aur CPU inference test chal raha hai..."
        executor.execute {
            val outcome = runCatching { executeInferenceChecks() }
            runOnUiThread {
                runButton.isEnabled = true
                status.text = outcome.fold(
                    onSuccess = { it },
                    onFailure = { error ->
                        "FAIL: ${error.javaClass.simpleName}: ${error.message ?: "unknown error"}\n\nAgar possible ho toh ye poora message share karna."
                    },
                )
            }
        }
    }

    private fun executeInferenceChecks(): String {
        val modelFile = File(cacheDir, "tiny-vits.onnx")
        assets.open("tiny-vits.onnx").use { input ->
            modelFile.outputStream().use { output -> input.copyTo(output) }
        }
        check(modelFile.length() > 0L) { "ONNX model asset is empty" }

        val environment = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(1)
        val session = environment.createSession(modelFile.absolutePath, options)

        try {
            check(session.inputNames == setOf("text")) {
                "Unexpected model inputs: ${session.inputNames}"
            }
            check(session.outputNames == setOf("wav", "att_w", "duration")) {
                "Unexpected model outputs: ${session.outputNames}"
            }

            for (length in listOf(2, 6)) {
                val tokenIds = LongArray(length) { index -> (index + 1).toLong() }
                val inputTensor = OnnxTensor.createTensor(
                    environment,
                    LongBuffer.wrap(tokenIds),
                    longArrayOf(length.toLong()),
                )
                try {
                    val result = session.run(mapOf("text" to inputTensor))
                    try {
                        check(result.size() == 3) { "Expected 3 model outputs, got ${result.size()}" }
                        for (entry in result) {
                            val tensor = entry.value as? OnnxTensor
                                ?: error("Output ${entry.key} is not a tensor")
                            assertFiniteValues(tensor.value, entry.key)
                        }
                    } finally {
                        result.close()
                    }
                } finally {
                    inputTensor.close()
                }
            }

            val message = "PASS: ONNX Runtime CPU inference succeeded on this Android phone.\n\nTested input lengths: 2 and 6 tokens.\nAll 3 outputs were present and finite.\n\nImportant: this is a synthetic test graph, not the final Hindi/English voice model."
            Log.i("VitsAndroidSmoke", message)
            return message
        } finally {
            session.close()
            options.close()
        }
    }

    private fun assertFiniteValues(value: Any?, outputName: String) {
        check(value != null) { "Output $outputName is null" }
        when (value) {
            is Number -> check(value.toDouble().isFinite()) {
                "Non-finite value in output $outputName"
            }
            else -> if (value.javaClass.isArray) {
                for (index in 0 until Array.getLength(value)) {
                    assertFiniteValues(Array.get(value, index), outputName)
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
