package ke.grif.app

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
fun LiveButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(Color(0xFF800020), Color(0xFFD6336C), Color(0xFFE8590C))))
            .clickable(onClick = onClick).padding(16.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = Color.White, style = MaterialTheme.typography.titleMedium) }
}

// Optional photo of the person using the app. It stays on the phone.
@Composable
fun MyPhoto() {
    val context = LocalContext.current
    val file = remember { File(context.filesDir, "me") }
    var version by remember { mutableIntStateOf(0) }
    val image = remember(version) {
        if (file.exists()) BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() else null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
            version++
        }
    }
    if (image != null) Image(image, "Your photo", Modifier.size(120.dp).clip(CircleShape), contentScale = ContentScale.Crop)
    LiveButton(if (image == null) "\uD83D\uDCF7 Add your photo (optional)" else "\uD83D\uDCF7 Change your photo") {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    if (image != null) TextButton({ file.delete(); version++ }) { Text("Remove photo") }
}
