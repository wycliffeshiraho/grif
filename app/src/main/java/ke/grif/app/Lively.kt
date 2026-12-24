package ke.grif.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val accents = listOf(Color(0xFF1565C0), Color(0xFF0277BD), Color(0xFF283593), Color(0xFF00838F), Color(0xFF1E88E5))

@Composable
fun Header(icon: String, title: String, line: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)))
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, style = MaterialTheme.typography.displaySmall)
        Column {
            Text(title, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineSmall)
            Text(line, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
    // Extra sections sit under their page header.
    if (title == "My calls") {
        Companion()
        CheckIn()
        NextCall()
        QuickEscapes()
        Badges()
    }
    if (title == "Settings") {
        SongPicker()
        CompanionSwitches()
    }
}

@Composable
fun Bubble(text: String, color: Color) {
    Box(Modifier.size(52.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleLarge)
    }
}
