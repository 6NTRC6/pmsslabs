package com.example.noisepollutionmap

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.noisepollutionmap.ble.BleScreen
import com.example.noisepollutionmap.ble.BleViewModel
import com.example.noisepollutionmap.monitor.MonitorAction
import com.example.noisepollutionmap.monitor.MonitorScreen
import com.example.noisepollutionmap.monitor.MonitorViewModel
import com.example.noisepollutionmap.ui.theme.NoisePollutionMapTheme
import com.example.noisepollutionmap.actuator.ActuatorScreen
import com.example.noisepollutionmap.actuator.ActuatorViewModel
import com.example.noisepollutionmap.analytics.AnalyticsScreen
import com.example.noisepollutionmap.analytics.AnalyticsViewModel

class MainActivity : ComponentActivity() {

    private val monitorVm: MonitorViewModel by viewModels()
    private val bleVm: BleViewModel by viewModels()
    private val actuatorVm: ActuatorViewModel by viewModels()
    private val analyticsVm: AnalyticsViewModel by viewModels()


    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoisePollutionMapTheme {
                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                val tabs = listOf("Монітор", "BLE Hub", "Актуатори", "Аналітика")
                val monitorState by monitorVm.state.collectAsStateWithLifecycle()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        PrimaryTabRow(selectedTabIndex = selectedTab) {
                            tabs.forEachIndexed { index, title ->
                                Tab(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    text = { Text(title) }
                                )
                            }
                        }

                        when (selectedTab) {
                            0 -> MonitorScreen(vm = monitorVm)
                            1 -> BleScreen(vm = bleVm, currentDb = monitorState.currentDb)
                            2 -> ActuatorScreen(
                                vm = actuatorVm,
                                currentDb = monitorState.currentDb,
                                autoAlertActive = monitorState.autoAlertActive
                            )
                            3 -> AnalyticsScreen(vm = analyticsVm)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        monitorVm.onAction(MonitorAction.Start)
    }

    override fun onPause() {
        monitorVm.onAction(MonitorAction.Stop)
        super.onPause()
    }
}