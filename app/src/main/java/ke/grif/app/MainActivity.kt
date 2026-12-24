@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package ke.grif.app

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val categories = listOf("Work", "Family", "Friend", "Hospital", "Prison", "Wife", "Side Chick", "Son", "Daughter", "Mum", "Dad", "Sister", "Brother", "Doctor", "Pastor", "Lawyer", "Landlord")

private val problems = listOf(
    "Stuck in a never-ending chat" to "A call gives you a natural reason to step away.",
    "A meeting or gathering that drags" to "Leave politely, without a long explanation.",
    "An awkward encounter" to "Look busy and move on with ease.",
    "No friend free to call you" to "Schedule your own rescue ahead of time.",
    "Need a serious reason to go" to "Show a call from your doctor, lawyer or boss."
)

@Composable
fun GrifTheme(mode: String? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val theme = mode ?: context.getSharedPreferences("grif", 0).getString("theme", "system")
    val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val view = LocalView.current
    SideEffect {
        val window = (context as ComponentActivity).window
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
    }
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF90CAF9), onPrimary = Color(0xFF062A55), secondaryContainer = Color(0xFF1E4A7A),
        onSecondaryContainer = Color(0xFFD6E9FF), background = Color(0xFF0B1626), surface = Color(0xFF0B1626),
        surfaceContainerLow = Color(0xFF10203A), surfaceContainer = Color(0xFF13243B),
        surfaceContainerHigh = Color(0xFF172B46), surfaceContainerHighest = Color(0xFF1B3150)
    ) else lightColorScheme(
        primary = Color(0xFF0D47A1), onPrimary = Color.White, secondaryContainer = Color(0xFFBBDEFB),
        onSecondaryContainer = Color(0xFF002F6C), background = Color(0xFFF3F8FF), surface = Color(0xFFF3F8FF),
        surfaceContainerLow = Color(0xFFEBF4FF), surfaceContainer = Color(0xFFE3F0FF),
        surfaceContainerHigh = Color(0xFFDDEDFF), surfaceContainerHighest = Color(0xFFD6E9FF)
    )
    MaterialTheme(colors, Shapes(medium = RoundedCornerShape(24.dp))) {
        Surface(Modifier.fillMaxSize(), content = content)
    }
}

class MainActivity : ComponentActivity() {
    private var refresh by mutableIntStateOf(0)
    override fun onResume() { super.onResume(); BootReceiver.restore(this); refresh++ }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        val prefs = getSharedPreferences("grif", MODE_PRIVATE)
        setContent {
            var theme by remember { mutableStateOf(prefs.getString("theme", "system") ?: "system") }
            var agreed by remember { mutableStateOf(prefs.getInt("terms", 0) == 1) }
            GrifTheme(theme) {
                if (!agreed) LegalScreen("Agree and Continue", true) {
                    prefs.edit().putInt("terms", 1).putLong("termsAt", System.currentTimeMillis()).apply()
                    agreed = true
                } else App(theme, refresh, { refresh++ }) { theme = it; prefs.edit().putString("theme", it).apply() }
            }
        }
    }
}

fun whenText(at: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(at))

