package com.kzhovn.wardrobe.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.kzhovn.wardrobe.data.Group
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.PhotoEdits
import com.kzhovn.wardrobe.data.Shop
import com.kzhovn.wardrobe.model.parseName
import com.kzhovn.wardrobe.model.suggestName
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

/** The three ways in from "+" on the item list. */
@Composable
fun AddMenu(onCamera: () -> Unit, onGallery: (List<String>) -> Unit, onName: (String) -> Unit, onDismiss: () -> Unit) {
    var naming by remember { mutableStateOf(false) }
    val gallery = rememberGallery(onGallery)
    androidx.compose.material3.AlertDialog(onDismissRequest = onDismiss, confirmButton = {}, containerColor = Color.White,
        title = { Text("Add") },
        text = {
            Column {
                listOf("◉  Take a photo" to "one item, or several in a row", "▦  From gallery" to "one or many",
                    "Aa  Just a name" to "add a photo later").forEachIndexed { i, (t, sub) ->
                    Column(Modifier.fillMaxWidth().clickable {
                        when (i) { 0 -> onCamera(); 1 -> gallery(); else -> naming = true }
                    }.padding(vertical = 12.dp)) {
                        Text(t, fontSize = 16.sp, color = Palette.ink); Muted(sub)
                    }
                }
            }
        })
    if (naming) TextDialog("Name", null, { v -> naming = false; if (v != null) onName(v) }, { naming = false }, hint = "e.g. “Madewell jeans”")
}

/** Opens the photo picker for one or many photos, copied into the app as they come back. */
@Composable
fun rememberGallery(onPicked: (List<String>) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) scope.launch { onPicked(uris.map { PhotoPipeline.importUri(context, it) }) }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

/** The camera: shoot several items in a row (or one, [single]), then review them one after another. */
@Composable
fun CameraScreen(single: Boolean, onDone: (List<String>) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    @Suppress("DEPRECATION") val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; if (!it) onCancel() }
    LaunchedEffect(Unit) { if (!granted) ask.launch(Manifest.permission.CAMERA) }
    val taken = remember { mutableStateListOf<String>() }
    var busy by remember { mutableStateOf(false) }
    val controller = remember { LifecycleCameraController(context).apply { cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA } }
    DisposableEffect(owner, granted) {
        if (granted) controller.bindToLifecycle(owner)
        onDispose { controller.unbind() }
    }
    val gallery = rememberGallery { picked -> onDone(taken + picked) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) AndroidView({ PreviewView(it).apply { this.controller = controller } }, Modifier.fillMaxSize())
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✕", color = Color.White, fontSize = 20.sp, modifier = Modifier.clickable(onClick = onCancel).padding(end = 16.dp))
            Spacer(Modifier.weight(1f))
            if (taken.isNotEmpty()) Text("${taken.size} TAKEN", style = Label.copy(color = Color.White))
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("▦", color = Color.White, fontSize = 28.sp, modifier = Modifier.width(72.dp).clickable { gallery() })
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(72.dp).clip(CircleShape).border(4.dp, Color.White, CircleShape).padding(6.dp).clip(CircleShape)
                .background(if (busy) Color.Gray else Color.White).clickable(enabled = !busy) {
                    busy = true
                    val (name, file) = PhotoPipeline.newPhotoFile(context)
                    controller.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(r: ImageCapture.OutputFileResults) {
                                busy = false; taken += name
                                if (single) onDone(taken.toList())
                            }
                            override fun onError(e: ImageCaptureException) { busy = false }
                        })
                })
            Spacer(Modifier.weight(1f))
            Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                if (taken.isNotEmpty()) Text("DONE", style = Label.copy(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable { onDone(taken.toList()) }.padding(8.dp))
            }
        }
    }
}

/**
 * Reviewing a new item, from a photo (processed while you look: background removed, straightened, colours found)
 * or from a typed name (brand and type read from it). Only the fields that make it complete up front; nothing
 * required. [photo] null: from a name.
 */
