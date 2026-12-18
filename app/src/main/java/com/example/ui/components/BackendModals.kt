package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.BackendInnovation
import com.example.data.model.DigitalNdaRecord
import com.example.data.model.ExactCategories
import com.example.data.model.PitchDeckResult
import com.example.data.model.UiState
import com.example.ui.theme.EmeraldSuccess
import com.example.util.LocalHapticFeedbackManager
import kotlinx.coroutines.delay

internal data class CollaborationProposalDraftState(
    var selectedType: String = ExactCategories.proposalTypes.first(),
    var amount: String = "",
    var message: String = "",
    var contactInfo: String = ""
)

internal object CollaborationProposalDraftStore {
    private val drafts = mutableMapOf<String, CollaborationProposalDraftState>()

    fun getOrCreate(key: String): CollaborationProposalDraftState {
        return drafts.getOrPut(key) { CollaborationProposalDraftState() }
    }

    fun clear(key: String) {
        drafts.remove(key)
    }

    fun clearAll() {
        drafts.clear()
    }
}

fun clearCollaborationProposalDraft(innovationId: String) {
    CollaborationProposalDraftStore.clear(innovationId)
}

internal data class ProposalValidationResult(
    val typeError: String? = null,
    val amountError: String? = null,
    val messageError: String? = null,
    val contactError: String? = null
) {
    val isValid: Boolean
        get() = typeError == null && amountError == null && messageError == null && contactError == null
}

