package ke.grif.app

import android.app.*
import android.content.*
import android.media.RingtoneManager
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

data class GrifCall(val id: Int, val name: String, val category: String, val at: Long, val ring: Int, val repeatMin: Int, val on: Boolean)

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("grif", Context.MODE_PRIVATE)
    fun load(c: Context): List<GrifCall> {
        val a = JSONArray(prefs(c).getString("calls", "[]"))
        return List(a.length()) { a.getJSONObject(it) }.map {
            GrifCall(it.getInt("id"), it.getString("name"), it.getString("category"), it.getLong("at"), it.getInt("ring"), it.getInt("repeat"), it.getBoolean("on"))
        }
    }
    private fun write(c: Context, list: List<GrifCall>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("category", it.category).put("at", it.at).put("ring", it.ring).put("repeat", it.repeatMin).put("on", it.on)) }
        prefs(c).edit().putString("calls", a.toString()).apply()
    }
    fun save(c: Context, call: GrifCall) {
        write(c, load(c).filter { it.id != call.id } + call)
        Alarms.set(c, call)
    }
    fun delete(c: Context, call: GrifCall) {
        Alarms.set(c, call.copy(on = false))
        write(c, load(c).filter { it.id != call.id })
    }
}

object Alarms {
    fun canBeExact(c: Context) = Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    fun set(c: Context, call: GrifCall) {
        val manager = c.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(c, call.id, Intent(c, RingReceiver::class.java).putExtra("id", call.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.cancel(pending)
        syncReminder(c, call)
        if (!call.on) return
        // An alarm-clock alarm is not held back by battery saving.
        if (canBeExact(c)) {
            val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(call.at, show), pending)
        } else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, call.at, pending)
    }
    fun next(call: GrifCall): GrifCall {
        if (call.repeatMin == 0) return call.copy(on = false)
        var at = call.at
        while (at <= System.currentTimeMillis()) at += call.repeatMin * 60_000L
        return call.copy(at = at)
    }
}

class RingReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val call = Store.load(c).find { it.id == intent.getIntExtra("id", -1) && it.on } ?: return
        val manager = c.getSystemService(NotificationManager::class.java)
        // Silent channel: RingService makes the sound.
        val channel = NotificationChannel("grif_ring", "Incoming GRIF calls", NotificationManager.IMPORTANCE_HIGH)
        channel.setSound(null, null)
        manager.createNotificationChannel(channel)
        val open = Intent(c, IncomingActivity::class.java).putExtra("name", call.name).putExtra("category", call.category).putExtra("ring", call.ring).putExtra("id", call.id)
        val screen = PendingIntent.getActivity(c, call.id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(c, 0, Intent(c, RingService::class.java), PendingIntent.FLAG_IMMUTABLE)
        val note = Notification.Builder(c, "grif_ring")
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(call.name)
            .setContentText("GRIF simulated call (" + call.category + "). Tap to answer.")
            .setContentIntent(screen)
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_CALL)
            .setFullScreenIntent(screen, true)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build()
        runCatching {
            c.startForegroundService(Intent(c, RingService::class.java).putExtra("note", note).putExtra("id", call.id).putExtra("ring", call.ring))
        }.onFailure { manager.notify(call.id, note) }
        Store.save(c, Alarms.next(call))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) = restore(c)

    companion object {
        // Sets every active alarm again. A call missed in the last 10 minutes rings shortly.
        fun restore(c: Context) {
            if (c is MainActivity) greet(c)
            val now = System.currentTimeMillis()
            Store.load(c).filter { it.on }.forEach {
                Store.save(c, when {
                    it.at > now -> it
                    now - it.at < 600_000L -> it.copy(at = now + 15_000L)
                    else -> Alarms.next(it)
                })
            }
        }
    }
}

class IncomingActivity : ComponentActivity() {
    private var stop: () -> Unit = {}
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        stopService(Intent(this, RingService::class.java))
        getSystemService(NotificationManager::class.java).cancel(intent.getIntExtra("id", 0))
        val tone = RingtoneManager.getRingtone(this, ringUri(this))
        if (Build.VERSION.SDK_INT >= 28) tone?.isLooping = true
        val vibrator = getSystemService(Vibrator::class.java)
        val handler = Handler(Looper.getMainLooper())
        tone?.play()
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0))
        stop = { handler.removeCallbacksAndMessages(null); tone?.stop(); vibrator.cancel() }
        handler.postDelayed({ finish() }, intent.getIntExtra("ring", 30) * 1000L)
        setContent {
            GrifTheme {
                var answered by remember { mutableStateOf(false) }
                var ended by remember { mutableStateOf(false) }
                if (ended) CheckIn { finish() }
                else Column(Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CallerPhoto(intent.getStringExtra("name") ?: "")
                        Text(intent.getStringExtra("name") ?: "", style = MaterialTheme.typography.displaySmall)
                        Text(intent.getStringExtra("category") ?: "")
                        Text(if (answered) "Connected" else "GRIF simulated call")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                        Button({ if (answered && checkInOn(this@IncomingActivity)) ended = true else finish() }) { Text(if (answered) "End" else "Decline") }
                        if (!answered) Button({ stop(); answered = true; recordAnswered(this@IncomingActivity, intent.getStringExtra("name") ?: "") }) { Text("Answer") }
                    }
                }
            }
        }
    }
    override fun onStop() {
        super.onStop()
        stop()
        finish()
    }
}
