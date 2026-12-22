package com.example.hokm.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.hokm.data.AvatarStorageManager
import com.example.hokm.engine.AvatarOption
import com.example.hokm.engine.PlayerManager
import com.example.hokm.engine.toPersianDigits
import com.example.hokm.ui.components.AvatarBadge
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceElevated
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.IvoryText
import com.example.ui.theme.IvoryTextMuted
import com.example.ui.theme.ObsidianGreen
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.SuccessEmerald
import kotlinx.coroutines.launch

/**
 * Dedicated Player Profile Screen for HOKM ROYALE:
 * - Username editor (auto-saved via DataStore)
 * - Personal Photo Upload via zero-permission Android Photo Picker + interactive circular crop/zoom
 * - Change / Remove photo / Revert to preset avatar
 * - Showcase of EXACTLY 5 bespoke 3D studio royal avatars
 * - Compact player statistics summary with link to full StatsScreen
 */
@Composable
fun ProfileScreen(
    playerName: String,
    avatarId: Int,
    customAvatarPath: String?,
    wins: Int,
    losses: Int,
    kots: Int,
    onNameChanged: (String) -> Unit,
    onSelectPresetAvatar: (Int) -> Unit,
    onSaveCustomAvatarPath: (String) -> Unit,
    onRemoveCustomAvatar: () -> Unit,
    onOpenStats: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var nameInput by remember { mutableStateOf(playerName) }
    var hasUserEditedName by remember { mutableStateOf(false) }
    LaunchedEffect(playerName) {
        if (!hasUserEditedName) {
            nameInput = playerName
        }
    }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingRenameAvatar by remember { mutableStateOf<AvatarOption?>(null) }
    var photoStatusMsg by remember { mutableStateOf<String?>(null) }
    val hasCustomPhoto = !customAvatarPath.isNullOrBlank()
    val currentPreset = PlayerManager.avatarById(avatarId)
    val presetNames = remember { PlayerManager.avatarOptions.map { it.persianName }.toSet() }

    fun handleSelectPresetAvatar(av: AvatarOption) {
        if (hasCustomPhoto) {
            AvatarStorageManager.deleteCustomAvatar(context, customAvatarPath)
        }
        onSelectPresetAvatar(av.id)
        val trimmed = nameInput.trim()
        if (trimmed.isEmpty() || trimmed in presetNames) {
            hasUserEditedName = true
            nameInput = av.persianName
            onNameChanged(av.persianName)
        } else if (trimmed != av.persianName) {
            pendingRenameAvatar = av
        }
    }

    // Play Policy compliant zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = AvatarStorageManager.decodeSampledBitmap(context, uri)
                if (decoded != null) {
                    pendingCropBitmap = decoded
                    photoStatusMsg = null
                } else {
                    photoStatusMsg = "امکان باز کردن این تصویر وجود نداشت"
                }
            }
        }
    }

    LaunchedEffect(photoStatusMsg) {
        if (photoStatusMsg != null) {
            kotlinx.coroutines.delay(3000L)
            photoStatusMsg = null
        }
    }

    SubScreenScaffold(title = "پروفایل بازیکن", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- Hero Avatar & Photo Picker Card ---
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = EmeraldSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, RoyalGold.copy(alpha = 0.42f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        AvatarBadge(
                            avatarId = avatarId,
                            size = 108.dp,
                            isActiveTurn = true,
                            customAvatarPath = customAvatarPath
                        )
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .testTag("profile_pick_photo_fab"),
                            shape = CircleShape,
                            color = RoyalGold,
                            border = BorderStroke(2.dp, ObsidianGreen),
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AddAPhoto,
                                    contentDescription = "انتخاب عکس شخصی",
                                    tint = ObsidianGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = nameInput.ifBlank { "نام بازیکن" },
                        style = MaterialTheme.typography.titleLarge,
                        color = if (nameInput.isBlank()) IvoryTextMuted else GoldHighlight,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = if (hasCustomPhoto) "تصویر شخصی فعال است"
                        else "آواتار فعال: ${currentPreset.persianName} • ${currentPreset.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryTextMuted,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianGreen),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("profile_upload_photo_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hasCustomPhoto) "تغییر عکس" else "عکس از گالری",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (hasCustomPhoto) {
                            OutlinedButton(
                                onClick = {
                                    AvatarStorageManager.deleteCustomAvatar(context, customAvatarPath)
                                    onRemoveCustomAvatar()
                                    photoStatusMsg = "عکس شخصی حذف شد و آواتار پیش‌فرض فعال گردید"
                                },
                                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("profile_remove_photo_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف عکس", tint = DangerRed, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("حذف", color = DangerRed, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (photoStatusMsg != null) {
                        Text(
                            text = photoStatusMsg!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessEmerald,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // --- Username Edit Card ---
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EmeraldSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(20.dp))
                        Text("نام کاربری", style = MaterialTheme.typography.titleSmall, color = GoldHighlight)
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { updated ->
                            val clean = updated.take(20)
                            hasUserEditedName = true
                            nameInput = clean
                            onNameChanged(clean)
                        },
                        placeholder = {
                            Text(
                                text = "نام بازیکن",
                                color = IvoryTextMuted.copy(alpha = 0.6f)
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RoyalGold,
                            unfocusedBorderColor = GoldDeep.copy(alpha = 0.5f),
                            focusedTextColor = IvoryText,
                            unfocusedTextColor = IvoryText,
                            cursorColor = GoldHighlight
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )
                    Text(
                        text = "ذخیره‌سازی به‌صورت خودکار انجام می‌شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = IvoryTextMuted
                    )
                }
            }

            // --- Compact Player Stats Summary ---
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EmeraldSurface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.3f)),
                onClick = onOpenStats,
                modifier = Modifier.testTag("profile_open_stats_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.BarChart, contentDescription = null, tint = GoldHighlight)
                        Column {
                            Text("آمار مسابقات", style = MaterialTheme.typography.titleSmall, color = GoldHighlight)
                            Text(
                                text = "برد: ${wins.toPersianDigits()}  •  باخت: ${losses.toPersianDigits()}  •  کُت: ${kots.toPersianDigits()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = IvoryTextMuted
                            )
                        }
                    }
                    Text("مشاهده", style = MaterialTheme.typography.labelMedium, color = RoyalGold)
                }
            }

            // --- EXACTLY 5 Studio 3D Preset Avatars ---
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = EmeraldSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.38f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Face, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(20.dp))
                            Text(
                                text = "آواتارهای اختصاصی (${PlayerManager.avatarOptions.size.toPersianDigits()} شخصیت)",
                                style = MaterialTheme.typography.titleSmall,
                                color = GoldHighlight
                            )
                        }
                        if (hasCustomPhoto) {
                            Text(
                                text = "بازگشت به آواتار",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalGold,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onRemoveCustomAvatar()
                                        photoStatusMsg = "آواتار پیش‌فرض مجدداً فعال شد"
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Balanced 3x2 grid for all 6 studio 3D avatars (3 male on top, 3 female below)
                    val topRow = PlayerManager.avatarOptions.take(3)
                    val bottomRow = PlayerManager.avatarOptions.drop(3).take(3)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        topRow.forEach { av ->
                            AvatarShowcaseCard(
                                avatarId = av.id,
                                name = av.persianName,
                                title = av.title,
                                isSelected = !hasCustomPhoto && av.id == avatarId,
                                onClick = { handleSelectPresetAvatar(av) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        bottomRow.forEach { av ->
                            AvatarShowcaseCard(
                                avatarId = av.id,
                                name = av.persianName,
                                title = av.title,
                                isSelected = !hasCustomPhoto && av.id == avatarId,
                                onClick = { handleSelectPresetAvatar(av) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    val renameTarget = pendingRenameAvatar
    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingRenameAvatar = null },
            containerColor = EmeraldSurface,
            titleContentColor = GoldHighlight,
            textContentColor = IvoryText,
            modifier = Modifier.testTag("profile_rename_confirm_dialog"),
            title = {
                Text(
                    text = "تغییر نام بازیکن؟",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GoldHighlight
                )
            },
            text = {
                Text(
                    text = "آیا می‌خواهید نام فعلی «${nameInput.trim()}» با نام این شخصیت «${renameTarget.persianName}» جایگزین شود؟",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        hasUserEditedName = true
                        nameInput = renameTarget.persianName
                        onNameChanged(renameTarget.persianName)
                        pendingRenameAvatar = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = ObsidianGreen
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("profile_rename_confirm_yes")
                ) {
                    Text("بله، جایگزین شود", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingRenameAvatar = null },
                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("profile_rename_confirm_no")
                ) {
                    Text("خیر، نام فعلی بماند", color = GoldHighlight)
                }
            }
        )
    }

    // --- Interactive Circular Pan/Zoom Crop Dialog ---
    val cropSource = pendingCropBitmap
    if (cropSource != null) {
        AvatarCropDialog(
            bitmap = cropSource,
            onDismiss = {
                cropSource.recycle()
                pendingCropBitmap = null
            },
            onConfirm = { scale, offsetXFrac, offsetYFrac ->
                scope.launch {
                    val savedPath = AvatarStorageManager.saveCroppedAvatar(
                        context = context,
                        source = cropSource,
                        scale = scale,
                        offsetXFraction = offsetXFrac,
                        offsetYFraction = offsetYFrac
                    )
                    cropSource.recycle()
                    pendingCropBitmap = null
                    if (savedPath != null) {
                        onSaveCustomAvatarPath(savedPath)
                        photoStatusMsg = "عکس پروفایل ذخیره شد"
                    } else {
                        photoStatusMsg = "خطا در ذخیره‌سازی عکس"
                    }
                }
            }
        )
    }
}

@Composable
private fun AvatarShowcaseCard(
    avatarId: Int,
    name: String,
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("profile_avatar_$avatarId"),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) EmeraldSurfaceElevated else DeepEmerald.copy(alpha = 0.85f),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) GoldHighlight else RoyalGold.copy(alpha = 0.28f)
        ),
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AvatarBadge(
                    avatarId = avatarId,
                    size = 64.dp,
                    isActiveTurn = isSelected
                )
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) GoldHighlight else IvoryText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = IvoryTextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "انتخاب شده",
                    tint = GoldHighlight,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun AvatarCropDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (scale: Float, offsetXFraction: Float, offsetYFraction: Float) -> Unit
) {
    var scale by remember { mutableFloatStateOf(1.1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var viewportSize by remember { mutableStateOf(IntSize(1, 1)) }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EmeraldSurfaceElevated,
            border = BorderStroke(1.5.dp, RoyalGold.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("برش و تنظیم عکس پروفایل", style = MaterialTheme.typography.titleMedium, color = GoldHighlight)
                Text(
                    text = "عکس را با دو انگشت بزرگ‌نمایی یا جابه‌جا کنید",
                    style = MaterialTheme.typography.bodySmall,
                    color = IvoryTextMuted,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(ObsidianGreen)
                        .border(2.5.dp, GoldHighlight, CircleShape)
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 3.8f)
                                scale = newScale
                                val maxOffset = (viewportSize.width * (newScale - 1f)) / 2f
                                offsetX = (offsetX + pan.x).coerceIn(-maxOffset.coerceAtLeast(180f), maxOffset.coerceAtLeast(180f))
                                offsetY = (offsetY + pan.y).coerceIn(-maxOffset.coerceAtLeast(180f), maxOffset.coerceAtLeast(180f))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = "پیش‌نمایش برش عکس",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("بزرگ‌نمایی", style = MaterialTheme.typography.labelSmall, color = IvoryTextMuted)
                    Slider(
                        value = scale,
                        onValueChange = { scale = it },
                        valueRange = 1f..3.8f,
                        colors = SliderDefaults.colors(
                            thumbColor = GoldHighlight,
                            activeTrackColor = RoyalGold,
                            inactiveTrackColor = DeepEmerald
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "بازنشانی", tint = GoldHighlight, modifier = Modifier.size(18.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("انصراف", color = IvoryText)
                    }
                    Button(
                        onClick = {
                            val side = viewportSize.width.coerceAtLeast(1).toFloat()
                            onConfirm(scale, offsetX / side, offsetY / side)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = ObsidianGreen),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("crop_confirm_button")
                    ) {
                        Text("تایید و ذخیره", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
