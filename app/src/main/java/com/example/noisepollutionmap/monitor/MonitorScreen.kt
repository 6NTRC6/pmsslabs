package com.example.noisepollutionmap.monitor

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.noisepollutionmap.helpers.AiNoiseState

@Composable
fun MonitorScreen(
    vm: MonitorViewModel,
    modifier: Modifier = Modifier
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        vm.onAction(MonitorAction.PermissionChanged(isGranted))
    }

    // Request mic permission automatically on first launch if not yet granted
    LaunchedEffect(Unit) {
        if (!state.hasPermission) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Listen to one-time Toast events
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is MonitorEvent.ShowMessage -> {
                    Toast.makeText(context, event.text, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    MonitorContent(
        state = state,
        onAction = vm::onAction,
        onRequestPermission = {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        },
        modifier = modifier
    )
}

@Composable
fun MonitorContent(
    state: MonitorState,
    onAction: (MonitorAction) -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zoneColor = when (state.noiseZone) {
        NoiseZone.QUIET -> Color(0xFF2E7D32)
        NoiseZone.MODERATE -> Color(0xFFEF6C00)
        NoiseZone.HAZARDOUS -> Color(0xFFC62828)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Noise Pollution Map",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        if (!state.hasPermission) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Для вимірювання рівня шуму потрібен доступ до мікрофона.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(onClick = onRequestPermission) {
                        Text("Надати дозвіл")
                    }
                }
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Поточний рівень шуму",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "%.1f dB".format(state.currentDb),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = zoneColor
                    )

                    // Graphical indicator reacting to noise changes (0..100 dB -> 0f..1f)
                    LinearProgressIndicator(
                        progress = { (state.currentDb / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp),
                        color = zoneColor
                    )

                    Text(
                        text = "Статус: ${state.noiseZone.label}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = zoneColor,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "Пікове значення: %.1f dB".format(state.peakDb),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (state.isListening) "Сенсор активний" else "Сенсор на паузі",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val syncColor = when (state.syncStatus) {
                SyncStatus.SYNCED -> Color(0xFF2E7D32)
                SyncStatus.PENDING -> Color(0xFFC62828)
                SyncStatus.SYNCING -> Color(0xFFEF6C00)
                SyncStatus.IDLE -> Color(0xFF757575)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = syncColor.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(syncColor, CircleShape)
                    )
                    Text(
                        text = "Хмарна синхронізація: ${state.syncStatus.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = syncColor
                    )
                }
            }

            val ai = state.aiPrediction
            val aiColor = when (ai.state) {
                AiNoiseState.CALM -> Color(0xFF2E7D32)
                AiNoiseState.DYNAMIC_NOISE -> Color(0xFFEF6C00)
                AiNoiseState.ANOMALY -> Color(0xFFC62828)
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "AI Insights (On-Device YAMNet)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Клас: ${ai.topLabel} (${(ai.confidence * 100).toInt()}%)",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = aiColor
                    )
                    Text(
                        text = "Режим: ${ai.state.label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = aiColor
                    )
                    Text(
                        text = "Частота запису в БД: кожні ${state.saveIntervalMs / 1000.0} с",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (ai.topDetails.isNotEmpty()) {
                        Text(
                            text = ai.topDetails.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(
                onClick = { onAction(MonitorAction.ResetPeak) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Скинути пік")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MonitorContentPreview() {
    MonitorContent(
        state = MonitorState(
            currentDb = 64.5f,
            peakDb = 78.2f,
            noiseZone = NoiseZone.MODERATE,
            isListening = true,
            hasPermission = true
        ),
        onAction = {},
        onRequestPermission = {}
    )
}