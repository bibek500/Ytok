package com.example.ui.create

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MediaUploadState
import com.example.YtokViewModel
import com.example.core.YtokStrings
import com.example.core.parseHashtags
import com.example.core.parseHexColor
import com.example.ui.components.YtokHeaderRow
import com.example.ui.theme.YtokObsidian
import com.example.ui.theme.YtokPink
import com.example.ui.theme.YtokWhite

@Composable
fun CreatePostScreen(
    vm: YtokViewModel,
    strings: YtokStrings,
    onPublished: () -> Unit,
) {
    val context = LocalContext.current
    val tracks by vm.musicTracks.collectAsStateWithLifecycle()
    val drafts by vm.drafts.collectAsStateWithLifecycle()
    val uploadState by vm.uploadState.collectAsStateWithLifecycle()
    val isUploading = uploadState is MediaUploadState.Uploading

    var postType by remember { mutableStateOf("VIDEO") } // VIDEO, PHOTO, SLIDESHOW
    var pickedUri by remember { mutableStateOf("") }
    var pickedUris by remember { mutableStateOf<List<String>>(emptyList()) }
    var caption by remember { mutableStateOf("") }
    var hashtagsRaw by remember { mutableStateOf("ytok, nepal") }
    var selectedFilter by remember { mutableStateOf("Original") }
    var selectedCoverHex by remember { mutableStateOf("#FF1E6E") }
    var durationSec by remember { mutableFloatStateOf(15f) }
    var selectedMusicId by remember { mutableStateOf("") }
    var selectedMusicTitle by remember { mutableStateOf("Original Sound") }
    var selectedMusicArtist by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("PUBLIC") }
    var showMusicPicker by remember { mutableStateOf(false) }

    val filters = listOf("Original", "Neon Pink", "Himalayan Cool", "Warm Glow", "Vintage", "Mono B&W")
    val coverColors = listOf("#FF1E6E", "#FF4D8D", "#7C3AED", "#0EA5E9", "#10B981", "#F59E0B", "#1E1B26")

    // Zero-permission Android Photo Picker (Play Policy compliant!)
    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            pickedUri = uri.toString()
            pickedUris = emptyList()
            vm.showToast("Media attached from Photo Picker")
        }
    }
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        if (uris.isNotEmpty()) {
            pickedUris = uris.map { it.toString() }
            pickedUri = pickedUris.first()
            vm.showToast("${uris.size} photos attached for slideshow")
        }
    }

    // Camera recording launcher with runtime CAMERA permission
    val cameraVideoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (uri != null) {
            pickedUri = uri.toString()
            postType = "VIDEO"
            vm.showToast("Recorded video ready to publish")
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_DURATION_LIMIT, durationSec.toInt())
            }
            runCatching { cameraVideoLauncher.launch(intent) }
                .onFailure { vm.showToast("No camera app available on this device") }
        } else {
            vm.showToast("Camera permission denied — use Photo Picker instead")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            YtokHeaderRow(
                title = strings.creatorStudio,
                subtitle = "Upload videos, photos, or slideshows to Ytok",
            )
        }

        // Format switcher
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("VIDEO" to "Short Video", "PHOTO" to "Photo Post", "SLIDESHOW" to "Slideshow").forEach { (type, label) ->
                    FilterChip(
                        selected = postType == type,
                        onClick = { postType = type },
                        label = { Text(label) },
                    )
                }
            }
        }

        // Live visual preview card
        item {
            val cover = parseHexColor(selectedCoverHex)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(cover, Color(0xFF1A1423), YtokObsidian)))
                    .padding(16.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50.dp),
                    color = YtokWhite.copy(alpha = 0.16f),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Text(
                        text = "$postType • $selectedFilter • ${durationSec.toInt()}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = YtokWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = caption.ifBlank { "Your caption preview appears here..." },
                        style = MaterialTheme.typography.titleMedium,
                        color = YtokWhite,
                        maxLines = 2,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (pickedUri.isNotBlank()) "Media attached (${if (pickedUris.isNotEmpty()) "${pickedUris.size} items" else "1 item"})" else "Select media below or publish styled poster",
                        style = MaterialTheme.typography.labelSmall,
                        color = YtokWhite.copy(alpha = 0.78f),
                    )
                }
            }
        }

        // Media Pickers & Camera
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        when (postType) {
                            "SLIDESHOW" -> multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            "PHOTO" -> singlePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            else -> singlePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("pick_media_button"),
                ) {
                    Icon(
                        imageVector = when (postType) {
                            "SLIDESHOW" -> Icons.Rounded.Collections
                            "PHOTO" -> Icons.Rounded.PhotoLibrary
                            else -> Icons.Rounded.VideoLibrary
                        },
                        contentDescription = "Pick media",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (postType == "SLIDESHOW") "Pick Photos" else "Pick Media", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
                                putExtra(MediaStore.EXTRA_DURATION_LIMIT, durationSec.toInt())
                            }
                            runCatching { cameraVideoLauncher.launch(intent) }
                                .onFailure { vm.showToast("Camera app unavailable") }
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("record_camera_button"),
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Record video", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Record", maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Cross-device streaming uploads media directly to Firebase Storage (max 100 MB video / 10 MB photo). Make sure Storage is activated and storage.rules is deployed in Firebase Console.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Caption & Hashtags
        item {
            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(500) },
                label = { Text("Caption") },
                placeholder = { Text("Share something unforgettable with Nepal & the world...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("create_caption_input"),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = hashtagsRaw,
                onValueChange = { hashtagsRaw = it },
                label = { Text("Hashtags (comma or space separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Music selector
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showMusicPicker = true },
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = YtokPink)
                        Column {
                            Text(selectedMusicTitle, style = MaterialTheme.typography.titleSmall)
                            Text("Tap to choose from licensed Music Library", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text("Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Filter & Cover Color
        item {
            Text("Filter / Effect", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { f ->
                    FilterChip(selected = selectedFilter == f, onClick = { selectedFilter = f }, label = { Text(f) })
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Cover Accent Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                coverColors.forEach { hex ->
                    val active = hex == selectedCoverHex
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { selectedCoverHex = hex }
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(
                                width = if (active) 3.dp else 0.dp,
                                color = if (active) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }

        // Duration Trim Slider & Visibility
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Duration Trim", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${durationSec.toInt()} sec", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = durationSec,
                onValueChange = { durationSec = it },
                valueRange = 5f..60f,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = visibility == "PUBLIC", onClick = { visibility = "PUBLIC" }, label = { Text("Public") })
                FilterChip(selected = visibility == "PRIVATE", onClick = { visibility = "PRIVATE" }, label = { Text("Private") })
            }
        }

        // Live Upload Progress / Error feedback
        when (val state = uploadState) {
            is MediaUploadState.Uploading -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = YtokPink.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth().testTag("upload_progress_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = state.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "${(state.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = YtokPink,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { state.progress },
                                modifier = Modifier.fillMaxWidth(),
                                color = YtokPink,
                            )
                        }
                    }
                }
            }
            is MediaUploadState.Error -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { vm.clearUploadError() }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
            MediaUploadState.Idle -> Unit
        }

        // Publish / Save Draft Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        vm.saveDraft(
                            postType = postType,
                            mediaUri = pickedUri,
                            coverColorHex = selectedCoverHex,
                            caption = caption.ifBlank { "Untitled draft" },
                            hashtags = parseHashtags(hashtagsRaw),
                            musicTitle = selectedMusicTitle,
                            musicArtist = selectedMusicArtist,
                            filterName = selectedFilter,
                            durationSec = durationSec.toLong(),
                        )
                    },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("save_draft_button"),
                ) {
                    Icon(Icons.Rounded.Drafts, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(strings.saveDraft)
                }
                Button(
                    onClick = {
                        if (caption.isBlank() && pickedUri.isBlank()) {
                            vm.showToast("Add a caption or pick media before publishing")
                        } else {
                            vm.publishPost(
                                context = context,
                                postType = postType,
                                mediaUri = pickedUri,
                                mediaUris = pickedUris,
                                coverColorHex = selectedCoverHex,
                                caption = caption.trim(),
                                hashtags = parseHashtags(hashtagsRaw),
                                musicId = selectedMusicId,
                                musicTitle = selectedMusicTitle,
                                musicArtist = selectedMusicArtist,
                                filterName = selectedFilter,
                                durationSec = durationSec.toLong(),
                                visibility = visibility,
                                onSuccess = {
                                    caption = ""
                                    pickedUri = ""
                                    pickedUris = emptyList()
                                    onPublished()
                                },
                            )
                        }
                    },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("publish_post_button"),
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Uploading...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(strings.publishPost, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Saved Drafts list
        if (drafts.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text("Your Drafts (${drafts.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(drafts, key = { it.id }) { draft ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).clickable {
                            caption = draft.caption
                            postType = draft.postType
                            pickedUri = draft.mediaUri
                            selectedFilter = draft.filterName
                            selectedCoverHex = draft.coverColorHex
                            durationSec = draft.durationSec.toFloat()
                            hashtagsRaw = draft.hashtags.joinToString(", ")
                            vm.showToast("Draft loaded into editor")
                        }) {
                            Text(draft.caption.ifBlank { "Untitled draft" }, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text("${draft.postType} • ${draft.filterName} • ${draft.durationSec}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.deleteDraft(draft.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete draft", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showMusicPicker) {
        AlertDialog(
            onDismissRequest = { showMusicPicker = false },
            title = { Text("Choose Licensed Sound") },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedMusicId = ""
                                selectedMusicTitle = "Original Sound"
                                selectedMusicArtist = ""
                                showMusicPicker = false
                            },
                        ) {
                            Text("Original Sound (Use your own audio)", modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    items(tracks, key = { it.id }) { t ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().clickable {
                                selectedMusicId = t.id
                                selectedMusicTitle = t.title
                                selectedMusicArtist = t.artist
                                showMusicPicker = false
                            },
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(t.title, style = MaterialTheme.typography.titleSmall)
                                Text("${t.artist} • ${t.language} • ${t.licenseType}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMusicPicker = false }) { Text("Close") } },
        )
    }
}
