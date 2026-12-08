package com.example.noisepollutionmap.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.data.ExtraStore
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TimeLabelsKey = ExtraStore.Key<List<String>>()
private val TimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

@Composable
fun AnalyticsScreen(
    vm: AnalyticsViewModel,
    modifier: Modifier = Modifier
) {
    val state by vm.state.collectAsStateWithLifecycle()

    AnalyticsContent(
        state = state,
        onAction = vm::onAction,
        modifier = modifier
    )
}

@Composable
fun AnalyticsContent(
    state: AnalyticsState,
    onAction: (AnalyticsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val zoneId = remember { ZoneId.systemDefault() }

    LaunchedEffect(state.records) {
        if (state.records.size >= 2) {
            val labels = state.records.map { record ->
                Instant.ofEpochMilli(record.timestamp).atZone(zoneId).format(TimeFormatter)
            }
            val values = state.records.map { it.sensorValue }

            modelProducer.runTransaction {
                lineModel { series(values) }
                extras { store -> store[TimeLabelsKey] = labels }
            }
        }
    }

    val bottomValueFormatter = remember {
        CartesianValueFormatter { context, x, _ ->
            val labels = context.model.extraStore.getOrNull(TimeLabelsKey)
            val index = x.toInt()
            if (labels != null && index in labels.indices) {
                labels[index]
            } else {
                ""
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Аналітика (Room DB)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = { onAction(AnalyticsAction.ClearHistory) }) {
                Text("Очистити")
            }
        }

        // Summary metrics
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                MetricItem("Записів", "${state.records.size}")
                MetricItem("Середній", "%.1f dB".format(state.averageDb))
                MetricItem("Максимум", "%.1f dB".format(state.maxDb))
                MetricItem("Тривог", "${state.triggerCount}")
            }
        }

        // Real-time LineChart
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Динаміка шуму (останні 50 вимірів)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (state.records.size < 2) {
                    Text(
                        text = "Збір даних... Для побудови графіка потрібно мінімум 2 записи.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 32.dp)
                    )
                } else {
                    ProvideVicoTheme(rememberM3VicoTheme()) {
                        CartesianChartHost(
                            chart = rememberCartesianChart(
                                rememberLineCartesianLayer(
                                    lineProvider = LineCartesianLayer.LineProvider.series(
                                        LineCartesianLayer.Line(
                                            fill = LineCartesianLayer.LineFill.single(
                                                Fill(MaterialTheme.colorScheme.primary)
                                            )
                                        )
                                    )
                                ),
                                startAxis = VerticalAxis.rememberStart(),
                                bottomAxis = HorizontalAxis.rememberBottom(
                                    valueFormatter = bottomValueFormatter
                                )
                            ),
                            modelProducer = modelProducer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                    }
                }
            }
        }

        // History list (newest first)
        Text(
            text = "Історія спрацювань",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(state.records.reversed(), key = { it.id }) { record ->
                val timeText = remember(record.timestamp) {
                    Instant.ofEpochMilli(record.timestamp).atZone(zoneId).format(TimeFormatter)
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "%.1f dB".format(record.sensorValue),
                                fontWeight = FontWeight.Bold,
                                color = if (record.actionTriggered) Color(0xFFC62828) else Color(0xFF2E7D32)
                            )
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = buildString {
                                append(if (record.actionTriggered) "ТРИВОГА" else "Норма")
                                append(" • ")
                                append(if (record.synced) "Synced" else "Local")
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}