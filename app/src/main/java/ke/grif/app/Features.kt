package ke.grif.app

import android.app.*
import android.content.*
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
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

fun checkInOn(c: Context) = c.extras().getBoolean("checkin", true)

// Sets or clears the 5-minute reminder to match the call. Runs whenever an alarm is set.
fun syncReminder(c: Context, call: GrifCall) {
    val pending = PendingIntent.getBroadcast(c, call.id, Intent(c, ReminderReceiver::class.java).putExtra("id", call.id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val manager = c.getSystemService(AlarmManager::class.java)
    manager.cancel(pending)
    val at = call.at - 300_000L
    if (!call.on || !c.extras().getBoolean("nudge${call.id}", false) || at <= System.currentTimeMillis()) return
    if (Alarms.canBeExact(c)) manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
}

fun wantReminder(c: Context, id: Int, on: Boolean) = c.extras().edit().putBoolean("nudge$id", on).apply()

private var greeted = false

// One short hello each time the app process starts.
fun greet(c: Context) {
    if (greeted || !c.extras().getBoolean("pip", true)) return
    greeted = true
    Toast.makeText(c, "\uD83E\uDD89 Pip: Hey! Ready for your next little escape?", Toast.LENGTH_LONG).show()
}

@Composable
fun NextCall() {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val call = remember { Store.load(context).filter { it.on && it.at > System.currentTimeMillis() }.minByOrNull { it.at } } ?: return
    var nudge by remember { mutableStateOf(context.extras().getBoolean("nudge${call.id}", false)) }
    fun refresh() = (context as Activity).recreate()
    val left = ((call.at - now) / 1000).coerceAtLeast(0)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
            Text("Next call: " + call.name, style = MaterialTheme.typography.titleMedium)
            Text(String.format("%02d:%02d:%02d", left / 3600, left / 60 % 60, left % 60), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Text(if (left > 0) "Active \u00B7 " + whenText(call.at) else "Ringing now")
            if (left in 1L..300L && context.extras().getBoolean("pip", true)) Text("\uD83E\uDD89 Don't worry, I've got your back!")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(nudge, { nudge = it; wantReminder(context, call.id, it); syncReminder(context, call) })
                Text("Remind me 5 minutes before")
            }
            Row {
                TextButton({
                    val c = Calendar.getInstance().apply { timeInMillis = call.at }
                    TimePickerDialog(context, { _, h, m ->
                        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0)
                        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1)
                        Store.save(context, call.copy(at = c.timeInMillis)); refresh()
                    }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
                }) { Text("Reschedule") }
                TextButton({ Store.save(context, call.copy(on = false)); refresh() }) { Text("Cancel call") }
            }
        }
    }
}

// Pip, an original little owl drawn from simple shapes.
@Composable
fun Companion() {
    val context = LocalContext.current
    if (!context.extras().getBoolean("pip", true)) return
    val line = remember {
        listOf("Hey! Ready for your next little escape?", "Don't worry, I've got your back!", "Need another little break?", "I practised my ringtone. Very professional.").random()
    }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(56.dp)) {
                val u = size.width / 10
                val body = Color(0xFF8D5A97)
                drawOval(body, Offset(u, u), Size(u * 8, u * 9), style = Fill)
                for (x in listOf(3.4f, 6.6f)) {
                    drawCircle(Color.White, u * 1.6f, Offset(u * x, u * 4))
                    drawCircle(Color(0xFF2B1B12), u * 0.7f, Offset(u * x, u * 4))
                }
                drawCircle(Color(0xFFF59F00), u * 0.7f, Offset(u * 5, u * 6))
            }
            Text("Pip: $line", Modifier.weight(1f))
        }
    }
}

@Composable
fun CheckIn(done: (() -> Unit)? = null) {
    val context = LocalContext.current
    val p = context.extras()
    var name by remember { mutableStateOf(p.getString("pending", null)) }
    val who = name ?: return
    if (!checkInOn(context)) return
    fun close() { p.edit().remove("pending").apply(); name = null; done?.invoke() }
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text("Did GRIF save the day?") },
        text = {
            Column {
                Button({
                    p.edit().putBoolean("saved", true).apply()
                    Toast.makeText(context, "\uD83C\uDF89 Mission accomplished! You're officially a GRIF master.", Toast.LENGTH_LONG).show()
                    close()
                }, Modifier.fillMaxWidth()) { Text("Yes! Mission accomplished.") }
                Text("I need another rescue in:")
                Row {
                    listOf(5, 15, 30).forEach { m ->
                        TextButton({
                            val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
                            Store.save(context, GrifCall(id, who, "Quick Escape", System.currentTimeMillis() + m * 60_000L, 30, 0, true))
                            close()
                            if (done == null) (context as Activity).recreate()
                        }) { Text("$m min") }
                    }
                }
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