@Composable
fun App(theme: String, refresh: Int, changed: () -> Unit, onTheme: (String) -> Unit) {
    var screen by rememberSaveable { mutableStateOf("home") }
    var editing by rememberSaveable { mutableIntStateOf(0) }
    val context = LocalContext.current
    BackHandler(screen != "home") { screen = "home" }
    if (screen == "legal") {
        LegalScreen("Back", false) { screen = "settings" }
        return
    }
    GrifTheme(theme) {
    Backdrop(screen)
    Scaffold(containerColor = Color.Transparent, bottomBar = {
        if (screen != "form") NavigationBar {
            listOf(Triple("home", "\uD83C\uDFE0", "Home"), Triple("calls", "\uD83D\uDCDE", "My calls"), Triple("settings", "\u2699\uFE0F", "Settings")).forEach { (key, icon, label) ->
                NavigationBarItem(screen == key, { screen = key }, { Text(icon) }, label = { Text(label) })
            }
        }
    }) { inner ->
        key(screen) {
            Column(
                Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).imePadding().verticalScroll(rememberScrollState()).padding(20.dp).heightIn(min = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp - 160).dp),
                verticalArrangement = Spread,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (screen) {
                    "home" -> {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary))).padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(painterResource(R.drawable.ic_logo), "GRIF logo", Modifier.size(80.dp))
                            Text("GRIF", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.displaySmall)
                            Text("Step out, naturally.", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("What GRIF helps with", style = MaterialTheme.typography.titleLarge)
                        problems.forEachIndexed { i, (title, detail) ->
                            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = accents[i % accents.size].copy(alpha = 0.14f))) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Bubble(listOf("\uD83D\uDCAC", "\u23F3", "\uD83D\uDE05", "\uD83D\uDCF2", "\uD83D\uDEA8")[i], accents[i % accents.size])
                                    Column {
                                        Text(title, style = MaterialTheme.typography.titleMedium)
                                        Text(detail)
                                    }
                                }
                            }
                        }
                        Button({ editing = 0; screen = "form" }, Modifier.fillMaxWidth()) { Text("Schedule my exit") }
                    }
                    "calls" -> {
                        Header("\uD83D\uDCDE", "My calls", "Your planned exits")
                        LiveButton("\u2795 New call") { editing = 0; screen = "form" }
                        if (refresh >= 0 && !Alarms.canBeExact(context)) {
                            TextButton({ context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))) }) {
                                Text("Allow exact alarms so calls ring on time")
                            }
                        }
                        val calls = remember(refresh) { Store.load(context).sortedBy { it.at } }
                        if (calls.isEmpty()) {
                            Text("\uD83D\uDCF5", style = MaterialTheme.typography.displayLarge)
                            Text("No calls yet. Add your first one!")
                        }
                        calls.forEach { call ->
                            val past = call.at <= System.currentTimeMillis()
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Bubble(call.name.take(1).uppercase(), accents[Math.floorMod(call.name.hashCode(), accents.size)])
                                    Text(call.name + " \u00B7 " + call.category, style = MaterialTheme.typography.titleMedium)
                                    Text(whenText(call.at))
                                    Text("Rings " + call.ring + "s" + (if (call.repeatMin > 0) ", every " + call.repeatMin + " min" else ""))
                                    Text(if (call.on) "Active" else if (past && call.repeatMin == 0) "Completed" else "Paused", color = MaterialTheme.colorScheme.primary)
                                    FlowRow {
                                        if (call.on) TextButton({ Store.save(context, call.copy(on = false)); changed() }) { Text("\u23F8 Pause") }
                                        else if (!past || call.repeatMin > 0) TextButton({
                                            val resumed = call.copy(on = true)
                                            Store.save(context, if (past) Alarms.next(resumed) else resumed)
                                            changed()
                                        }) { Text("\u25B6\uFE0F Resume") }
                                        TextButton({ editing = call.id; screen = "form" }) { Text("\u270F\uFE0F Edit") }
                                        TextButton({ Store.delete(context, call); changed() }) { Text("\uD83D\uDDD1 Delete") }
                                    }
                                }
                            }
                        }
                    }
                    "form" -> CallForm(Store.load(context).find { it.id == editing }) { changed(); screen = "calls" }
                    else -> {
                        Header("\u2699\uFE0F", "Settings", "Make GRIF yours")
                        Choices(listOf("light", "dark", "system"), theme, onTheme)
                        MyPhoto()
                        LiveButton("\uD83D\uDCDC Terms and Privacy") { screen = "legal" }
                        Text("Enjoying GRIF? Following is optional.")
                        fun open(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
                        LiveButton("\u25B6\uFE0F Subscribe on YouTube") { open("https://www.youtube.com/@MoonlitEchoes-g9x") }
                        LiveButton("\uD83D\uDCF8 Follow on Instagram") { open("https://www.instagram.com/donn.eking/") }
                    }
                }
            }
        }
    }
    }
}

