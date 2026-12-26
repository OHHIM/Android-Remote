package com.androidremote.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.androidremote.app.tv.Trace
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The sleep timer: turns the TV off after a while. It runs on the phone as an alarm, so it fires
 * with the app closed; [SleepTimerReceiver] then connects to the TV and calls
 * [RemoteController.turnOff], which never turns a TV on.
 *
 * The alarm is exact when the phone allows the app exact alarms, otherwise Android may run it a
 * few minutes late while the phone is idle.
 */
class SleepTimer(
    private val context: Context,
    private val controller: RemoteController,
    private val trace: Trace,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    /** Turns the TV off [minutes] from now, replacing any timer already set. */
    fun start(minutes: Int) {
        val at = sleepTimerEnd(now(), minutes)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        if (exact) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
        }
        controller.updateSettings { it.copy(sleepTimerAt = at) }
        trace("Sleep timer: TV off in $minutes min (${if (exact) "exact" else "may run a little late"})")
    }

    fun cancel() {
        alarms.cancel(alarmIntent())
        controller.updateSettings { it.copy(sleepTimerAt = 0L) }
        trace("Sleep timer: cancelled")
    }

    /** The alarm went off: forget the timer and turn the TV off. */
    suspend fun fire() {
        controller.updateSettings { it.copy(sleepTimerAt = 0L) }
        trace("Sleep timer: time is up")
        controller.turnOff("Sleep timer")
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, SleepTimerReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Runs [SleepTimer.fire] when the alarm goes off, even with the app closed. */
class SleepTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val container = (context.applicationContext as RemoteApp).container
        container.launch {
            try {
                // A receiver gets about half a minute; connecting usually takes a second.
                withTimeoutOrNull(RECEIVER_LIMIT_MS) { container.sleepTimer.fire() }
            } finally {
                pending.finish()
            }
        }
    }
}

private const val RECEIVER_LIMIT_MS = 25_000L

/** When a timer of [minutes] started at [startMs] ends. */
fun sleepTimerEnd(startMs: Long, minutes: Int): Long = startMs + minutes * 60_000L

/** Minute choices on the timer's minute wheel. */
val SLEEP_MINUTE_STEPS: List<Int> = (0..55 step 5).toList()

/** Hour choices on the timer's hour wheel. */
val SLEEP_HOUR_STEPS: List<Int> = (0..12).toList()
