package ke.grif.app

import android.content.ContentValues
import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

private fun Context.ringPrefs() = getSharedPreferences("ring", Context.MODE_PRIVATE)

fun ringUri(c: Context): Uri = c.ringPrefs().getString("song", null)?.let { Uri.parse(it) }
    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

// A channel's sound cannot be changed, so each song gets its own channel.
fun ringChannel(c: Context): String = "calls" + (c.ringPrefs().getString("song", null)?.hashCode() ?: "")

// Copies the chosen song into the phone's Ringtones folder so notifications can play it.
private fun keepSong(c: Context, source: Uri): Boolean = runCatching {
    if (Build.VERSION.SDK_INT < 29) return false
    val resolver = c.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "grif-ring-" + System.currentTimeMillis())
        put(MediaStore.MediaColumns.MIME_TYPE, resolver.getType(source) ?: "audio/mpeg")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Ringtones/")
        put(MediaStore.Audio.Media.IS_RINGTONE, true)
    }
    val copy = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
    resolver.openInputStream(source)!!.use { input -> resolver.openOutputStream(copy)!!.use { input.copyTo(it) } }
    forgetSong(c)
    c.ringPrefs().edit().putString("song", copy.toString()).apply()
    true
}.getOrDefault(false)

private fun forgetSong(c: Context) {
    c.ringPrefs().getString("song", null)?.let { runCatching { c.contentResolver.delete(Uri.parse(it), null, null) } }
    c.ringPrefs().edit().remove("song").apply()
}

@Composable
fun SongPicker() {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < 29) return
    var chosen by remember { mutableStateOf(context.ringPrefs().contains("song")) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val ok = keepSong(context, uri)
            if (ok) chosen = true
            Toast.makeText(context, if (ok) "Your song is set" else "That file could not be used", Toast.LENGTH_SHORT).show()
        }
    }
    LiveButton(if (chosen) "\uD83C\uDFB5 Change ring song" else "\uD83C\uDFB5 Use my own song") { picker.launch(arrayOf("audio/*")) }
    if (chosen) TextButton({ forgetSong(context); chosen = false }) { Text("Use the phone's ringtone") }
}
