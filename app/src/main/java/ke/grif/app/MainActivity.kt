package ke.grif.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("grif", MODE_PRIVATE)
        setContent {
            var theme by remember { mutableStateOf(prefs.getString("theme", "system") ?: "system") }
            val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
            SideEffect {
                val bars = WindowCompat.getInsetsController(window, window.decorView)
                bars.isAppearanceLightStatusBars = !dark
                bars.isAppearanceLightNavigationBars = !dark
            }
            val colors = if (dark) darkColorScheme(primary = Color(0xFF90CAF9))
                else lightColorScheme(primary = Color(0xFF1565C0))
            MaterialTheme(colorScheme = colors) {
                Surface(Modifier.fillMaxSize()) {
                    App(theme) { theme = it; prefs.edit().putString("theme", it).apply() }
                }
            }
        }
    }
}

@Composable
fun App(theme: String, onTheme: (String) -> Unit) {
    var screen by rememberSaveable { mutableStateOf("welcome") }
    BackHandler(screen == "settings") { screen = "dashboard" }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (screen) {
            "welcome" -> {
                Image(painterResource(R.drawable.ic_logo), "GRIF logo", Modifier.size(120.dp))
                Text("GRIF", style = MaterialTheme.typography.displayMedium)
                Text("Your polite way out. Schedule a simulated incoming call.")
                Button({ screen = "dashboard" }) { Text("Get started") }
            }
            "dashboard" -> {
                Text("Scheduled calls", style = MaterialTheme.typography.headlineMedium)
                Card(Modifier.fillMaxWidth()) {
                    Text("No calls yet. Callers and scheduling arrive in the next phases.", Modifier.padding(16.dp))
                }
                OutlinedButton({ screen = "settings" }) { Text("Settings") }
            }
            else -> {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                listOf("light" to "Light", "dark" to "Dark", "system" to "Follow system").forEach { (key, label) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(theme == key) { onTheme(key) }.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(theme == key, null)
                        Spacer(Modifier.width(12.dp))
                        Text(label)
                    }
                }
                Text("Enjoying GRIF? Following is optional.")
                val context = LocalContext.current
                fun open(url: String) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }
                Button({ open("https://www.youtube.com/@MoonlitEchoes-g9x") }) { Text("Subscribe on YouTube") }
                Button({ open("https://www.instagram.com/donn.eking/") }) { Text("Follow on Instagram") }
                TextButton({ screen = "dashboard" }) { Text("Back") }
            }
        }
    }
}
