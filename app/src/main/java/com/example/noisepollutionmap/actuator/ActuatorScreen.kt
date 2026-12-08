package com.example.noisepollutionmap.actuator

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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

@Composable
fun ActuatorScreen(
    vm: ActuatorViewModel,
    currentDb: Float,
    autoAlertActive: Boolean,
    modifier: Modifier = Modifier
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is ActuatorEvent.ShowMessage -> {
                    Toast.makeText(context, event.text, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    ActuatorContent(
        state = state,
        currentDb = currentDb,
        autoAlertActive = autoAlertActive,
        onAction = vm::onAction,
        modifier = modifier
    )
}

@Composable
fun ActuatorContent(
    state: ActuatorState,
    currentDb: Float,
    autoAlertActive: Boolean,
    onAction: (ActuatorAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val lampColor = if (state.remoteLedOn) Color(0xFFFFB300) else Color(0xFF424242)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Керування актуаторами",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        // Cloud-to-Device Remote Control Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(lampColor, CircleShape)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Дистанційна лампа (Firebase)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (state.remoteLedOn) "Статус: УВІМКНЕНО (ON)" else "Статус: ВИМКНЕНО (OFF)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.remoteLedOn) Color(0xFFEF6C00) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Гілка: control/led_status",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Local Automatic Control Card (DecisionEngine)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Автоматичне керування (DecisionEngine)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Поріг спрацювання: > 75.0 dB",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Поточний шум: %.1f dB".format(currentDb),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = if (autoAlertActive) "Стан: ТРИВОГА (Актуатор активовано)" else "Стан: Норма",
                    color = if (autoAlertActive) Color(0xFFC62828) else Color(0xFF2E7D32),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Manual Control Panel
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Manual Control",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Ліхтарик / Прожектор", fontWeight = FontWeight.Medium)
                        Text(
                            text = if (state.hasFlashHardware) {
                                "Апаратний спалах доступний"
                            } else {
                                "Спалах відсутній (віртуальний режим)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.isFlashlightOn,
                        onCheckedChange = { checked ->
                            onAction(ActuatorAction.ToggleFlashlight(checked))
                        }
                    )
                }

                Button(
                    onClick = { onAction(ActuatorAction.TriggerVibrationAlarm) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Тест вібросигналу (Активацій: ${state.alarmCount})")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ActuatorContentPreview() {
    ActuatorContent(
        state = ActuatorState(remoteLedOn = true, isFlashlightOn = true, hasFlashHardware = true),
        currentDb = 78.5f,
        autoAlertActive = true,
        onAction = {}
    )
}