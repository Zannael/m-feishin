package com.devop.m_feishin.data.connectivity

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Emits the device's battery state so playback can scale back prefetch/buffering when
 * the device is running low and not charging — buffering far ahead burns CPU/radio and
 * is wasteful when there may not be enough battery to play that audio.
 */
@Singleton
class BatteryObserver @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val batteryStatus: Flow<BatteryStatus> = callbackFlow {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) { trySend(parse(intent)) }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        // registerReceiver with ACTION_BATTERY_CHANGED returns the current sticky intent.
        val sticky = context.registerReceiver(receiver, filter)
        if (sticky != null) trySend(parse(sticky))
        awaitClose { runCatching { context.unregisterReceiver(receiver) } }
    }.distinctUntilChanged()

    private fun parse(intent: Intent): BatteryStatus {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryStatus(percent = percent, charging = charging)
    }
}

data class BatteryStatus(
    val percent: Int,
    val charging: Boolean,
) {
    /** Conservative-mode trigger: low and not actively charging. */
    val lowPower: Boolean get() = !charging && percent in 0..20
}
