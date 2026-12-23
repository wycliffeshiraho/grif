package ke.grif.app

import android.app.*
import android.content.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Calendar

private fun Context.extras() = getSharedPreferences("extras", Context.MODE_PRIVATE)

// Records answered calls. At most 3 a day count towards badges.
fun recordAnswered(c: Context, name: String) {
    val p = c.extras()
    val now = Calendar.getInstance()
    val day = "${now.get(Calendar.YEAR)}-${now.get(Calendar.DAY_OF_YEAR)}"
    val today = if (p.getString("day", "") == day) p.getInt("today", 0) else 0
    val days = p.getStringSet("days", emptySet()).orEmpty() + day
    p.edit().putString("day", day).putInt("today", today + 1)
        .putInt("count", p.getInt("count", 0) + if (today < 3) 1 else 0)
        .putStringSet("days", days).putString("pending", name).apply()
}

private fun setNudge(c: Context, call: GrifCall, on: Boolean) {
    val pending = PendingIntent.getBroadcast(c, call.id, Intent(c, ReminderReceiver::class.java).putExtra("id", call.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val manager = c.getSystemService(AlarmManager::class.java)
    manager.cancel(pending)
    val at = call.at - 300_000L
    if (!on || at <= System.currentTimeMillis()) return
    if (Alarms.canBeExact(c)) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
}

@Composable
fun NextCall() {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val call = remember { Store.load(context).filter { it.on && it.at > System.currentTimeMillis() }.minByOrNull { it.at } } ?: return
    var nudge by remember { mutableStateOf(context.extras().getBoolean("nudge${call.id}", false)) }
    LaunchedEffect(Unit) { if (nudge) setNudge(context, call, true) }
    fun refresh() = (context as Activity).recreate()
    val left = ((call.at - now) / 1000).coerceAtLeast(0)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text("Next call: " + call.name, style = MaterialTheme.typography.titleMedium)
            Text(String.format("%02d:%02d:%02d", left / 3600, left / 60 % 60, left % 60), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Text(if (left > 0) "Active \u00B7 " + whenText(call.at) else "Ringing now")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(nudge, { nudge = it; context.extras().edit().putBoolean("nudge${call.id}", it).apply(); setNudge(context, call, it) })
                Text("Remind me 5 minutes before")
            }
            Row {
                TextButton({
                    val c = Calendar.getInstance().apply { timeInMillis = call.at }
                    TimePickerDialog(context, { _, h, m ->
                        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0)
                        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1)
                        val moved = call.copy(at = c.timeInMillis)
                        Store.save(context, moved); setNudge(context, moved, nudge); refresh()
                    }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
                }) { Text("Reschedule") }
                TextButton({ Store.save(context, call.copy(on = false)); setNudge(context, call, false); refresh() }) { Text("Cancel call") }
            }
        }
    }
}

@Composable
fun Companion() {
    val context = LocalContext.current
    if (!context.extras().getBoolean("pip", true)) return
    val line = remember {
        listOf("Hey! Ready for your next little escape?", "Don't worry, I've got your back!", "Need another little break?", "I practised my ringtone. Very professional.").random()
    }
    Card(Modifier.fillMaxWidth()) { Text("\uD83E\uDD89 Pip: $line", Modifier.padding(16.dp)) }
}

@Composable
fun CheckIn() {
    val context = LocalContext.current
    val p = context.extras()
    var name by remember { mutableStateOf(p.getString("pending", null)) }
    var praise by remember { mutableStateOf(false) }
    if (praise) Text("\uD83C\uDF89 Mission accomplished! You're officially a GRIF master.")
    val who = name ?: return
    if (!p.getBoolean("checkin", true)) return
    fun close() { p.edit().remove("pending").apply(); name = null }
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text("Did GRIF save the day?") },
        text = {
            Column {
                Button({ p.edit().putBoolean("saved", true).apply(); praise = true; close() }, Modifier.fillMaxWidth()) { Text("Yes! Mission accomplished.") }
                OutlinedButton({
                    val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
                    Store.save(context, GrifCall(id, who, "Quick Escape", System.currentTimeMillis() + 300_000L, 30, 0, true))
                    close(); (context as Activity).recreate()
                }, Modifier.fillMaxWidth()) { Text("Another rescue in 5 minutes") }
                TextButton({ close() }, Modifier.fillMaxWidth()) { Text("I'm okay now.") }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun Badges() {
    val p = LocalContext.current.extras()
    val count = p.getInt("count", 0)
    val days = p.getStringSet("days", emptySet()).orEmpty().size
    Column(Modifier.fillMaxWidth()) {
        Text("GRIF Achievements", style = MaterialTheme.typography.titleLarge)
        listOf(
            "First Rescue: answer a call" to (count >= 1),
            "Smooth Exit: say GRIF saved the day" to p.getBoolean("saved", false),
            "Master of Timing: 5 answered calls" to (count >= 5),
            "Seven Days with GRIF: 7 different days" to (days >= 7),
            "GRIF Regular: 15 answered calls" to (count >= 15)
        ).forEach { (text, won) -> Text((if (won) "\uD83C\uDFC5 " else "\uD83D\uDD12 ") + text) }
    }
}

@Composable
fun CompanionSwitches() {
    val p = LocalContext.current.extras()
    listOf("pip" to "Pip's messages", "checkin" to "After-call check-in").forEach { (key, label) ->
        var on by remember { mutableStateOf(p.getBoolean(key, true)) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(on, { on = it; p.edit().putBoolean(key, it).apply() })
            Text(label)
        }
    }
}
