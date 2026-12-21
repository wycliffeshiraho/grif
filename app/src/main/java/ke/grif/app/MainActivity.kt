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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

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
        primary = Color(0xFFFFB3B8), onPrimary = Color(0xFF5C0A18), secondaryContainer = Color(0xFF6E2532),
        onSecondaryContainer = Color(0xFFFFDADC), background = Color(0xFF211214), surface = Color(0xFF211214),
        surfaceContainerHighest = Color(0xFF3D2427)
    ) else lightColorScheme(
        primary = Color(0xFF800020), onPrimary = Color.White, secondaryContainer = Color(0xFFFFD9DC),
        onSecondaryContainer = Color(0xFF400011), background = Color(0xFFFFF5F4), surface = Color(0xFFFFF5F4),
        surfaceContainerHighest = Color(0xFFF8E1E2)
    )
    MaterialTheme(colors, Shapes(medium = RoundedCornerShape(28.dp))) {
        Surface(Modifier.fillMaxSize(), content = content)
    }
}

class MainActivity : ComponentActivity() {
    private var refresh by mutableIntStateOf(0)
    override fun onResume() { super.onResume(); refresh++ }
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
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (screen) {
            "home" -> {
                Image(painterResource(R.drawable.ic_logo), "GRIF logo", Modifier.size(96.dp))
                Text("GRIF \uD83C\uDF37", style = MaterialTheme.typography.displaySmall)
                Text("Your sweet little way out")
                Button({ editing = 0; screen = "form" }) { Text("+ New call") }
                if (refresh >= 0 && !Alarms.canBeExact(context)) {
                    TextButton({ context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))) }) {
                        Text("Allow exact alarms so calls ring on time")
                    }
                }
                val calls = remember(refresh) { Store.load(context).sortedBy { it.at } }
                if (calls.isEmpty()) Text("No calls yet. Add your first one!")
                calls.forEach { call ->
                    val past = call.at <= System.currentTimeMillis()
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(call.name + " \u00B7 " + call.category, style = MaterialTheme.typography.titleMedium)
                            Text(whenText(call.at))
                            Text("Rings " + call.ring + "s" + (if (call.repeatMin > 0) ", every " + call.repeatMin + " min" else ""))
                            Text(if (call.on) "Active" else if (past && call.repeatMin == 0) "Completed" else "Paused", color = MaterialTheme.colorScheme.primary)
                            FlowRow {
                                if (call.on) TextButton({ Store.save(context, call.copy(on = false)); changed() }) { Text("Pause") }
                                else if (!past || call.repeatMin > 0) TextButton({
                                    val resumed = call.copy(on = true)
                                    Store.save(context, if (past) Alarms.next(resumed) else resumed)
                                    changed()
                                }) { Text("Resume") }
                                TextButton({ editing = call.id; screen = "form" }) { Text("Edit") }
                                TextButton({ Store.delete(context, call); changed() }) { Text("Delete") }
                            }
                        }
                    }
                }
                TextButton({ screen = "settings" }) { Text("Settings") }
            }
            "form" -> CallForm(Store.load(context).find { it.id == editing }) { changed(); screen = "home" }
            else -> {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Choices(listOf("light", "dark", "system"), theme, onTheme)
                TextButton({ screen = "legal" }) { Text("Terms and Privacy") }
                Text("Enjoying GRIF? Following is optional.")
                fun open(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
                Button({ open("https://www.youtube.com/@MoonlitEchoes-g9x") }) { Text("Subscribe on YouTube") }
                Button({ open("https://www.instagram.com/donn.eking/") }) { Text("Follow on Instagram") }
                TextButton({ screen = "home" }) { Text("Back") }
            }
        }
    }
}

@Composable
fun Choices(options: List<String>, selected: String, pick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(selected == it, { pick(it) }, { Text(it) }) }
    }
}

@Composable
fun CallForm(old: GrifCall?, done: () -> Unit) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var category by rememberSaveable { mutableStateOf(old?.category ?: "Friend") }
    var at by rememberSaveable { mutableLongStateOf(old?.at ?: (System.currentTimeMillis() + 120_000)) }
    var ring by rememberSaveable { mutableStateOf((old?.ring ?: 30).toString()) }
    var repeat by rememberSaveable { mutableStateOf(when (old?.repeatMin) { 60 -> "Hourly"; 1440 -> "Daily"; 10080 -> "Weekly"; else -> "Once" }) }
    Text(if (old == null) "New call" else "Edit call", style = MaterialTheme.typography.headlineMedium)
    OutlinedTextField(name, { name = it }, label = { Text("Caller name") })
    Choices(listOf("Work", "Family", "Friend", "Hospital", "Prison", "Wife", "Side Chick", "Son", "Daughter", "Mum", "Dad", "Sister", "Brother", "Doctor", "Pastor", "Lawyer", "Landlord"), category) { category = it }
    OutlinedTextField(category, { category = it }, label = { Text("Category (or type your own)") })
    OutlinedButton({
        val c = Calendar.getInstance().apply { timeInMillis = at }
        DatePickerDialog(context, { _, y, m, d ->
            TimePickerDialog(context, { _, h, min -> c.set(y, m, d, h, min, 0); at = c.timeInMillis }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }) { Text(whenText(at)) }
    Text("Ring for (seconds)")
    Choices(listOf("15", "30", "60"), ring) { ring = it }
    Text("Repeat")
    Choices(listOf("Once", "Hourly", "Daily", "Weekly"), repeat) { repeat = it }
    Button({
        val minutes = when (repeat) { "Hourly" -> 60; "Daily" -> 1440; "Weekly" -> 10080; else -> 0 }
        val id = old?.id ?: (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        Store.save(context, GrifCall(id, name.trim(), category.trim(), at, ring.toInt(), minutes, true))
        done()
    }, enabled = name.isNotBlank() && at > System.currentTimeMillis()) { Text(if (old == null) "Schedule" else "Save") }
    TextButton(done) { Text("Back") }
}
