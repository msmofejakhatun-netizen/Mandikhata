package com.example.ui.components

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.DraftBillItem
import com.example.data.model.SabjiItemDto
import com.example.ui.theme.LocalMandiColors
import com.example.ui.theme.MonoAmountSmall
import com.example.util.Formatters
import com.example.util.MandiVoiceParser
import com.example.util.ParsedVoiceItem
import com.example.util.VoiceRateSource
import kotlin.math.sin

private enum class VoiceLocaleOption(val tag: String, val label: String) {
    HINGLISH_IN("en-IN", "Hinglish (en-IN)"),
    HINDI_IN("hi-IN", "हिन्दी (hi-IN)")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceBillingBottomSheet(
    masterItems: List<SabjiItemDto>,
    onDismiss: () -> Unit,
    onItemsRecognized: (List<DraftBillItem>) -> Unit
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val speechAvailable = remember(context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }

    var selectedLocale by remember { mutableStateOf(VoiceLocaleOption.HINGLISH_IN) }
    var isListening by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var liveTranscript by remember { mutableStateOf("") }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var listenTrigger by remember { mutableIntStateOf(0) }
    var manualFallbackText by remember { mutableStateOf("") }
    var hasCommittedResult by remember { mutableStateOf(false) }

    val speechRecognizer = remember(speechAvailable) {
        if (speechAvailable) SpeechRecognizer.createSpeechRecognizer(context) else null
    }

    val previewParsed: List<ParsedVoiceItem> = remember(liveTranscript, masterItems) {
        if (liveTranscript.isBlank()) emptyList()
        else MandiVoiceParser.parseTranscript(liveTranscript, masterItems)
    }

    fun startListeningInternal(recognizer: SpeechRecognizer?, localeTag: String) {
        if (recognizer == null) return
        voiceError = null
        liveTranscript = ""
        hasCommittedResult = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
        }
        try {
            isListening = true
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListening = false
            voiceError = "Mic start nahi ho paya. Dobara koshish karein."
        }
    }

    DisposableEffect(speechRecognizer) {
        if (speechRecognizer != null) {
            speechRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceError = null
                }

                override fun onBeginningOfSpeech() {
                    isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    rmsLevel = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    isListening = false
                    rmsLevel = 0f
                }

                override fun onError(error: Int) {
                    isListening = false
                    rmsLevel = 0f
                    voiceError = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "Awaaz samajh nahi aayi. Kripya saaf bolein: \"5 kilo aloo, 2 kilo tamatar\""
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "Koi awaaz nahi sunayi di. Mic par tap karke dobara bolein."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network slow hai. Dobara koshish karein ya neeche type karein."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Mic permission required hai. Settings mein audio allow karein."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            "Speech service busy hai. Ek second baad retry karein."
                        else ->
                            "Voice sunne mein dikkat aayi (code $error). Dobara bolein."
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    rmsLevel = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val bestTranscript = matches.firstOrNull().orEmpty()
                    if (bestTranscript.isBlank()) {
                        voiceError = "Kuch sunayi nahi diya. Dobara bolein."
                        return
                    }
                    liveTranscript = bestTranscript
                    // Try primary match first, then alternate recognition hypotheses if needed
                    val parsed = matches
                        .asSequence()
                        .map { MandiVoiceParser.parseTranscript(it, masterItems) }
                        .firstOrNull { it.isNotEmpty() }
                        .orEmpty()

                    if (parsed.isNotEmpty() && !hasCommittedResult) {
                        hasCommittedResult = true
                        onItemsRecognized(parsed.map { it.toDraftBillItem() })
                    } else if (parsed.isEmpty()) {
                        voiceError = "\"$bestTranscript\" mein koi sabji item nahi mila. Jaise bolein: \"5 kilo aloo, 2 kilo tamatar\""
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        liveTranscript = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }

        onDispose {
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            } catch (_: Exception) {
                // Ignore cleanup exceptions
            }
        }
    }

    // Automatically begin listening when sheet opens or locale/retry changes
    LaunchedEffect(speechRecognizer, selectedLocale, listenTrigger) {
        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel()
            } catch (_: Exception) {
                // Safe cancel
            }
            startListeningInternal(speechRecognizer, selectedLocale.tag)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Bol Kar Item Jodein",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )

