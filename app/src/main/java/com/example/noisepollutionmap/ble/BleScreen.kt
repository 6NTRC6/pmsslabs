package com.example.noisepollutionmap.ble

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.noisepollutionmap.helpers.BleConnectionState
import com.example.noisepollutionmap.helpers.VirtualBleDevice

@Composable
fun BleScreen(
    vm: BleViewModel,
    currentDb: Float,
    modifier: Modifier = Modifier
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val blePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Proceed with Mock BLE scan regardless so emulator testing always works
        vm.onAction(BleAction.ScanDevices)
    }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is BleEvent.ShowMessage -> {
                    Toast.makeText(context, event.text, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BleContent(
        state = state,
        currentDb = currentDb,
        onAction = vm::onAction,
        onScanClick = {
            blePermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            )
        },
        modifier = modifier
    )
}

@Composable
fun BleContent(
    state: BleState,
    currentDb: Float,
    onAction: (BleAction) -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when (state.connectionState) {
        BleConnectionState.CONNECTED,
        BleConnectionState.DATA_TRANSFER -> Color(0xFF2E7D32)
        BleConnectionState.SCANNING,
        BleConnectionState.CONNECTING -> Color(0xFFEF6C00)
        BleConnectionState.DISCONNECTED -> Color(0xFFC62828)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Status header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BLE IoT Хаб",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Surface(
                color = statusColor.copy(alpha = 0.15f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = state.connectionState.label,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Scan button + ProgressBar
        Button(
            onClick = onScanClick,
            enabled = !state.isScanning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (state.isScanning) "Сканування..." else "Пошук пристроїв")
        }

        if (state.isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Discovered devices list
        if (state.discoveredDevices.isNotEmpty()) {
            Text(
                text = "Знайдені пристрої",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            state.discoveredDevices.forEach { device ->
                val isThisConnected = state.connectedDevice?.address == device.address
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.name, fontWeight = FontWeight.Bold)
                            Text(
                                "${device.address} • ${device.rssi} dBm",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isThisConnected) {
                            OutlinedButton(onClick = { onAction(BleAction.Disconnect) }) {
                                Text("Відключити")
                            }
                        } else {
                            Button(
                                onClick = { onAction(BleAction.ConnectTo(device)) },
                                enabled = state.connectionState == BleConnectionState.DISCONNECTED
                            ) {
                                Text("Підключити")
                            }
                        }
                    }
                }
            }
        }

        // Command panel
        Text(
            text = "Відправка даних на пристрій",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onAction(BleAction.SendCommand("PING")) },
                modifier = Modifier.weight(1f)
            ) {
                Text("PING")
            }
            OutlinedButton(
                onClick = {
                    val formatted = "%.1f".format(currentDb)
                    onAction(BleAction.SendCommand("NOISE:${formatted}dB"))
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Надіслати dB")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.commandInput,
                onValueChange = { onAction(BleAction.CommandChanged(it)) },
                label = { Text("Команда (напр. SET_LIMIT:75)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { onAction(BleAction.SendCommand(state.commandInput)) }) {
                Text("Send")
            }
        }

        // In-app Terminal Log
        Text(
            text = "Термінал обміну BLE",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(Color(0xFF121212), RoundedCornerShape(8.dp))
                .padding(10.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (state.logs.isEmpty()) {
                Text(
                    text = "> Очікування підключення...",
                    color = Color(0xFF888888),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            } else {
                Text(
                    text = state.logs.joinToString("\n"),
                    color = Color(0xFF80E27E),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BleContentPreview() {
    BleContent(
        state = BleState(
            connectionState = BleConnectionState.CONNECTED,
            discoveredDevices = listOf(
                VirtualBleDevice("NoiseHub-IoT-20", "AA:BB:CC:DD:20:01", -52)
            ),
            connectedDevice = VirtualBleDevice("NoiseHub-IoT-20", "AA:BB:CC:DD:20:01", -52),
            logs = listOf("[12:01:05] TX -> [7a100003]: NOISE:68.4dB")
        ),
        currentDb = 68.4f,
        onAction = {},
        onScanClick = {}
    )
}