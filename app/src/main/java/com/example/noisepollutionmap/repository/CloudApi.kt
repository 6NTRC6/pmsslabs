package com.example.noisepollutionmap.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.io.IOException

class CloudApi(private val context: Context) {

    private val readingsRef = Firebase.database.getReference("noise_readings")
    private val ledControlRef = Firebase.database.getReference("control/led_status")

    suspend fun upload(payload: SensorPayload) {
        if (!isOnline()) {
            throw IOException("No internet connection")
        }

        withTimeout(5_000L) {
            readingsRef.push().setValue(payload).await()
        }
        Log.d("CloudSync", "Uploaded: ${payload.value} dB (${payload.zone})")
    }

    fun observeLedStatus(): Flow<Boolean> = callbackFlow {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val raw = snapshot.value
                val isOn = when (raw) {
                    is Boolean -> raw
                    is String -> raw.equals("true", ignoreCase = true) || raw.equals("ON", ignoreCase = true)
                    is Number -> raw.toInt() != 0
                    else -> false
                }
                Log.d("CloudControl", "control/led_status changed -> $isOn (raw=$raw)")
                trySend(isOn)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w("CloudControl", "Firebase listener cancelled: ${error.message}")
            }
        }

        ledControlRef.addValueEventListener(listener)
        awaitClose { ledControlRef.removeEventListener(listener) }
    }

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}