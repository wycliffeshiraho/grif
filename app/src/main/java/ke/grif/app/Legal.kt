package ke.grif.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val LEGAL = """TERMS OF USE (draft)
GRIF creates simulated incoming calls on your own phone. They are not real calls, and GRIF places no telephone calls.
Do not use GRIF for fraud, threats, unlawful impersonation, crime, or to mislead anyone in a way that causes financial, legal or physical harm. You are responsible for how you use it.
Android settings and battery savers may delay or block a call. Do not rely on GRIF in an emergency or where your safety depends on it.
GRIF is free and provided as it is. Nothing here limits your rights under Kenyan law. We may update these terms and will ask you to accept important changes.
Questions or disputes: contact the developer through the MoonlitEchoes YouTube channel.

PRIVACY POLICY (draft)
Caller names, photos, descriptions, categories, schedules and theme are stored on your phone. GRIF has no account and sends none of this to the developer. Android backup may copy it to your Google account if you have backup on.
GRIF uses notifications, alarms, vibration and restart detection so calls can ring. It does not access contacts, messages, call history or the microphone.
Delete a call to remove it, or uninstall GRIF to remove the app's data from your phone.
The YouTube and Instagram buttons are optional and open services with their own privacy policies."""

@Composable
fun LegalScreen(button: String, needsTick: Boolean, done: () -> Unit) {
    var ticked by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Terms and Privacy", style = MaterialTheme.typography.headlineMedium)
        Text(LEGAL)
        if (needsTick) Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(ticked, { ticked = it })
            Text("I have read, understood and agree to the GRIF Terms and Conditions.")
        }
        Button(done, enabled = !needsTick || ticked) { Text(button) }
    }
}
