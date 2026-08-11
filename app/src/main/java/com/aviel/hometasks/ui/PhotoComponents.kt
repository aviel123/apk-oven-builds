@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aviel.hometasks.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.aviel.hometasks.data.Repo
import com.aviel.hometasks.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** יוצר קובץ זמני ב-cache ומחזיר Uri דרך FileProvider */
private fun newCaptureUri(context: Context): Uri {
    val dir = File(context.cacheDir, "captures").apply { mkdirs() }
    val file = File(dir, "cap_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

/**
 * מנהל את זרימת הצילום: מצלמה או גלריה, המרה ל-Base64 ברקע, וקריאה ל-onImageReady.
 * מחזיר אובייקט עם פעולות שאפשר לקרוא מכל מקום במסך.
 */
class PhotoPicker(
    val launchCamera: () -> Unit,
    val launchGallery: () -> Unit,
    val busy: Boolean
)

@Composable
fun rememberPhotoPicker(onImageReady: (String) -> Unit): PhotoPicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var captureUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun process(uri: Uri?) {
        if (uri == null) return
        busy = true
        scope.launch {
            val encoded = withContext(Dispatchers.Default) {
                ImageUtils.uriToBase64(context, uri)
            }
            busy = false
            if (encoded != null) onImageReady(encoded)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success -> if (success) process(captureUri) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> process(uri) }

    return PhotoPicker(
        launchCamera = {
            val uri = newCaptureUri(context)
            captureUri = uri
            cameraLauncher.launch(uri)
        },
        launchGallery = {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        busy = busy
    )
}

/** בחירה בין מצלמה לגלריה */
@Composable
fun PhotoSourceDialog(
    title: String,
    picker: PhotoPicker,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "התמונה תישמר בענן ותהיה גלויה לשניכם.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
                Button(
                    onClick = { picker.launchCamera(); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoCamera, null)
                    Spacer(Modifier.width(8.dp))
                    Text("צלם עכשיו")
                }
                OutlinedButton(
                    onClick = { picker.launchGallery(); onDismiss() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, null)
                    Spacer(Modifier.width(8.dp))
                    Text("בחר מהגלריה")
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } }
    )
}

/** תצוגת התמונה במסך מלא */
@Composable
fun PhotoViewerDialog(repo: Repo, photoId: String, caption: String, onDismiss: () -> Unit) {
    var bitmap by remember(photoId) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(photoId) { mutableStateOf(false) }

    LaunchedEffect(photoId) {
        repo.loadPhoto(photoId) { data ->
            if (data == null) failed = true
            else {
                val bmp = ImageUtils.base64ToBitmap(data)
                if (bmp == null) failed = true else bitmap = bmp
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(caption) },
        text = {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 200.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    bitmap != null -> Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth()
                    )
                    failed -> Text("לא ניתן לטעון את התמונה")
                    else -> CircularProgressIndicator()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("סגור") } }
    )
}
