package com.example.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AuthUser
import com.example.data.model.UserProfile
import com.example.ui.components.CircularCropPreviewCard
import com.example.ui.components.FramedCircularAvatar
import com.example.ui.components.PrimarySubmitIdeaButton
import com.example.util.CircularBitmapCropper
import com.example.util.LocalHapticFeedbackManager
import com.example.util.ProfilePhotoStorage
import kotlinx.coroutines.launch
import java.io.File

internal const val PROFILE_DISPLAY_NAME_MIN_LENGTH = 2
internal const val PROFILE_DISPLAY_NAME_MAX_LENGTH = 100
internal const val PROFILE_BIO_MAX_LENGTH = 2000

enum class ProfileFieldError {
    NAME_REQUIRED,
    NAME_TOO_SHORT,
    NAME_TOO_LONG,
    BIO_REQUIRED,
    BIO_TOO_LONG
}

data class ProfileSettingsValidationResult(
    val displayNameError: String? = null,
    val displayNameErrorType: ProfileFieldError? = null,
    val bioError: String? = null,
    val bioErrorType: ProfileFieldError? = null
) {
    val isValid: Boolean
        get() = displayNameError == null && bioError == null
}

fun validateProfileSettingsInput(
    displayName: String,
    bio: String
): ProfileSettingsValidationResult {
    val cleanName = displayName.trim()
    val cleanBio = bio.trim()
    val (nameError, nameErrorType) = when {
        cleanName.isEmpty() ->
            "Display name is required." to ProfileFieldError.NAME_REQUIRED
        cleanName.length < PROFILE_DISPLAY_NAME_MIN_LENGTH ->
            "Display name must be at least $PROFILE_DISPLAY_NAME_MIN_LENGTH characters." to ProfileFieldError.NAME_TOO_SHORT
        cleanName.length > PROFILE_DISPLAY_NAME_MAX_LENGTH ->
            "Display name must be $PROFILE_DISPLAY_NAME_MAX_LENGTH characters or fewer." to ProfileFieldError.NAME_TOO_LONG
        else -> null to null
    }
    val (bioError, bioErrorType) = when {
        cleanBio.isEmpty() ->
            "Bio is required. Tell collaborators about yourself." to ProfileFieldError.BIO_REQUIRED
        cleanBio.length > PROFILE_BIO_MAX_LENGTH ->
            "Bio must be 2,000 characters or fewer." to ProfileFieldError.BIO_TOO_LONG
        else -> null to null
    }
    return ProfileSettingsValidationResult(
        displayNameError = nameError,
        displayNameErrorType = nameErrorType,
        bioError = bioError,
        bioErrorType = bioErrorType
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    currentUser: AuthUser?,
    userProfile: UserProfile?,
    isSaving: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSaveProfile: (displayName: String, bio: String, avatarUrl: String?) -> Unit,
    onSignInClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSubmitIdeaClick: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedbackManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val persistedName = userProfile?.name?.takeIf { it.isNotBlank() }
        ?: currentUser?.name.orEmpty()
    val persistedBio = userProfile?.bio.orEmpty()
    val avatarUrl = userProfile?.avatarUrl?.takeIf { it.isNotBlank() }
        ?: currentUser?.avatarUrl
    val email = userProfile?.email?.takeIf { it.isNotBlank() }
        ?: currentUser?.email.orEmpty()
    val roleLabel = userProfile?.role?.takeIf { it.isNotBlank() }
        ?: currentUser?.role?.takeIf { it.isNotBlank() }
        ?: "Creator"

    var displayName by rememberSaveable { mutableStateOf(persistedName) }
    var bio by rememberSaveable { mutableStateOf(persistedBio) }
    var pendingPreviewUri by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPreviewFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPreviewWidth by rememberSaveable { mutableStateOf(0) }
    var pendingPreviewHeight by rememberSaveable { mutableStateOf(0) }
    var cropZoom by rememberSaveable { mutableStateOf(1f) }
    var cropPanX by rememberSaveable { mutableStateOf(0f) }
    var cropPanY by rememberSaveable { mutableStateOf(0f) }
    var pendingCaptureFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    var cameraErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var hasUserEdited by rememberSaveable { mutableStateOf(false) }
    var displayNameTouched by rememberSaveable { mutableStateOf(false) }
    var bioTouched by rememberSaveable { mutableStateOf(false) }
    var showValidationErrors by rememberSaveable { mutableStateOf(false) }

    val cameraPermissionDeniedText = stringResource(R.string.profile_settings_camera_permission_denied)
    val cameraUnavailableText = stringResource(R.string.profile_settings_camera_unavailable)
    val galleryUnavailableText = stringResource(R.string.profile_settings_gallery_unavailable)
    val photoSaveFailedText = stringResource(R.string.profile_settings_photo_save_failed)

    fun clearPendingPhotoPreview() {
        pendingPreviewFilePath?.let { path -> runCatching { File(path).delete() } }
        pendingPreviewUri = null
        pendingPreviewFilePath = null
        pendingPreviewWidth = 0
        pendingPreviewHeight = 0
        cropZoom = 1f
        cropPanX = 0f
        cropPanY = 0f
        cameraErrorMessage = null
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturePath = pendingCaptureFilePath
        pendingCaptureFilePath = null
        val captureFile = capturePath?.let(::File)
        if (success && captureFile != null) {
            isProcessingPhoto = true
            cameraErrorMessage = null
            scope.launch {
                val result = ProfilePhotoStorage.prepareCapturedPhotoPreview(
                    context = context,
                    sourceFile = captureFile
                )
                isProcessingPhoto = false
                result
                    .onSuccess { preview ->
                        pendingPreviewUri = preview.uri
                        pendingPreviewFilePath = preview.filePath
                        pendingPreviewWidth = preview.width
                        pendingPreviewHeight = preview.height
                        cropZoom = 1f
                        cropPanX = 0f
                        cropPanY = 0f
                        hasUserEdited = true
                        cameraErrorMessage = null
                        if (errorMessage != null) onClearError()
                        haptics.success()
                    }
                    .onFailure {
                        cameraErrorMessage = photoSaveFailedText
                        haptics.reject()
                    }
            }
        } else {
            captureFile?.let { runCatching { it.delete() } }
        }
    }

    fun launchCameraCapture() {
        cameraErrorMessage = null
        try {
            val (captureFile, captureUri) = ProfilePhotoStorage.createCameraCaptureTarget(context)
            pendingCaptureFilePath = captureFile.absolutePath
            takePictureLauncher.launch(captureUri)
        } catch (_: ActivityNotFoundException) {
            pendingCaptureFilePath = null
            cameraErrorMessage = cameraUnavailableText
            haptics.reject()
        } catch (_: Exception) {
            pendingCaptureFilePath = null
            cameraErrorMessage = photoSaveFailedText
            haptics.reject()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            cameraErrorMessage = cameraPermissionDeniedText
            haptics.reject()
        }
    }

    fun handleGalleryUriSelected(selectedUri: Uri?) {
        if (selectedUri == null) return
        isProcessingPhoto = true
        cameraErrorMessage = null
        scope.launch {
            val result = ProfilePhotoStorage.prepareGalleryPhotoPreview(
                context = context,
                sourceUri = selectedUri
            )
            isProcessingPhoto = false
            result
                .onSuccess { preview ->
                    pendingPreviewUri = preview.uri
                    pendingPreviewFilePath = preview.filePath
                    pendingPreviewWidth = preview.width
                    pendingPreviewHeight = preview.height
                    cropZoom = 1f
                    cropPanX = 0f
                    cropPanY = 0f
                    hasUserEdited = true
                    cameraErrorMessage = null
                    if (errorMessage != null) onClearError()
                    haptics.success()
                }
                .onFailure {
                    cameraErrorMessage = photoSaveFailedText
                    haptics.reject()
                }
        }
    }

    val galleryPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { selectedUri ->
        handleGalleryUriSelected(selectedUri)
    }

    val galleryGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { selectedUri ->
        handleGalleryUriSelected(selectedUri)
    }

    fun onChooseFromGalleryTapped() {
        if (isSaving || isProcessingPhoto) return
        haptics.tap()
        cameraErrorMessage = null
        try {
            galleryPhotoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: ActivityNotFoundException) {
            try {
                galleryGetContentLauncher.launch("image/*")
            } catch (_: ActivityNotFoundException) {
                cameraErrorMessage = galleryUnavailableText
                haptics.reject()
            } catch (_: Exception) {
                cameraErrorMessage = photoSaveFailedText
                haptics.reject()
            }
        } catch (_: Exception) {
            cameraErrorMessage = photoSaveFailedText
            haptics.reject()
        }
    }

    fun onTakePhotoTapped() {
        if (isSaving || isProcessingPhoto) return
        haptics.tap()
        cameraErrorMessage = null
        val hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Seed inputs from Firestore once loaded without overwriting in-progress edits.
    LaunchedEffect(persistedName, persistedBio) {
        if (!hasUserEdited) {
            displayName = persistedName
            bio = persistedBio
        }
    }

    val hasPhotoChange = !pendingPreviewUri.isNullOrBlank() && !pendingPreviewFilePath.isNullOrBlank()
    val validation = validateProfileSettingsInput(displayName, bio)
    val hasChanges = displayName.trim() != persistedName.trim() ||
        bio.trim() != persistedBio.trim() ||
        hasPhotoChange

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("profile_settings_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        haptics.tap()
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("profile_settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.profile_settings_cd_back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.profile_settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (currentUser == null) {
                // Signed-out prompt card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_settings_sign_in_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.profile_settings_sign_in_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.profile_settings_sign_in_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                haptics.tap()
                                onSignInClick()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_settings_sign_in_button")
                        ) {
                            Text(
                                text = stringResource(R.string.action_sign_in_google),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                // Live Profile Preview Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 2.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_settings_preview_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clickable(
                                            enabled = !isSaving && !isProcessingPhoto,
                                            role = Role.Button,
                                            onClickLabel = stringResource(R.string.profile_settings_cd_change_photo),
                                            onClick = {
                                                haptics.tap()
                                                showPhotoSourceSheet = true
                                            }
                                        )
                                        .testTag("profile_settings_avatar_camera_button")
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        border = BorderStroke(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (hasPhotoChange) {
                                                FramedCircularAvatar(
                                                    imageModel = pendingPreviewUri,
                                                    imageWidth = pendingPreviewWidth,
                                                    imageHeight = pendingPreviewHeight,
                                                    zoom = cropZoom,
                                                    panX = cropPanX,
                                                    panY = cropPanY,
                                                    size = 72.dp,
                                                    contentDescription = stringResource(R.string.profile_settings_cd_avatar)
                                                )
                                            } else if (!avatarUrl.isNullOrBlank()) {
                                                val avatarModel = remember(avatarUrl) {
                                                    CircularBitmapCropper.toDisplayModel(avatarUrl)
                                                }
                                                AsyncImage(
                                                    model = avatarModel,
                                                    contentDescription = stringResource(R.string.profile_settings_cd_avatar),
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(CircleShape)
                                                )
                                            } else {
                                                val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString()
                                                    ?: currentUser.name.firstOrNull()?.uppercaseChar()?.toString()
                                                    ?: "I"
                                                Text(
                                                    text = initial,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            if (isProcessingPhoto) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(24.dp),
                                                        strokeWidth = 2.5.dp,
                                                        color = MaterialTheme.colorScheme.onPrimary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .align(Alignment.BottomEnd)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.CameraAlt,
                                                contentDescription = stringResource(R.string.profile_settings_cd_take_photo),
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = displayName.trim().ifBlank { "Innovator" },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = roleLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    if (email.isNotBlank()) {
                                        Text(
                                            text = email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Camera & Gallery Photo Controls
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onTakePhotoTapped() },
                                        enabled = !isSaving && !isProcessingPhoto,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_settings_take_photo_button")
                                    ) {
                                        if (isProcessingPhoto) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.profile_settings_photo_processing),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.CameraAlt,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(
                                                    if (hasPhotoChange) {
                                                        R.string.profile_settings_retake_photo
                                                    } else {
                                                        R.string.profile_settings_take_photo
                                                    }
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { onChooseFromGalleryTapped() },
                                        enabled = !isSaving && !isProcessingPhoto,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_settings_pick_gallery_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PhotoLibrary,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.profile_settings_choose_gallery),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (hasPhotoChange) {
                                    OutlinedButton(
                                        onClick = {
                                            haptics.tap()
                                            clearPendingPhotoPreview()
                                        },
                                        enabled = !isSaving && !isProcessingPhoto,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_settings_revert_photo_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.RestartAlt,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.profile_settings_revert_photo),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = hasPhotoChange && cameraErrorMessage.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.testTag("profile_settings_photo_ready_hint")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.profile_settings_photo_ready_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            AnimatedVisibility(visible = !cameraErrorMessage.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("profile_settings_camera_error_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = cameraErrorMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )

                            Text(
                                text = bio.trim().ifBlank {
                                    stringResource(R.string.profile_settings_bio_empty_preview)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (bio.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Interactive Circular Crop Preview shown immediately during & after camera capture before saving
                AnimatedVisibility(
                    visible = hasPhotoChange || isProcessingPhoto,
                    enter = fadeIn() + expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    CircularCropPreviewCard(
                        previewUri = pendingPreviewUri,
                        imageWidth = pendingPreviewWidth,
                        imageHeight = pendingPreviewHeight,
                        zoom = cropZoom,
                        panX = cropPanX,
                        panY = cropPanY,
                        enabled = !isSaving && !isProcessingPhoto,
                        isProcessing = isProcessingPhoto,
                        onTransformChange = { nextZoom, nextPanX, nextPanY ->
                            cropZoom = nextZoom
                            cropPanX = nextPanX
                            cropPanY = nextPanY
                        },
                        onResetFrame = {
                            haptics.tap()
                            cropZoom = 1f
                            cropPanX = 0f
                            cropPanY = 0f
                        },
                        onRetakeClick = { onTakePhotoTapped() },
                        onChooseGalleryClick = { onChooseFromGalleryTapped() },
                        onDiscardClick = {
                            haptics.tap()
                            clearPendingPhotoPreview()
                        }
                    )
                }

                // Editable Form Card
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.profile_settings_section_identity),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            AnimatedVisibility(
                                visible = hasChanges,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.profile_settings_unsaved_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Display Name Field (real-time validation + save-attempt feedback)
                        val shouldShowNameError = showValidationErrors ||
                            displayNameTouched ||
                            displayName.trim().length > PROFILE_DISPLAY_NAME_MAX_LENGTH
                        val nameErrorText = if (shouldShowNameError) {
                            when (validation.displayNameErrorType) {
                                ProfileFieldError.NAME_REQUIRED ->
                                    stringResource(R.string.profile_settings_error_name_required)
                                ProfileFieldError.NAME_TOO_SHORT ->
                                    stringResource(R.string.profile_settings_error_name_too_short)
                                ProfileFieldError.NAME_TOO_LONG ->
                                    stringResource(R.string.profile_settings_error_name_too_long)
                                else -> null
                            }
                        } else {
                            null
                        }
                        val isNameValidIndicator = displayNameTouched && validation.displayNameError == null

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { next ->
                                displayName = next
                                hasUserEdited = true
                                displayNameTouched = true
                                if (errorMessage != null) onClearError()
                            },
                            label = { Text(stringResource(R.string.profile_settings_display_name_label)) },
                            placeholder = { Text(stringResource(R.string.profile_settings_display_name_placeholder)) },
                            singleLine = true,
                            enabled = !isSaving,
                            isError = nameErrorText != null,
                            trailingIcon = {
                                when {
                                    nameErrorText != null -> {
                                        Icon(
                                            imageVector = Icons.Filled.Error,
                                            contentDescription = stringResource(R.string.profile_settings_cd_field_error),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    isNameValidIndicator -> {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = stringResource(R.string.profile_settings_cd_field_valid),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            supportingText = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = nameErrorText.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("profile_settings_display_name_error")
                                    )
                                    Text(
                                        text = "${displayName.trim().length}/$PROFILE_DISPLAY_NAME_MAX_LENGTH",
                                        color = if (nameErrorText != null) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.testTag("profile_settings_display_name_counter")
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_settings_display_name_input")
                        )

                        // Bio Field (real-time validation + save-attempt feedback)
                        val shouldShowBioError = showValidationErrors ||
                            bioTouched ||
                            bio.trim().length > PROFILE_BIO_MAX_LENGTH
                        val bioErrorText = if (shouldShowBioError) {
                            when (validation.bioErrorType) {
                                ProfileFieldError.BIO_REQUIRED ->
                                    stringResource(R.string.profile_settings_error_bio_required)
                                ProfileFieldError.BIO_TOO_LONG ->
                                    stringResource(R.string.profile_settings_error_bio_too_long)
                                else -> null
                            }
                        } else {
                            null
                        }
                        val isBioValidIndicator = bioTouched && validation.bioError == null

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { next ->
                                bio = next
                                hasUserEdited = true
                                bioTouched = true
                                if (errorMessage != null) onClearError()
                            },
                            label = { Text(stringResource(R.string.profile_settings_bio_label)) },
                            placeholder = { Text(stringResource(R.string.profile_settings_bio_placeholder)) },
                            minLines = 4,
                            maxLines = 8,
                            enabled = !isSaving,
                            isError = bioErrorText != null,
                            trailingIcon = {
                                when {
                                    bioErrorText != null -> {
                                        Icon(
                                            imageVector = Icons.Filled.Error,
                                            contentDescription = stringResource(R.string.profile_settings_cd_field_error),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    isBioValidIndicator -> {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = stringResource(R.string.profile_settings_cd_field_valid),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            supportingText = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bioErrorText.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("profile_settings_bio_error")
                                    )
                                    Text(
                                        text = "${bio.trim().length}/$PROFILE_BIO_MAX_LENGTH",
                                        color = if (bioErrorText != null) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.testTag("profile_settings_bio_counter")
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_settings_bio_input")
                        )

                        // Inline Validation Summary Banner on failed save attempt
                        AnimatedVisibility(visible = showValidationErrors && !validation.isValid) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_settings_validation_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.profile_settings_validation_summary),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        // Inline Save Error Banner (Firestore / Network error)
                        AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_settings_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = errorMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        // Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasChanges) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tap()
                                        displayName = persistedName
                                        bio = persistedBio
                                        clearPendingPhotoPreview()
                                        hasUserEdited = false
                                        displayNameTouched = false
                                        bioTouched = false
                                        showValidationErrors = false
                                        onClearError()
                                    },
                                    enabled = !isSaving && !isProcessingPhoto,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("profile_settings_reset_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.RestartAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.profile_settings_reset_button))
                                }
                            }

                            Button(
                                onClick = {
                                    showValidationErrors = true
                                    displayNameTouched = true
                                    bioTouched = true
                                    if (!validation.isValid) {
                                        haptics.reject()
                                        return@Button
                                    }
                                    val previewPath = pendingPreviewFilePath
                                    if (hasPhotoChange && previewPath != null) {
                                        isProcessingPhoto = true
                                        cameraErrorMessage = null
                                        scope.launch {
                                            val result = CircularBitmapCropper.cropAndOptimizeFileForFirestore(
                                                previewFile = File(previewPath),
                                                zoom = cropZoom,
                                                panX = cropPanX,
                                                panY = cropPanY
                                            )
                                            isProcessingPhoto = false
                                            result
                                                .onSuccess { optimizedAvatar ->
                                                    haptics.success()
                                                    onSaveProfile(displayName, bio, optimizedAvatar.dataUri)
                                                }
                                                .onFailure {
                                                    cameraErrorMessage = photoSaveFailedText
                                                    haptics.reject()
                                                }
                                        }
                                    } else {
                                        haptics.success()
                                        onSaveProfile(displayName, bio, null)
                                    }
                                },
                                enabled = !isSaving && !isProcessingPhoto,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_settings_save_button")
                            ) {
                                if (isSaving || (isProcessingPhoto && hasPhotoChange)) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(
                                            if (isProcessingPhoto && !isSaving) {
                                                R.string.profile_settings_optimizing_button
                                            } else {
                                                R.string.profile_settings_saving_button
                                            }
                                        ),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.profile_settings_save_button),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                if (onSubmitIdeaClick != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_settings_submit_idea_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.profile_submit_idea_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.profile_submit_idea_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            PrimarySubmitIdeaButton(
                                onClick = onSubmitIdeaClick,
                                testTagName = "profile_settings_submit_idea_button",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Firestore sync info footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.profile_settings_synced_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showPhotoSourceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPhotoSourceSheet = false },
            modifier = Modifier.testTag("profile_settings_photo_source_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.profile_settings_photo_source_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        showPhotoSourceSheet = false
                        onTakePhotoTapped()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_settings_sheet_camera_option")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.profile_settings_photo_source_camera),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Button(
                    onClick = {
                        showPhotoSourceSheet = false
                        onChooseFromGalleryTapped()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("profile_settings_sheet_gallery_option")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.profile_settings_photo_source_gallery),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (hasPhotoChange) {
                    OutlinedButton(
                        onClick = {
                            showPhotoSourceSheet = false
                            haptics.tap()
                            clearPendingPhotoPreview()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_settings_sheet_revert_option")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = stringResource(R.string.profile_settings_revert_photo))
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
