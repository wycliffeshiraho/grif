package ke.grif.app

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

data class Profile(val name: String, val category: String, val about: String, val photo: String)

object Profiles {
    private fun prefs(c: Context) = c.getSharedPreferences("grif", Context.MODE_PRIVATE)
    fun load(c: Context): List<Profile> {
        val a = JSONArray(prefs(c).getString("profiles", "[]"))
        return List(a.length()) { a.getJSONObject(it) }.map { Profile(it.getString("name"), it.getString("category"), it.getString("about"), it.getString("photo")) }
    }
    fun write(c: Context, list: List<Profile>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("name", it.name).put("category", it.category).put("about", it.about).put("photo", it.photo)) }
        prefs(c).edit().putString("profiles", a.toString()).apply()
    }
}

@Composable
private fun Photo(path: String, size: Int) {
    val image = remember(path) {
        if (path.isEmpty()) null else BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap()
    }
    if (image != null) Image(image, "Caller photo", Modifier.size(size.dp).clip(CircleShape), contentScale = ContentScale.Crop)
}

@Composable
fun CallerPhoto(name: String) {
    val context = LocalContext.current
    Photo(Profiles.load(context).find { it.name == name }?.photo ?: "", 140)
}

@Composable
fun SavedCallers(pick: (String, String) -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Profile?>(null) }
    var old by remember { mutableStateOf("") }
    var list by remember { mutableStateOf(Profiles.load(context)) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runCatching {
            val file = File(context.filesDir, "photo_" + System.currentTimeMillis())
            context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
            editing = editing?.copy(photo = file.absolutePath)
        }
    }
    fun update(new: List<Profile>) { list = new; Profiles.write(context, new) }

    OutlinedButton({ open = true }, Modifier.fillMaxWidth()) { Text("Saved callers") }
    if (!open) return
    val draft = editing
    AlertDialog(
        onDismissRequest = { open = false; editing = null },
        title = { Text(if (draft == null) "Saved callers" else "Caller profile") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (draft == null) {
                    if (list.isEmpty()) Text("No saved callers yet.")
                    list.forEach { p ->
                        Photo(p.photo, 56)
                        Text(p.name + " \u00B7 " + p.category, style = MaterialTheme.typography.titleMedium)
                        if (p.about.isNotEmpty()) Text(p.about)
                        Row {
                            TextButton({ pick(p.name, p.category); open = false }) { Text("Use") }
                            TextButton({ old = p.name; editing = p }) { Text("Edit") }
                            TextButton({ update(list - p) }) { Text("Delete") }
                        }
                    }
                } else {
                    Photo(draft.photo, 96)
                    TextButton({ picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("Choose photo") }
                    OutlinedTextField(draft.name, { editing = draft.copy(name = it) }, label = { Text("Name") })
                    CategoryMenu(draft.category) { editing = draft.copy(category = if (it == "Custom") "" else it) }
                    OutlinedTextField(draft.category, { editing = draft.copy(category = it) }, label = { Text("Or type your own category") })
                    OutlinedTextField(draft.about, { editing = draft.copy(about = it) }, label = { Text("Description (optional)") })
                }
            }
        },
        confirmButton = {
            if (draft == null) TextButton({ old = ""; editing = Profile("", "Friend", "", "") }) { Text("New profile") }
            else TextButton({
                val saved = draft.copy(name = draft.name.trim(), category = draft.category.trim())
                update(list.filter { it.name != old && it.name != saved.name } + saved)
                editing = null
            }, enabled = draft.name.isNotBlank() && draft.category.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton({ if (draft == null) open = false else editing = null }) { Text("Back") } }
    )
}