@Composable
fun ReviewScreen(
    photo: String?, typed: String?, index: Int, total: Int, all: List<Item>, groups: List<Group>, shops: List<Shop>,
    onSave: (Item) -> Unit, onSaveShop: (Shop) -> Unit, onNext: () -> Unit, onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val parsed = remember(typed) { typed?.let { t -> parseName(t, all.mapNotNull { it.brand }.distinct()) } }
    var draft by remember(photo, typed) {
        mutableStateOf(Item(id = UUID.randomUUID().toString(), name = typed ?: suggestName(null, null), type = parsed?.type ?: "",
            brand = parsed?.brand, colours = listOfNotNull(parsed?.colour?.let { com.kzhovn.wardrobe.data.Colour(it) }), groups = groups.take(1).map { it.name }, whenFrom = LocalDate.now().toString()))
    }
    // The name follows type and colour until you change it yourself.
    var named by remember(photo, typed) { mutableStateOf(typed != null) }
    var status by remember(photo) { mutableStateOf(if (photo != null) "Removing background…" else null) }
    var adjusting by remember { mutableStateOf(false) }
    fun update(new: Item) {
        if (new.name != draft.name) named = true
        draft = if (named) new else new.copy(name = suggestName(new.type.ifEmpty { null }, new.colours.firstOrNull()))
    }
    LaunchedEffect(photo) {
        if (photo == null) return@LaunchedEffect
        runCatching { PhotoPipeline.process(context, photo, PhotoEdits()) }.onSuccess { (p, colours) ->
            update(draft.copy(photos = listOf(p), colours = draft.colours.ifEmpty { colours }))
            status = "✓ background removed  ✓ straightened  ✓ colours found"
        }.onFailure {
            // Kept as it is; the background can be removed later (fill in, or Adjust).
            update(draft.copy(photos = listOf(com.kzhovn.wardrobe.data.Photo(photo, removeBackground = true))))
            status = it.message
        }
    }

    if (adjusting && photo != null) {
        PhotoEditor(draft.photos.firstOrNull() ?: com.kzhovn.wardrobe.data.Photo(photo, removeBackground = true),
            onDone = { p, colours -> update(draft.copy(photos = listOf(p), colours = draft.colours.ifEmpty { colours })); adjusting = false },
            onCancel = { adjusting = false })
        return
    }
    Column(Modifier.fillMaxSize().background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 14.dp, 16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("✕", color = Palette.mute, fontSize = 17.sp, modifier = Modifier.clickable(onClick = onCancel).padding(end = 14.dp))
            Text("NEW ITEM" + if (total > 1) " · ${index + 1} OF $total" else "", style = Label.copy(fontSize = 14.sp, color = Palette.ink, fontWeight = FontWeight.SemiBold))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(120.dp)) {
                    if (draft.photos.isNotEmpty()) ItemPhoto(draft, Modifier.fillMaxSize())
                    else if (photo != null) ItemPhoto(draft, Modifier.fillMaxSize(), photo = photo)
                    else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(Palette.soft))
                }
                Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    status?.let { Text(it, fontSize = 12.sp, color = Palette.mute) }
                    if (draft.photos.isNotEmpty()) TextAction("Adjust") { adjusting = true }
                    parsed?.let { p ->
                        Muted(listOfNotNull(p.brand?.let { "brand $it" }, p.type?.let { "type ${com.kzhovn.wardrobe.model.Types[it]?.label}" })
                            .joinToString(" · ").ifEmpty { "name kept as typed" })
                    }
                }
            }
            Details(draft, all, groups, shops, ::update, onSaveShop, isNew = true)
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (index + 1 < total) TextButton(onClick = onNext) { Text("Skip") }
            Button(onClick = { onSave(draft); onNext() }, enabled = photo == null || draft.photos.isNotEmpty()) { Text(if (index + 1 < total) "Save & next photo" else "Save") }
        }
    }
}
