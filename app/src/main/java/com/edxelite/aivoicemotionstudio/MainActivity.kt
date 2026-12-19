package com.edxelite.aivoicemotionstudio

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.edxelite.aivoicemotionstudio.tts.TextImport
import com.edxelite.aivoicemotionstudio.tts.TextMetrics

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
    var text by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf("Hindi") }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var commaPause by rememberSaveable { mutableIntStateOf(220) }
    var sentencePause by rememberSaveable { mutableIntStateOf(300) }
    var paragraphPause by rememberSaveable { mutableIntStateOf(600) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var importing by rememberSaveable { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && !importing) {
            importing = true
            val appContext = context.applicationContext
            val mainHandler = Handler(Looper.getMainLooper())
            Thread({
                val result = runCatching { TextImport.read(appContext, uri) }
                mainHandler.post {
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
                Text("Text to Speech", style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold)
                Text(
                    "Hindi aur English text ko offline awaaz mein badalne ke liye studio.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Language", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = language == "Hindi",
                            onClick = { language = "Hindi" },
                            label = { Text("हिन्दी") }
                        )
                        FilterChip(
                            selected = language == "English",
                            onClick = { language = "English" },
                            label = { Text("English") }
                        )
                    }
                    Text("Voice", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Voice options model aur voice-data license audit complete hone ke baad unlock honge.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    Text("Characters: $chars    •    Estimated audio: $estimate",
                        style = MaterialTheme.typography.bodySmall)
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
                    Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.7f..1.3f)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Advanced pause settings")
                        Switch(checked = advanced, onCheckedChange = { advanced = it })
                    }
                    if (advanced) {
                        PauseControl("Comma pause", commaPause) { commaPause = it }
                        PauseControl("Sentence pause", sentencePause) { sentencePause = it }
                        PauseControl("Paragraph pause", paragraphPause) { paragraphPause = it }
                    }
                }
            }

            Button(
                onClick = { },
                enabled = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Awaaz banao", modifier = Modifier.padding(vertical = 7.dp))
            }
            Text(
                "Offline speech engine abhi connect nahi hai. Model, voice assets aur runtime ki license verification ke baad hi generation enable hogi.",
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
