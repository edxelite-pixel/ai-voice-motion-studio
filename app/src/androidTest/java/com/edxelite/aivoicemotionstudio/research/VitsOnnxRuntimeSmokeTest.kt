package com.edxelite.aivoicemotionstudio.research

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.lang.reflect.Array
import java.nio.LongBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Research-only compatibility test. This does not add ONNX Runtime to the
 * production app dependency graph or select a production voice model.
 */
@RunWith(AndroidJUnit4::class)
class VitsOnnxRuntimeSmokeTest {
    @Test
    fun exportedVitsGraphRunsOnAndroidCpuForVariableTextLengths() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val modelFile = File(context.cacheDir, "tiny-vits.onnx")
        context.assets.open("tiny-vits.onnx").use { input ->
            modelFile.outputStream().use { output -> input.copyTo(output) }
        }

        val environment = OrtEnvironment.getEnvironment()
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(1)
        val session = environment.createSession(modelFile.absolutePath, options)

        try {
            assertEquals(setOf("text"), session.inputNames)
            assertEquals(setOf("wav", "att_w", "duration"), session.outputNames)

            for (length in listOf(2, 6)) {
                val tokenIds = LongArray(length) { index -> (index + 1).toLong() }
                val inputTensor = OnnxTensor.createTensor(
                    environment,
                    LongBuffer.wrap(tokenIds),
                    longArrayOf(length.toLong()),
                )

                try {
                    session.run(mapOf("text" to inputTensor)).use { result ->
                        assertEquals(3, result.size())
                        for (entry in result) {
                            val tensor = entry.value as? OnnxTensor
                            assertNotNull("Output ${entry.key} must be a tensor", tensor)
                            assertFiniteValues(tensor!!.value, entry.key)
                        }
                    }
                } finally {
                    inputTensor.close()
                }
            }

            Log.i("VitsOnnxRuntimeSmoke", "PASS: Android ONNX Runtime CPU inference for text lengths 2 and 6")
        } finally {
            session.close()
            options.close()
        }
    }

    private fun assertFiniteValues(value: Any?, outputName: String) {
        assertNotNull("Output $outputName must not be null", value)
        when (value) {
            is Float -> assertTrue("Non-finite value in $outputName", value.isFinite())
            is Double -> assertTrue("Non-finite value in $outputName", value.isFinite())
            else -> {
                if (value!!.javaClass.isArray) {
                    for (index in 0 until Array.getLength(value)) {
                        assertFiniteValues(Array.get(value, index), outputName)
                    }
                }
            }
        }
    }
}
