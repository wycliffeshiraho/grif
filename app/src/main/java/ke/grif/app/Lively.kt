package ke.grif.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val accents = listOf(Color(0xFF1565C0), Color(0xFF0277BD), Color(0xFF283593), Color(0xFF00838F), Color(0xFF1E88E5))

@Composable
fun Header(icon: String, title: String, line: String) {
    var side by remember { mutableStateOf(false) }
    val extras = title == "My calls" || title == "Settings"
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.primary)
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, style = MaterialTheme.typography.displaySmall)
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineSmall)
            Text(line, color = MaterialTheme.colorScheme.onPrimary)
        }
        if (extras) TextButton({ side = true }) {
            Text("\u2630", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineMedium)
        }
    }
    if (title == "My calls") {
        CheckIn()
        NextCall()
    }
    if (side) SidePanel(title) { side = false }
}

// Features for the page, in a panel on the right.
@Composable
private fun SidePanel(title: String, close: () -> Unit) {
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Surface(Modifier.fillMaxWidth(0.85f).fillMaxHeight(), RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    TextButton(close) { Text("\u2715 Close") }
                    if (title == "My calls") {
                        Fold("\uD83E\uDD89 Pip") { Companion() }
                        Fold("\u26A1 Quick Escapes") { QuickEscapes() }
                        Fold("\uD83C\uDFC5 Achievements") { Badges() }
                    } else {
                        Fold("\uD83C\uDFB5 Ring song") { SongPicker() }
                        Fold("\uD83D\uDD14 Messages and check-in") { CompanionSwitches() }
                    }
                }
            }
        }
    }
}

// A dropdown section: closed until tapped.
@Composable
private fun Fold(title: String, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton({ open = !open }, Modifier.fillMaxWidth()) {
        Text(title, Modifier.weight(1f))
        Text(if (open) "\u25B2" else "\u25BC")
    }
    if (open) content()
}

@Composable
fun Bubble(text: String, color: Color) {
    Box(Modifier.size(52.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleLarge)
    }
}