            // Language toggle: Hinglish (en-IN) / Hindi (hi-IN)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoiceLocaleOption.entries.forEach { option ->
                    FilterChip(
                        selected = selectedLocale == option,
                        onClick = {
                            if (selectedLocale != option) {
                                selectedLocale = option
                            }
                        },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("voice_locale_${option.tag}")
                    )
                }
            }

            if (speechAvailable) {
                // Pulsing Mic + Live Waveform Visualizer
                PulsingVoiceVisualizer(
                    isListening = isListening,
                    rmsLevel = rmsLevel,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    accentColor = mandiColors.saleText
                )

                Text(
                    text = if (isListening) {
                        "Sun raha hoon… Boliye jaise:\n\"5 kilo aloo, 2.5 kilo tamatar aur 500 gram mirchi\""
                    } else {
                        "Boliye jaise: \"5 kilo aloo 25 rupaye ke bhav se, aadha kilo pyaz\""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Live partial speech transcript card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isListening) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else mandiColors.subtleBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (liveTranscript.isBlank()) {
                                if (isListening) "Listening…" else "Tap mic below to speak"
                            } else {
                                "“$liveTranscript”"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (liveTranscript.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("voice_live_transcript")
                        )

                        if (previewParsed.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                previewParsed.forEach { parsed ->
                                    val isMissingRate = parsed.rateSource == VoiceRateSource.MISSING_NEEDS_INPUT
                                    Surface(
                                        color = if (isMissingRate) mandiColors.saleContainer
                                        else mandiColors.clearContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = buildString {
                                                append("${Formatters.formatQuantity(parsed.quantity)} ${parsed.unit} ${parsed.itemName}")
                                                if (parsed.rate > 0.0) {
                                                    append(" • ${Formatters.formatRupees(parsed.rate)}")
                                                } else {
                                                    append(" • Rate?")
                                                }
                                            },
                                            style = MonoAmountSmall,
                                            color = if (isMissingRate) mandiColors.saleText
                                            else mandiColors.clearText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!voiceError.isNullOrBlank()) {
                    Surface(
                        color = mandiColors.dueContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = voiceError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = mandiColors.dueText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Controls: Stop & Add / Retry Speaking
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isListening) {
                        OutlinedButton(
                            onClick = {
                                speechRecognizer?.stopListening()
                                isListening = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("voice_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Stop")
                        }
                        if (previewParsed.isNotEmpty()) {
                            Button(
                                onClick = {
                                    if (!hasCommittedResult) {
                                        hasCommittedResult = true
                                        speechRecognizer?.cancel()
                                        onItemsRecognized(previewParsed.map { it.toDraftBillItem() })
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("voice_add_partial_button")
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add (${previewParsed.size})")
                            }
                        }
                    } else {
                        Button(
                            onClick = { listenTrigger += 1 },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("voice_retry_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Dobara Bolein (Tap Mic)")
                        }
                    }
                }
            } else {
                // Device without Google Speech Service (e.g. minimal emulator): smart Hinglish dictation fallback
                Surface(
                    color = mandiColors.saleContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.MicOff, contentDescription = null, tint = mandiColors.saleText)
                        Text(
                            text = "Is device par Speech Recognition service installed nahi hai. Aap keyboard mic ya neeche Hinglish sentence likh kar turant items parse kar sakte hain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mandiColors.saleText
                        )
                    }
                }

                OutlinedTextField(
                    value = manualFallbackText,
                    onValueChange = { manualFallbackText = it },
                    label = { Text("Hinglish Bill Sentence") },
                    placeholder = { Text("5 kilo aloo, 2.5 kilo tamatar aur 500 gram mirchi") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_fallback_input")
                )

                val fallbackParsed = remember(manualFallbackText, masterItems) {
                    MandiVoiceParser.parseTranscript(manualFallbackText, masterItems)
                }

                Button(
                    onClick = {
                        if (fallbackParsed.isNotEmpty()) {
                            onItemsRecognized(fallbackParsed.map { it.toDraftBillItem() })
                        }
                    },
                    enabled = fallbackParsed.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("voice_fallback_parse_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (fallbackParsed.isEmpty()) "Type items to parse"
                        else "Add ${fallbackParsed.size} Parsed Items"
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PulsingVoiceVisualizer(
    isListening: Boolean,
    rmsLevel: Float,
    primaryColor: Color,
    accentColor: Color
) {
    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.28f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_ring_pulse"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val smoothRms by animateFloatAsState(
        targetValue = if (isListening) (0.28f + rmsLevel * 0.72f) else 0.12f,
        animationSpec = tween(120),
        label = "rms_smooth"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(92.dp)
        ) {
            if (isListening) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(primaryColor.copy(alpha = 0.16f))
                )
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(if (isListening) primaryColor else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = if (isListening) "Listening" else "Microphone idle",
                    tint = if (isListening) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Animated 11-bar waveform responding to live microphone RMS amplitude
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(34.dp)
        ) {
            val barCount = 11
            val gap = size.width / (barCount * 2f)
            val barWidth = gap
            val centerY = size.height / 2f

            for (i in 0 until barCount) {
                val distFromCenter = kotlin.math.abs(i - (barCount - 1) / 2f) / ((barCount - 1) / 2f)
                val envelope = 1f - (distFromCenter * 0.55f)
                val wave = if (isListening) {
                    (0.55f + 0.45f * sin(wavePhase + i * 0.7f)) * smoothRms * envelope
                } else {
                    0.18f * envelope
                }
                val barHeight = (size.height * wave).coerceAtLeast(6f)
                val x = i * (barWidth + gap) + gap / 2f
                val barColor = if (isListening) {
                    if (i % 3 == 0) accentColor else primaryColor
                } else {
                    primaryColor.copy(alpha = 0.25f)
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