internal fun validateCollaborationProposalInput(
    selectedType: String,
    amount: String,
    message: String,
    contactInfo: String
): ProposalValidationResult {
    val cleanType = selectedType.trim()
    val cleanAmount = amount.trim()
    val cleanMessage = message.trim()
    val cleanContact = contactInfo.trim()

    val typeError = if (cleanType.isBlank()) "Please select a proposal type." else null
    val amountError = when {
        cleanAmount.isBlank() -> null
        !cleanAmount.any { it.isLetterOrDigit() } -> "Enter a valid amount or terms (e.g. $50,000 or 10% Equity)."
        cleanAmount.length > 120 -> "Amount / terms must be 120 characters or fewer."
        else -> null
    }
    val messageError = when {
        cleanMessage.isBlank() -> "Proposal message is required."
        cleanMessage.length < 5 -> "Please enter at least 5 characters describing your proposal."
        cleanMessage.length > 2500 -> "Proposal message must be 2,500 characters or fewer."
        else -> null
    }
    val contactError = when {
        cleanContact.isBlank() -> null
        cleanContact.length < 4 -> "Please enter a valid email, LinkedIn URL, or phone number (or leave blank)."
        cleanContact.length > 200 -> "Contact info must be 200 characters or fewer."
        else -> null
    }

    return ProposalValidationResult(
        typeError = typeError,
        amountError = amountError,
        messageError = messageError,
        contactError = contactError
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollaborationProposalModal(
    innovationId: String = "",
    innovationTitle: String,
    isBusy: Boolean,
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    onSubmit: (type: String, amount: String, message: String, contactInfo: String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedbackManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val draftKey = remember(innovationId, innovationTitle) {
        innovationId.ifBlank { innovationTitle }
    }
    val persisted = remember(draftKey) { CollaborationProposalDraftStore.getOrCreate(draftKey) }
    val scrollState = rememberScrollState()

    var expanded by remember { mutableStateOf(false) }
    var selectedType by rememberSaveable(draftKey) { mutableStateOf(persisted.selectedType) }
    var amount by rememberSaveable(draftKey) { mutableStateOf(persisted.amount) }
    var message by rememberSaveable(draftKey) { mutableStateOf(persisted.message) }
    var contactInfo by rememberSaveable(draftKey) { mutableStateOf(persisted.contactInfo) }
    var showValidationErrors by rememberSaveable(draftKey) { mutableStateOf(false) }

    fun syncDraft() {
        persisted.selectedType = selectedType
        persisted.amount = amount
        persisted.message = message
        persisted.contactInfo = contactInfo
    }

    DisposableEffect(draftKey) {
        onDispose { syncDraft() }
    }

    val validation = remember(selectedType, amount, message, contactInfo) {
        validateCollaborationProposalInput(selectedType, amount, message, contactInfo)
    }

    val hasDraftContent = selectedType != ExactCategories.proposalTypes.first() ||
        amount.isNotBlank() ||
        message.isNotBlank() ||
        contactInfo.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = {
            if (!isBusy) {
                syncDraft()
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Handshake, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Collaboration Proposal", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = innovationTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (hasDraftContent && !isBusy) {
                    TextButton(
                        onClick = {
                            haptics.tap()
                            selectedType = ExactCategories.proposalTypes.first()
                            amount = ""
                            message = ""
                            contactInfo = ""
                            showValidationErrors = false
                            onClearError()
                            syncDraft()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("proposal_reset_button")
                    ) {
                        Text("Reset")
                    }
                }
                IconButton(
                    onClick = {
                        if (!isBusy) {
                            haptics.tap()
                            syncDraft()
                            onDismiss()
                        }
                    },
                    enabled = !isBusy
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close proposal modal")
                }
            }

            ExposedDropdownMenuBox(
                expanded = expanded && !isBusy,
                onExpandedChange = {
                    if (!isBusy) {
                        haptics.tap()
                        expanded = !expanded
                    }
                }
            ) {
                OutlinedTextField(
                    value = selectedType,
                    onValueChange = {},
                    readOnly = true,
                    enabled = !isBusy,
                    isError = showValidationErrors && validation.typeError != null,
                    label = { Text("Proposal Type *") },
                    supportingText = if (showValidationErrors && validation.typeError != null) {
                        { Text(validation.typeError) }
                    } else null,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("proposal_type_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = expanded && !isBusy,
                    onDismissRequest = { expanded = false }
                ) {
                    ExactCategories.proposalTypes.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                haptics.tap()
                                selectedType = option
                                persisted.selectedType = option
                                expanded = false
                                onClearError()
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it
                    persisted.amount = it
                    onClearError()
                },
                enabled = !isBusy,
                isError = showValidationErrors && validation.amountError != null,
                label = { Text("Amount ($)") },
                placeholder = { Text("e.g. $50,000 or 12% Equity") },
                supportingText = if (showValidationErrors && validation.amountError != null) {
                    { Text(validation.amountError) }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth().testTag("proposal_amount_input")
            )

            val showMessageError = (showValidationErrors && validation.messageError != null) ||
                (message.isNotEmpty() && message.trim().length < 5)
            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it
                    persisted.message = it
                    onClearError()
                },
                enabled = !isBusy,
                isError = showMessageError,
                label = { Text("Proposal Message *") },
                placeholder = { Text("Share your thesis, relevant engineering capabilities, or strategic value...") },
                supportingText = when {
                    showValidationErrors && validation.messageError != null -> {
                        { Text(validation.messageError) }
                    }
                    message.isNotEmpty() && message.trim().length < 5 -> {
                        { Text("Please enter at least 5 characters.") }
                    }
                    else -> null
                },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("proposal_message_input")
            )

            OutlinedTextField(
                value = contactInfo,
                onValueChange = {
                    contactInfo = it
                    persisted.contactInfo = it
                    onClearError()
                },
                enabled = !isBusy,
                isError = showValidationErrors && validation.contactError != null,
                label = { Text("Contact Info (Email / LinkedIn / Phone)") },
                supportingText = if (showValidationErrors && validation.contactError != null) {
                    { Text(validation.contactError) }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done
                ),
                modifier = Modifier.fillMaxWidth().testTag("proposal_contact_input")
            )

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("proposal_error_banner")
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    if (isBusy) return@Button
                    onClearError()
                    if (!validation.isValid) {
                        showValidationErrors = true
                        haptics.reject()
                        return@Button
                    }
                    showValidationErrors = false
                    syncDraft()
                    haptics.success()
                    onSubmit(selectedType.trim(), amount.trim(), message.trim(), contactInfo.trim())
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("proposal_submit_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Submitting...")
                } else {
                    Text("Submit Proposal")
                }
            }
        }
    }
}

internal data class MutualNdaDraftState(
    var signerName: String = "",
    var signerOrg: String = "",
    var agreed: Boolean = false
)

internal object MutualNdaDraftStore {
    private val drafts = mutableMapOf<String, MutualNdaDraftState>()

    fun getOrCreate(key: String, defaultSignerName: String): MutualNdaDraftState {
        return drafts.getOrPut(key) { MutualNdaDraftState(signerName = defaultSignerName) }
    }

    fun clear(key: String) {
        drafts.remove(key)
    }

