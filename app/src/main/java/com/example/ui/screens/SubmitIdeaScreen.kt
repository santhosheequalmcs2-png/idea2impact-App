package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BackendInnovation
import com.example.data.model.ExactCategories
import com.example.data.model.IdeaSubmissionDraft
import com.example.data.model.IdeaSubmissionFieldError
import com.example.data.model.IdeaSubmissionStep
import com.example.data.model.IdeaSubmissionValidationResult
import com.example.data.model.IdeaVisibilityOption
import com.example.data.model.validateFullIdeaSubmission
import com.example.data.model.validateIdeaSubmissionStep
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.PurpleGlow
import com.example.util.LocalHapticFeedbackManager

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubmitIdeaScreen(
    initialDraft: IdeaSubmissionDraft,
    isSubmitting: Boolean,
    submitError: String?,
    lastSubmittedInnovation: BackendInnovation?,
    onDraftChanged: (IdeaSubmissionDraft) -> Unit,
    onSaveDraft: (IdeaSubmissionDraft) -> Unit,
    onClearDraft: () -> Unit,
    onSubmit: (IdeaSubmissionDraft) -> Unit,
    onViewInDashboard: () -> Unit,
    onInspectSubmitted: (BackendInnovation) -> Unit,
    onStartAnother: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedbackManager.current
    var draft by remember { mutableStateOf(initialDraft) }
    var currentStepIndex by rememberSaveable {
        mutableIntStateOf(initialDraft.currentStepIndex.coerceIn(0, IdeaSubmissionStep.entries.lastIndex))
    }
    var hasLocalEdits by remember { mutableStateOf(false) }
    var validationResult by remember { mutableStateOf<IdeaSubmissionValidationResult?>(null) }
    var draftSavedBannerVisible by remember { mutableStateOf(false) }

    LaunchedEffect(initialDraft.updatedAtMs) {
        if (!hasLocalEdits && initialDraft.updatedAtMs > 0L) {
            draft = initialDraft
            currentStepIndex = initialDraft.currentStepIndex.coerceIn(0, IdeaSubmissionStep.entries.lastIndex)
        }
    }

    fun updateDraft(transform: (IdeaSubmissionDraft) -> IdeaSubmissionDraft) {
        hasLocalEdits = true
        draftSavedBannerVisible = false
        val updated = transform(draft).copy(currentStepIndex = currentStepIndex)
        draft = updated
        onDraftChanged(updated)
    }

    val activeStep = IdeaSubmissionStep.fromIndex(currentStepIndex)

    BackHandler {
        if (lastSubmittedInnovation == null && currentStepIndex > 0) {
            currentStepIndex -= 1
            validationResult = null
        } else {
            onBack()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("submit_idea_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.submit_idea_cd_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.submit_idea_screen_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (lastSubmittedInnovation == null) {
                            Text(
                                text = stringResource(
                                    R.string.submit_idea_step_counter,
                                    activeStep.index + 1,
                                    IdeaSubmissionStep.entries.size
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (lastSubmittedInnovation == null && draft.hasMeaningfulContent()) {
                        TextButton(
                            onClick = {
                                haptics.success()
                                onSaveDraft(draft.copy(currentStepIndex = currentStepIndex))
                                draftSavedBannerVisible = true
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("submit_idea_topbar_save_draft")
                        ) {
                            Text(stringResource(R.string.submit_idea_save_draft))
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (lastSubmittedInnovation != null) {
                SubmissionSuccessContent(
                    innovation = lastSubmittedInnovation,
                    onViewInDashboard = onViewInDashboard,
                    onInspectSubmitted = { onInspectSubmitted(lastSubmittedInnovation) },
                    onStartAnother = {
                        hasLocalEdits = false
                        draft = IdeaSubmissionDraft()
                        currentStepIndex = 0
                        validationResult = null
                        onStartAnother()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StepProgressHeader(
                        activeStep = activeStep,
                        onSelectStep = { targetIdx ->
                            if (targetIdx <= currentStepIndex) {
                                currentStepIndex = targetIdx
                                validationResult = null
                            } else {
                                val currentValidation = validateIdeaSubmissionStep(activeStep, draft)
                                if (currentValidation.isValid || targetIdx - currentStepIndex == 0) {
                                    if (targetIdx == currentStepIndex + 1) {
                                        currentStepIndex = targetIdx
                                        validationResult = null
                                    }
                                } else {
                                    validationResult = currentValidation
                                }
                            }
                        }
                    )

                    if (draftSavedBannerVisible) {
                        Surface(
                            color = EmeraldSuccess.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("submit_idea_draft_saved_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BookmarkAdded,
                                    contentDescription = null,
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.submit_idea_draft_saved),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (!submitError.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("submit_idea_error_banner")
                        ) {
                            Text(
                                text = submitError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = activeStep.fullTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = activeStep.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(R.string.submit_idea_required_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            when (activeStep) {
                                IdeaSubmissionStep.BASIC_IDEA -> StepBasicIdeaContent(
                                    draft = draft,
                                    validation = validationResult,
                                    onUpdate = ::updateDraft
                                )

                                IdeaSubmissionStep.INNOVATION_DETAILS -> StepInnovationDetailsContent(
                                    draft = draft,
                                    validation = validationResult,
                                    onUpdate = ::updateDraft
                                )

                                IdeaSubmissionStep.OPPORTUNITY -> StepOpportunityContent(
                                    draft = draft,
                                    validation = validationResult,
                                    onUpdate = ::updateDraft
                                )

                                IdeaSubmissionStep.PROTECTION_VISIBILITY -> StepVisibilityContent(
                                    draft = draft,
                                    validation = validationResult,
                                    onUpdate = ::updateDraft
                                )

                                IdeaSubmissionStep.REVIEW_SUBMIT -> StepReviewContent(
                                    draft = draft,
                                    onJumpToStep = { step ->
                                        currentStepIndex = step.index
                                        validationResult = null
                                    }
                                )
                            }
                        }
                    }

                    // Bottom Action Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (currentStepIndex > 0) {
                                    OutlinedButton(
                                        onClick = {
                                            haptics.tap()
                                            currentStepIndex -= 1
                                            validationResult = null
                                        },
                                        enabled = !isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("submit_idea_prev_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.submit_idea_prev_step))
                                    }
                                }

                                if (activeStep != IdeaSubmissionStep.REVIEW_SUBMIT) {
                                    Button(
                                        onClick = {
                                            val result = validateIdeaSubmissionStep(activeStep, draft)
                                            if (result.isValid) {
                                                haptics.success()
                                                validationResult = null
                                                val nextStep = (currentStepIndex + 1)
                                                    .coerceAtMost(IdeaSubmissionStep.entries.lastIndex)
                                                currentStepIndex = nextStep
                                                onDraftChanged(draft.copy(currentStepIndex = nextStep))
                                            } else {
                                                haptics.reject()
                                                validationResult = result
                                            }
                                        },
                                        enabled = !isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("submit_idea_next_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.submit_idea_next_step),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            val fullResult = validateFullIdeaSubmission(draft)
                                            if (fullResult.isValid) {
                                                haptics.success()
                                                validationResult = null
                                                onSubmit(draft)
                                            } else {
                                                haptics.reject()
                                                validationResult = fullResult
                                                fullResult.firstInvalidStepIndex()?.let { badStep ->
                                                    currentStepIndex = badStep
                                                }
                                            }
                                        },
                                        enabled = !isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("submit_idea_final_submit_button")
                                    ) {
                                        if (isSubmitting) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.submit_idea_submitting),
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.RocketLaunch,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.submit_idea_submit_button),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            if (draft.hasMeaningfulContent()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            haptics.success()
                                            onSaveDraft(draft.copy(currentStepIndex = currentStepIndex))
                                            draftSavedBannerVisible = true
                                        },
                                        enabled = !isSubmitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("submit_idea_save_draft_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.BookmarkAdded,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.submit_idea_save_draft))
                                    }

                                    TextButton(
                                        onClick = {
                                            haptics.reject()
                                            hasLocalEdits = true
                                            draft = IdeaSubmissionDraft()
                                            currentStepIndex = 0
                                            validationResult = null
                                            draftSavedBannerVisible = false
                                            onClearDraft()
                                        },
                                        enabled = !isSubmitting,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("submit_idea_clear_draft_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.dashboard_draft_discard))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
}

@Composable
private fun StepProgressHeader(
    activeStep: IdeaSubmissionStep,
    onSelectStep: (Int) -> Unit
) {
    val progress = (activeStep.index + 1).toFloat() / IdeaSubmissionStep.entries.size.toFloat()
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_step_progress")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IdeaSubmissionStep.entries.forEach { step ->
                    val isCurrent = step == activeStep
                    val isCompleted = step.index < activeStep.index
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                enabled = step.index <= activeStep.index,
                                role = Role.Tab
                            ) {
                                onSelectStep(step.index)
                            }
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .testTag("submit_idea_step_tab_${step.index}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCurrent -> MaterialTheme.colorScheme.primary
                                        isCompleted -> EmeraldSuccess
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                        ) {
                            Text(
                                text = (step.index + 1).toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.onPrimary
                                    isCompleted -> Color.White
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = step.shortTitle,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepBasicIdeaContent(
    draft: IdeaSubmissionDraft,
    validation: IdeaSubmissionValidationResult?,
    onUpdate: ((IdeaSubmissionDraft) -> IdeaSubmissionDraft) -> Unit
) {
    val titleErrorText = validation?.titleError?.let { errorText(it) }
    val categoryErrorText = validation?.categoryError?.let { errorText(it) }
    val shortErrorText = validation?.shortDescriptionError?.let { errorText(it) }
    val problemErrorText = validation?.problemError?.let { errorText(it) }

    OutlinedTextField(
        value = draft.title,
        onValueChange = { value -> onUpdate { it.copy(title = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_title)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_title)) },
        singleLine = true,
        isError = titleErrorText != null,
        supportingText = titleErrorText?.let { err -> { Text(err) } },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_title_input")
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.submit_idea_field_category),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ExactCategories.defaultItems.forEach { item ->
                val selected = draft.category.equals(item.name, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = { onUpdate { it.copy(category = item.name) } },
                    label = { Text(item.name, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("submit_idea_category_${item.name.lowercase().replace(" ", "_")}")
                )
            }
        }
        if (categoryErrorText != null) {
            Text(
                text = categoryErrorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    OutlinedTextField(
        value = draft.shortDescription,
        onValueChange = { value -> onUpdate { it.copy(shortDescription = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_short_desc)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_short_desc)) },
        minLines = 2,
        maxLines = 4,
        isError = shortErrorText != null,
        supportingText = shortErrorText?.let { err -> { Text(err) } },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_short_desc_input")
    )

    OutlinedTextField(
        value = draft.problemSolved,
        onValueChange = { value -> onUpdate { it.copy(problemSolved = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_problem)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_problem)) },
        minLines = 3,
        maxLines = 5,
        isError = problemErrorText != null,
        supportingText = problemErrorText?.let { err -> { Text(err) } },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_problem_input")
    )
}

@Composable
private fun StepInnovationDetailsContent(
    draft: IdeaSubmissionDraft,
    validation: IdeaSubmissionValidationResult?,
    onUpdate: ((IdeaSubmissionDraft) -> IdeaSubmissionDraft) -> Unit
) {
    val solutionErrorText = validation?.solutionError?.let { errorText(it) }
    val imageUrlErrorText = validation?.imageUrlError?.let { errorText(it) }

    OutlinedTextField(
        value = draft.solutionDescription,
        onValueChange = { value -> onUpdate { it.copy(solutionDescription = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_solution)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_solution)) },
        minLines = 3,
        maxLines = 6,
        isError = solutionErrorText != null,
        supportingText = solutionErrorText?.let { err -> { Text(err) } },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_solution_input")
    )

    OutlinedTextField(
        value = draft.innovationDetails,
        onValueChange = { value -> onUpdate { it.copy(innovationDetails = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_details)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_details)) },
        minLines = 2,
        maxLines = 5,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_details_input")
    )

    OutlinedTextField(
        value = draft.targetUsers,
        onValueChange = { value -> onUpdate { it.copy(targetUsers = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_target_users)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_target_users)) },
        minLines = 2,
        maxLines = 3,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_target_users_input")
    )

    OutlinedTextField(
        value = draft.supportingInfo,
        onValueChange = { value -> onUpdate { it.copy(supportingInfo = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_supporting)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_supporting)) },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_supporting_info_input")
    )

    OutlinedTextField(
        value = draft.imageUrl,
        onValueChange = { value -> onUpdate { it.copy(imageUrl = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_image_url)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_image_url)) },
        singleLine = true,
        isError = imageUrlErrorText != null,
        supportingText = imageUrlErrorText?.let { err -> { Text(err) } },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_image_url_input")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepOpportunityContent(
    draft: IdeaSubmissionDraft,
    validation: IdeaSubmissionValidationResult?,
    onUpdate: ((IdeaSubmissionDraft) -> IdeaSubmissionDraft) -> Unit
) {
    val fundingErrorText = validation?.fundingGoalError?.let { errorText(it) }
    val valuationErrorText = validation?.valuationError?.let { errorText(it) }

    OutlinedTextField(
        value = draft.marketUseCase,
        onValueChange = { value -> onUpdate { it.copy(marketUseCase = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_market)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_market)) },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_market_input")
    )

    OutlinedTextField(
        value = draft.potentialApplications,
        onValueChange = { value -> onUpdate { it.copy(potentialApplications = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_applications)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_applications)) },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_applications_input")
    )

    OutlinedTextField(
        value = draft.collaborationRequirements,
        onValueChange = { value -> onUpdate { it.copy(collaborationRequirements = value) } },
        label = { Text(stringResource(R.string.submit_idea_field_collab)) },
        placeholder = { Text(stringResource(R.string.submit_idea_hint_collab)) },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("submit_idea_collab_input")
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.submit_idea_field_stage),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        val stageOptions = ExactCategories.stages.filter { it != "All" }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            stageOptions.forEachIndexed { idx, label ->
                FilterChip(
                    selected = draft.stageIndex == idx,
                    onClick = { onUpdate { it.copy(stageIndex = idx) } },
                    label = { Text(label) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("submit_idea_stage_$idx")
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.submit_idea_toggle_licensing),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = draft.openToLicensing,
            onCheckedChange = { checked -> onUpdate { it.copy(openToLicensing = checked) } },
            modifier = Modifier.testTag("submit_idea_licensing_switch")
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.submit_idea_toggle_funding),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = draft.seekingFunding,
            onCheckedChange = { checked -> onUpdate { it.copy(seekingFunding = checked) } },
            modifier = Modifier.testTag("submit_idea_funding_switch")
        )
    }

    if (draft.seekingFunding) {
        OutlinedTextField(
            value = draft.fundingGoalText,
            onValueChange = { value -> onUpdate { it.copy(fundingGoalText = value) } },
            label = { Text(stringResource(R.string.submit_idea_field_funding_goal)) },
            placeholder = { Text("e.g. 50000") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = fundingErrorText != null,
            supportingText = fundingErrorText?.let { err -> { Text(err) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("submit_idea_funding_goal_input")
        )

        OutlinedTextField(
            value = draft.valuationText,
            onValueChange = { value -> onUpdate { it.copy(valuationText = value) } },
            label = { Text(stringResource(R.string.submit_idea_field_valuation)) },
            placeholder = { Text("e.g. 400000") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = valuationErrorText != null,
            supportingText = valuationErrorText?.let { err -> { Text(err) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("submit_idea_valuation_input")
        )
    }
}

@Composable
private fun StepVisibilityContent(
    draft: IdeaSubmissionDraft,
    validation: IdeaSubmissionValidationResult?,
    onUpdate: ((IdeaSubmissionDraft) -> IdeaSubmissionDraft) -> Unit
) {
    val selectedOption = IdeaVisibilityOption.fromValue(draft.visibility)
    val ownershipErrorText = validation?.ownershipError?.let { errorText(it) }

    Text(
        text = stringResource(R.string.submit_idea_visibility_heading),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IdeaVisibilityOption.entries.forEach { option ->
            val selected = selectedOption == option
            val icon = when (option) {
                IdeaVisibilityOption.PUBLIC -> Icons.Filled.Public
                IdeaVisibilityOption.RESTRICTED -> Icons.Filled.VerifiedUser
                IdeaVisibilityOption.PRIVATE -> Icons.Filled.Lock
            }
            Surface(
                onClick = { onUpdate { it.copy(visibility = option.firestoreValue) } },
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("submit_idea_visibility_${option.firestoreValue.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = option.title,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = option.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = option.securityNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    Surface(
        color = if (ownershipErrorText != null) MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (ownershipErrorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.submit_idea_ownership_label),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = draft.ownershipConfirmed,
                    onCheckedChange = { checked -> onUpdate { it.copy(ownershipConfirmed = checked) } },
                    modifier = Modifier.testTag("submit_idea_ownership_switch")
                )
            }
            Text(
                text = stringResource(R.string.submit_idea_ownership_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (ownershipErrorText != null) {
                Text(
                    text = ownershipErrorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun StepReviewContent(
    draft: IdeaSubmissionDraft,
    onJumpToStep: (IdeaSubmissionStep) -> Unit
) {
    val visibilityOption = IdeaVisibilityOption.fromValue(draft.visibility)
    val stageLabels = ExactCategories.stages.filter { it != "All" }
    val stageLabel = stageLabels.getOrElse(draft.stageIndex) { "Idea" }

    ReviewSectionCard(
        title = IdeaSubmissionStep.BASIC_IDEA.fullTitle,
        onEdit = { onJumpToStep(IdeaSubmissionStep.BASIC_IDEA) }
    ) {
        ReviewFieldRow("Title", draft.title)
        ReviewFieldRow("Category", draft.category)
        ReviewFieldRow("Short Description", draft.shortDescription)
        ReviewFieldRow("Problem Solved", draft.problemSolved)
    }

    ReviewSectionCard(
        title = IdeaSubmissionStep.INNOVATION_DETAILS.fullTitle,
        onEdit = { onJumpToStep(IdeaSubmissionStep.INNOVATION_DETAILS) }
    ) {
        ReviewFieldRow("Solution", draft.solutionDescription)
        draft.innovationDetails.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Details", it) }
        draft.targetUsers.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Target Users", it) }
        draft.supportingInfo.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Supporting Info", it) }
    }

    ReviewSectionCard(
        title = IdeaSubmissionStep.OPPORTUNITY.fullTitle,
        onEdit = { onJumpToStep(IdeaSubmissionStep.OPPORTUNITY) }
    ) {
        ReviewFieldRow("Stage", stageLabel)
        ReviewFieldRow("Open to Licensing", if (draft.openToLicensing) "Yes" else "No")
        ReviewFieldRow("Seeking Funding", if (draft.seekingFunding) "Yes" else "No")
        draft.fundingGoalText.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Funding Goal", "$$it") }
        draft.valuationText.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Estimated Valuation", "$$it") }
        draft.marketUseCase.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Market / Use Case", it) }
        draft.potentialApplications.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Applications", it) }
        draft.collaborationRequirements.trim().takeIf { it.isNotEmpty() }?.let { ReviewFieldRow("Collaboration Needed", it) }
    }

    ReviewSectionCard(
        title = IdeaSubmissionStep.PROTECTION_VISIBILITY.fullTitle,
        onEdit = { onJumpToStep(IdeaSubmissionStep.PROTECTION_VISIBILITY) }
    ) {
        ReviewFieldRow("Visibility", visibilityOption.title)
        ReviewFieldRow("Creator Declaration", if (draft.ownershipConfirmed) "Confirmed" else "Not confirmed yet")
    }
}

@Composable
private fun ReviewSectionCard(
    title: String,
    onEdit: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.submit_idea_edit_section))
                }
            }
            content()
        }
    }
}

@Composable
private fun ReviewFieldRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SubmissionSuccessContent(
    innovation: BackendInnovation,
    onViewInDashboard: () -> Unit,
    onInspectSubmitted: () -> Unit,
    onStartAnother: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visibility = IdeaVisibilityOption.fromValue(innovation.visibility)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("submit_idea_success_card")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(PurpleGlow, CobaltBlue)
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.submit_idea_success_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = innovation.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = innovation.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = visibility.badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (visibility == IdeaVisibilityOption.PUBLIC) R.string.submit_idea_success_public
                        else R.string.submit_idea_success_protected
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onViewInDashboard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("submit_idea_success_dashboard")
                ) {
                    Text(
                        text = stringResource(R.string.submit_idea_success_view_dashboard),
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = onInspectSubmitted,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("submit_idea_success_inspect")
                ) {
                    Text(stringResource(R.string.submit_idea_success_inspect))
                }
                TextButton(
                    onClick = onStartAnother,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("submit_idea_success_another")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lightbulb,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.submit_idea_success_another))
                }
            }
        }
    }
}

@Composable
private fun errorText(error: IdeaSubmissionFieldError): String = when (error) {
    IdeaSubmissionFieldError.TITLE_REQUIRED -> stringResource(R.string.submit_idea_err_title_required)
    IdeaSubmissionFieldError.TITLE_TOO_SHORT -> stringResource(R.string.submit_idea_err_title_short)
    IdeaSubmissionFieldError.TITLE_TOO_LONG -> stringResource(R.string.submit_idea_err_title_long)
    IdeaSubmissionFieldError.CATEGORY_REQUIRED -> stringResource(R.string.submit_idea_err_category)
    IdeaSubmissionFieldError.SHORT_DESC_REQUIRED -> stringResource(R.string.submit_idea_err_short_required)
    IdeaSubmissionFieldError.SHORT_DESC_TOO_SHORT -> stringResource(R.string.submit_idea_err_short_too_short)
    IdeaSubmissionFieldError.SHORT_DESC_TOO_LONG -> stringResource(R.string.submit_idea_err_short_too_long)
    IdeaSubmissionFieldError.PROBLEM_REQUIRED -> stringResource(R.string.submit_idea_err_problem_required)
    IdeaSubmissionFieldError.PROBLEM_TOO_SHORT -> stringResource(R.string.submit_idea_err_problem_short)
    IdeaSubmissionFieldError.SOLUTION_REQUIRED -> stringResource(R.string.submit_idea_err_solution_required)
    IdeaSubmissionFieldError.SOLUTION_TOO_SHORT -> stringResource(R.string.submit_idea_err_solution_short)
    IdeaSubmissionFieldError.FUNDING_GOAL_INVALID -> stringResource(R.string.submit_idea_err_funding_goal)
    IdeaSubmissionFieldError.VALUATION_INVALID -> stringResource(R.string.submit_idea_err_valuation)
    IdeaSubmissionFieldError.IMAGE_URL_INVALID -> stringResource(R.string.submit_idea_err_image_url)
    IdeaSubmissionFieldError.OWNERSHIP_NOT_CONFIRMED -> stringResource(R.string.submit_idea_err_ownership)
}