@Composable
fun Choices(options: List<String>, selected: String, pick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach {
            val face = mapOf("15" to "\u26A1", "30" to "\uD83D\uDD14", "60" to "\uD83D\uDC22", "Once" to "\u2728", "Hourly" to "\u23F0", "Daily" to "\uD83C\uDF1E", "Weekly" to "\uD83D\uDCC5")[it]
            val grow by androidx.compose.animation.core.animateFloatAsState(if (selected == it) 1.12f else 1f, androidx.compose.animation.core.spring(0.35f), label = "chip")
            FilterChip(selected == it, { pick(it) }, { Text(if (face == null) it else face + " " + it) }, Modifier.graphicsLayer(scaleX = grow, scaleY = grow), shape = RoundedCornerShape(50))
        }
    }
}

@Composable
fun CategoryMenu(selected: String, pick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(open, { open = it }) {
        OutlinedTextField(
            selected, {}, Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            readOnly = true, label = { Text("Category") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }
        )
        ExposedDropdownMenu(open, { open = false }) {
            (categories + "Custom").forEach { item ->
                DropdownMenuItem({ Text(item) }, { pick(item); open = false })
            }
        }
    }
}

@Composable
fun CallForm(old: GrifCall?, done: () -> Unit) {
    val context = LocalContext.current
    val oldCategory = old?.category ?: "Friend"
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var category by rememberSaveable { mutableStateOf(if (oldCategory in categories) oldCategory else "Custom") }
    var custom by rememberSaveable { mutableStateOf(if (oldCategory in categories) "" else oldCategory) }
    var at by rememberSaveable { mutableLongStateOf(old?.at ?: (System.currentTimeMillis() + 120_000)) }
    var ring by rememberSaveable { mutableStateOf(old?.ring?.toString() ?: "") }
    var repeat by rememberSaveable { mutableStateOf(when (old?.repeatMin) { 60 -> "Hourly"; 1440 -> "Daily"; 10080 -> "Weekly"; else -> if (old == null) "" else "Once" }) }
    val chosen = if (category == "Custom") custom.trim() else category
    Header("\u2728", if (old == null) "New call" else "Edit call", "Who should rescue you?")
    SavedCallers { n, c ->
        name = n
        if (c in categories) { category = c; custom = "" } else { category = "Custom"; custom = c }
    }
    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Caller name") })
    CategoryMenu(category) { category = it }
    if (category == "Custom") OutlinedTextField(custom, { custom = it }, Modifier.fillMaxWidth(), label = { Text("Your category") })
    var timed by rememberSaveable { mutableStateOf(old != null) }
    val who = name.isNotBlank() && chosen.isNotBlank()
    Step(who) {
        val c = Calendar.getInstance().apply { timeInMillis = at }
        OutlinedButton({
            DatePickerDialog(context, { _, y, m, d -> c.set(y, m, d); at = c.timeInMillis }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }, Modifier.fillMaxWidth(), enabled = who) { Text("\uD83D\uDCC5 Pick the date") }
        Button({
            TimePickerDialog(context, { _, h, min -> c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, min); c.set(Calendar.SECOND, 0); at = c.timeInMillis; timed = true }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
        }, Modifier.fillMaxWidth(), enabled = who) { Text("\u23F0 Pick the exact time") }
        Text("Rings: " + whenText(at))
    }
    Step(who && timed) {
        Text("Ring for (seconds)")
        Choices(listOf("15", "30", "60"), ring) { if (who && timed) ring = it }
        Text("Repeat")
        Choices(listOf("Once", "Hourly", "Daily", "Weekly"), repeat) { if (who && timed) repeat = it }
    }
    Button({
        val minutes = when (repeat) { "Hourly" -> 60; "Daily" -> 1440; "Weekly" -> 10080; else -> 0 }
        val id = old?.id ?: (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        Store.save(context, GrifCall(id, name.trim(), chosen, at, ring.toInt(), minutes, true))
        done()
    }, Modifier.fillMaxWidth(), enabled = who && timed && ring.isNotEmpty() && repeat.isNotEmpty() && at > System.currentTimeMillis()) { Text(if (old == null) "Schedule" else "Save") }
    TextButton(done) { Text("Back") }
}

// Faded until the step before it is filled. (True blur needs Android 12.)
@Composable
fun Step(open: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val alpha by androidx.compose.animation.core.animateFloatAsState(if (open) 1f else 0.25f, label = "step")
    Column(Modifier.fillMaxWidth().graphicsLayer(alpha = alpha), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally, content)
}
