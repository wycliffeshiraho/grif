package ke.grif.app

import android.app.*
import android.content.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Calendar

private val presets = listOf(
    "\uD83D\uDCBC Escape a boring meeting" to "Work reminder",
    "\uD83D\uDEAA Leave an uncomfortable conversation" to "Home",
    "\u2615 Take a personal break" to "Break time",
    "\uD83D\uDCC5 Appointment reminder" to "Appointment",
    "\u2728 Create a custom escape" to ""
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickEscapes() {
    val context = LocalContext.current
    var open by remember { mutableIntStateOf(-1) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Text("Quick Escapes", style = MaterialTheme.typography.titleLarge)
        presets.forEachIndexed { i, (title, label) ->
            Card(onClick = { open = if (open == i) -1 else i }, modifier = Modifier.fillMaxWidth()) {
                Text(title, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
                if (open == i) PresetEditor(i, label)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetEditor(i: Int, defaultLabel: String) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("presets", Context.MODE_PRIVATE)
    var label by remember { mutableStateOf(prefs.getString("label$i", defaultLabel) ?: defaultLabel) }
    var delay by remember { mutableIntStateOf(prefs.getInt("delay$i", 5)) }
    var ring by remember { mutableIntStateOf(prefs.getInt("ring$i", 30)) }
    var remind by remember { mutableStateOf(prefs.getBoolean("remind$i", false)) }
    var exact by remember { mutableStateOf<Long?>(null) }

    fun saveFavourite() = prefs.edit().putString("label$i", label).putInt("delay$i", delay)
        .putInt("ring$i", ring).putBoolean("remind$i", remind).apply()

    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth(), label = { Text("Caller label") })
        Text("Call me in (minutes)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 5, 15, 30, 60).forEach { m ->
                FilterChip(exact == null && delay == m, { delay = m; exact = null }, { Text("$m") })
            }
        }
        OutlinedButton({
            val now = Calendar.getInstance()
            TimePickerDialog(context, { _, h, min ->
                val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, min); set(Calendar.SECOND, 0) }
                if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1)
                exact = c.timeInMillis
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), false).show()
        }) { Text(exact?.let { "At " + whenText(it) } ?: "Or pick an exact time") }
        Text("Ring for (seconds)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 30, 60).forEach { s -> FilterChip(ring == s, { ring = s }, { Text("$s") }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(remind, { remind = it })
            Text("Remind me 5 minutes before")
        }
        Button({
            saveFavourite()
            val at = exact ?: (System.currentTimeMillis() + delay * 60_000L)
            val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
            Store.save(context, GrifCall(id, label.trim(), "Quick Escape", at, ring, 0, true))
            if (remind) setReminder(context, id, at - 300_000L)
            (context as Activity).recreate()
        }, Modifier.fillMaxWidth(), enabled = label.isNotBlank()) { Text("Schedule escape") }
        TextButton({ saveFavourite() }) { Text("Save as my favourite") }
    }
}

private fun setReminder(c: Context, id: Int, at: Long) {
    if (at <= System.currentTimeMillis()) return
    val pending = PendingIntent.getBroadcast(c, id, Intent(c, ReminderReceiver::class.java).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val manager = c.getSystemService(AlarmManager::class.java)
    if (Alarms.canBeExact(c)) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val id = intent.getIntExtra("id", -1)
        // Say nothing if the call was deleted, paused or moved.
        val call = Store.load(c).find { it.id == id && it.on } ?: return
        if (call.at - System.currentTimeMillis() !in 0L..360_000L) return
        val manager = c.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("reminders", "Call reminders", NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify("reminder", id, Notification.Builder(c, "reminders")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("GRIF reminder")
            .setContentText("Your simulated call is at " + whenText(call.at))
            .setAutoCancel(true)
            .build())
    }
}