    fun clearAll() {
        drafts.clear()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MutualNdaModal(
    innovation: BackendInnovation,
    defaultSignerName: String,
    existingRecord: DigitalNdaRecord?,
    onSign: (signerName: String, signerOrg: String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedbackManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val draftKey = remember(innovation.id) { innovation.id }
    val persisted = remember(draftKey) {
        MutualNdaDraftStore.getOrCreate(draftKey, defaultSignerName)
    }
    var signerName by rememberSaveable(draftKey) { mutableStateOf(persisted.signerName) }
    var signerOrg by rememberSaveable(draftKey) { mutableStateOf(persisted.signerOrg) }
    var agreed by rememberSaveable(draftKey) { mutableStateOf(persisted.agreed) }

    fun syncNdaDraft() {
        persisted.signerName = signerName
        persisted.signerOrg = signerOrg
        persisted.agreed = agreed
    }

    DisposableEffect(draftKey) {
        onDispose { syncNdaDraft() }
    }

    ModalBottomSheet(
        onDismissRequest = {
            syncNdaDraft()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("Sign Digital Mutual NDA", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Zero-knowledge encrypted deal room",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close NDA modal")
                }
            }

            if (existingRecord != null) {
                Surface(
                    color = EmeraldSuccess.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                            Text(
                                "Mutual NDA Executed & Verified",
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldSuccess
                            )
                        }
                        Text("Signer: ${existingRecord.signerName} (${existingRecord.signerOrg.ifBlank { "Independent" }})", style = MaterialTheme.typography.bodySmall)
                        Text("Signature ID: ${existingRecord.signatureHash}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("Timestamp: ${existingRecord.signedAt}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Done")
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "MUTUAL NON-DISCLOSURE AGREEMENT (IDEA2IMPACT)\n\n" +
                            "1. Both parties agree to protect all CAD blueprints, source repositories, patent claims, and financial projections related to \"${innovation.title}\".\n" +
                            "2. Confidential disclosures shall be evaluated strictly for investment, licensing, or co-building discussions.\n" +
                            "3. Cryptographic signature confirmation is timestamped and bound to this deal room session.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                OutlinedTextField(
                    value = signerName,
                    onValueChange = {
                        signerName = it
                        persisted.signerName = it
                    },
                    label = { Text("Authorized Signer Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("nda_signer_name_input")
                )
                OutlinedTextField(
                    value = signerOrg,
                    onValueChange = {
                        signerOrg = it
                        persisted.signerOrg = it
                    },
                    label = { Text("Organization / Venture Fund (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = agreed,
                        onCheckedChange = {
                            haptics.toggle(it)
                            agreed = it
                            persisted.agreed = it
                        },
                        modifier = Modifier.testTag("nda_agree_checkbox")
                    )
                    Text(
                        "I legally accept the Mutual Non-Disclosure Agreement terms.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                Button(
                    onClick = {
                        haptics.success()
                        MutualNdaDraftStore.clear(draftKey)
                        onSign(signerName, signerOrg)
                    },
                    enabled = agreed && signerName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("nda_confirm_button")
                ) {
                    Text("Confirm Digital Signature")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PitchDeckModal(
    state: UiState<PitchDeckResult>,
    progressMessage: String = "Generating 5-slide executive investor summary...",
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptics = LocalHapticFeedbackManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var elapsedSeconds by remember(state) { mutableIntStateOf(0) }

    LaunchedEffect(state) {
        if (state is UiState.Loading) {
            elapsedSeconds = 0
            while (true) {
                delay(1000L)
                elapsedSeconds += 1
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("5-Slide AI Investor Pitch Deck", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close pitch deck modal")
                }
            }

            when (state) {
                UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp)
                            .testTag("pitch_deck_loading_container"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = progressMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = when {
                                    elapsedSeconds >= 25 ->
                                        "Still finalizing your 5 slides (${elapsedSeconds}s) — longer investor decks can take up to a minute."
                                    elapsedSeconds >= 8 ->
                                        "Still working (${elapsedSeconds}s) — generating all 5 slides with live backup protection."
                                    elapsedSeconds > 0 ->
                                        "Synthesizing slides (${elapsedSeconds}s)..."
                                    else ->
                                        "Building Problem, Architecture, Market, IP Moat & Roadmap..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                is UiState.Error -> {
                    var retryTapped by remember(state) { mutableStateOf(false) }
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("pitch_deck_error_banner")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Button(
                                onClick = {
                                    if (retryTapped) return@Button
                                    retryTapped = true
                                    haptics.tap()
                                    onRetry()
                                },
                                enabled = !retryTapped,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("pitch_deck_retry_button")
                            ) { Text(if (retryTapped) "Retrying..." else "Retry") }
                        }
                    }
                }
                is UiState.Success -> {
                    Text(
                        text = state.data.innovationTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    state.data.slides.forEach { slide ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "SLIDE 0${slide.slideNumber} · ${slide.subtitle.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(slide.title, style = MaterialTheme.typography.titleSmall)
                                slide.bullets.forEach { bullet ->
                                    Text(
                                        text = "• $bullet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
