package com.example.data.model

import kotlinx.serialization.Serializable

enum class IdeaVisibilityOption(
    val firestoreValue: String,
    val title: String,
    val badgeLabel: String,
    val summary: String,
    val securityNote: String
) {
    PUBLIC(
        firestoreValue = "PUBLIC",
        title = "Public Preview",
        badgeLabel = "Public Preview",
        summary = "Visible in Marketplace discovery and Innovation Explorer so investors, companies, and builders can find your idea.",
        securityNote = "Protected confidential notes and NDA attachments stay gated behind deal-room approvals."
    ),
    RESTRICTED(
        firestoreValue = "RESTRICTED",
        title = "Restricted",
        badgeLabel = "Restricted",
        summary = "Hidden from open public marketplace feeds. Only you and collaborators you explicitly approve can view protected details.",
        securityNote = "Enforced on the backend: unapproved users cannot read restricted innovation records."
    ),
    PRIVATE(
        firestoreValue = "PRIVATE",
        title = "Private",
        badgeLabel = "Private",
        summary = "Only you can see this innovation inside your Creator Dashboard while you refine IP, prototypes, or team plans.",
        securityNote = "Enforced by Firestore security rules so no other user can read or list private submissions."
    );

    companion object {
        fun fromValue(raw: String?): IdeaVisibilityOption {
            return entries.firstOrNull {
                it.firestoreValue.equals(raw?.trim(), ignoreCase = true)
            } ?: PUBLIC
        }
    }
}

enum class IdeaSubmissionStep(
    val index: Int,
    val shortTitle: String,
    val fullTitle: String,
    val subtitle: String
) {
    BASIC_IDEA(
        index = 0,
        shortTitle = "Basic Idea",
        fullTitle = "Step 1 — Basic Idea",
        subtitle = "Give your innovation a clear name, category, and the core problem you are solving."
    ),
    INNOVATION_DETAILS(
        index = 1,
        shortTitle = "Details",
        fullTitle = "Step 2 — Innovation Details",
        subtitle = "Explain how your solution works and who benefits most."
    ),
    OPPORTUNITY(
        index = 2,
        shortTitle = "Opportunity",
        fullTitle = "Step 3 — Opportunity",
        subtitle = "Share market fit, applications, stage, or collaborator needs (optional fields can be skipped)."
    ),
    PROTECTION_VISIBILITY(
        index = 3,
        shortTitle = "Visibility",
        fullTitle = "Step 4 — Protection & Visibility",
        subtitle = "Choose who can discover your innovation and confirm creator sharing rights."
    ),
    REVIEW_SUBMIT(
        index = 4,
        shortTitle = "Review",
        fullTitle = "Step 5 — Review & Submit",
        subtitle = "Double-check your submission or save a draft before publishing."
    );

    companion object {
        fun fromIndex(index: Int): IdeaSubmissionStep {
            return entries.firstOrNull { it.index == index } ?: BASIC_IDEA
        }
    }
}

@Serializable
data class IdeaSubmissionDraft(
    val title: String = "",
    val category: String = "Ideas",
    val shortDescription: String = "",
    val problemSolved: String = "",
    val solutionDescription: String = "",
    val innovationDetails: String = "",
    val targetUsers: String = "",
    val supportingInfo: String = "",
    val imageUrl: String = "",
    val marketUseCase: String = "",
    val potentialApplications: String = "",
    val collaborationRequirements: String = "",
    val stageIndex: Int = 0,
    val openToLicensing: Boolean = true,
    val seekingFunding: Boolean = true,
    val fundingGoalText: String = "",
    val valuationText: String = "",
    val visibility: String = IdeaVisibilityOption.PUBLIC.firestoreValue,
    val ownershipConfirmed: Boolean = false,
    val currentStepIndex: Int = 0,
    val updatedAtMs: Long = 0L
) {
    fun hasMeaningfulContent(): Boolean {
        return title.isNotBlank() ||
            shortDescription.isNotBlank() ||
            problemSolved.isNotBlank() ||
            solutionDescription.isNotBlank() ||
            innovationDetails.isNotBlank() ||
            targetUsers.isNotBlank() ||
            supportingInfo.isNotBlank() ||
            marketUseCase.isNotBlank() ||
            potentialApplications.isNotBlank() ||
            collaborationRequirements.isNotBlank() ||
            imageUrl.isNotBlank()
    }

    fun parsedFundingGoal(): Double {
        val cleaned = fundingGoalText.replace(",", "").replace("$", "").trim()
        return cleaned.toDoubleOrNull()?.coerceIn(0.0, 100_000_000.0) ?: 0.0
    }

    fun parsedValuation(): Double? {
        val cleaned = valuationText.replace(",", "").replace("$", "").trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()?.coerceIn(0.0, 10_000_000_000.0)
    }

    fun composeFullDescription(): String {
        val parts = buildList {
            shortDescription.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
            problemSolved.trim().takeIf { it.isNotEmpty() }?.let { add("Problem: $it") }
            solutionDescription.trim().takeIf { it.isNotEmpty() }?.let { add("Solution: $it") }
            innovationDetails.trim().takeIf { it.isNotEmpty() }?.let { add("Details: $it") }
            targetUsers.trim().takeIf { it.isNotEmpty() }?.let { add("Target Users: $it") }
            marketUseCase.trim().takeIf { it.isNotEmpty() }?.let { add("Market & Use Case: $it") }
            potentialApplications.trim().takeIf { it.isNotEmpty() }?.let { add("Applications: $it") }
            collaborationRequirements.trim().takeIf { it.isNotEmpty() }?.let { add("Collaboration Needed: $it") }
        }
        return parts.joinToString("\n\n").take(10_000)
    }
}

enum class IdeaSubmissionFieldError {
    TITLE_REQUIRED,
    TITLE_TOO_SHORT,
    TITLE_TOO_LONG,
    CATEGORY_REQUIRED,
    SHORT_DESC_REQUIRED,
    SHORT_DESC_TOO_SHORT,
    SHORT_DESC_TOO_LONG,
    PROBLEM_REQUIRED,
    PROBLEM_TOO_SHORT,
    SOLUTION_REQUIRED,
    SOLUTION_TOO_SHORT,
    FUNDING_GOAL_INVALID,
    VALUATION_INVALID,
    IMAGE_URL_INVALID,
    OWNERSHIP_NOT_CONFIRMED
}

data class IdeaSubmissionValidationResult(
    val stepIndex: Int,
    val titleError: IdeaSubmissionFieldError? = null,
    val categoryError: IdeaSubmissionFieldError? = null,
    val shortDescriptionError: IdeaSubmissionFieldError? = null,
    val problemError: IdeaSubmissionFieldError? = null,
    val solutionError: IdeaSubmissionFieldError? = null,
    val fundingGoalError: IdeaSubmissionFieldError? = null,
    val valuationError: IdeaSubmissionFieldError? = null,
    val imageUrlError: IdeaSubmissionFieldError? = null,
    val ownershipError: IdeaSubmissionFieldError? = null
) {
    val isValid: Boolean
        get() = titleError == null &&
            categoryError == null &&
            shortDescriptionError == null &&
            problemError == null &&
            solutionError == null &&
            fundingGoalError == null &&
            valuationError == null &&
            imageUrlError == null &&
            ownershipError == null

    fun firstInvalidStepIndex(): Int? = when {
        titleError != null || categoryError != null || shortDescriptionError != null || problemError != null ->
            IdeaSubmissionStep.BASIC_IDEA.index
        solutionError != null || imageUrlError != null ->
            IdeaSubmissionStep.INNOVATION_DETAILS.index
        fundingGoalError != null || valuationError != null ->
            IdeaSubmissionStep.OPPORTUNITY.index
        ownershipError != null ->
            IdeaSubmissionStep.PROTECTION_VISIBILITY.index
        else -> null
    }
}

fun validateIdeaSubmissionStep(
    step: IdeaSubmissionStep,
    draft: IdeaSubmissionDraft
): IdeaSubmissionValidationResult {
    return when (step) {
        IdeaSubmissionStep.BASIC_IDEA -> {
            val cleanTitle = draft.title.trim()
            val titleErr = when {
                cleanTitle.isEmpty() -> IdeaSubmissionFieldError.TITLE_REQUIRED
                cleanTitle.length < 3 -> IdeaSubmissionFieldError.TITLE_TOO_SHORT
                cleanTitle.length > 140 -> IdeaSubmissionFieldError.TITLE_TOO_LONG
                else -> null
            }
            val catErr = if (draft.category.trim().length < 2) {
                IdeaSubmissionFieldError.CATEGORY_REQUIRED
            } else null

            val cleanShort = draft.shortDescription.trim()
            val shortErr = when {
                cleanShort.isEmpty() -> IdeaSubmissionFieldError.SHORT_DESC_REQUIRED
                cleanShort.length < 10 -> IdeaSubmissionFieldError.SHORT_DESC_TOO_SHORT
                cleanShort.length > 500 -> IdeaSubmissionFieldError.SHORT_DESC_TOO_LONG
                else -> null
            }

            val cleanProblem = draft.problemSolved.trim()
            val problemErr = when {
                cleanProblem.isEmpty() -> IdeaSubmissionFieldError.PROBLEM_REQUIRED
                cleanProblem.length < 10 -> IdeaSubmissionFieldError.PROBLEM_TOO_SHORT
                else -> null
            }

            IdeaSubmissionValidationResult(
                stepIndex = step.index,
                titleError = titleErr,
                categoryError = catErr,
                shortDescriptionError = shortErr,
                problemError = problemErr
            )
        }

        IdeaSubmissionStep.INNOVATION_DETAILS -> {
            val cleanSolution = draft.solutionDescription.trim()
            val solutionErr = when {
                cleanSolution.isEmpty() -> IdeaSubmissionFieldError.SOLUTION_REQUIRED
                cleanSolution.length < 10 -> IdeaSubmissionFieldError.SOLUTION_TOO_SHORT
                else -> null
            }
            val rawUrl = draft.imageUrl.trim()
            val urlErr = if (
                rawUrl.isNotEmpty() &&
                !rawUrl.startsWith("https://", ignoreCase = true) &&
                !rawUrl.startsWith("http://", ignoreCase = true)
            ) {
                IdeaSubmissionFieldError.IMAGE_URL_INVALID
            } else null

            IdeaSubmissionValidationResult(
                stepIndex = step.index,
                solutionError = solutionErr,
                imageUrlError = urlErr
            )
        }

        IdeaSubmissionStep.OPPORTUNITY -> {
            val rawGoal = draft.fundingGoalText.replace(",", "").replace("$", "").trim()
            val goalErr = if (rawGoal.isNotEmpty()) {
                val parsed = rawGoal.toDoubleOrNull()
                if (parsed == null || parsed < 0.0 || parsed > 100_000_000.0) {
                    IdeaSubmissionFieldError.FUNDING_GOAL_INVALID
                } else null
            } else null

            val rawValuation = draft.valuationText.replace(",", "").replace("$", "").trim()
            val valuationErr = if (rawValuation.isNotEmpty()) {
                val parsed = rawValuation.toDoubleOrNull()
                if (parsed == null || parsed < 0.0 || parsed > 10_000_000_000.0) {
                    IdeaSubmissionFieldError.VALUATION_INVALID
                } else null
            } else null

            IdeaSubmissionValidationResult(
                stepIndex = step.index,
                fundingGoalError = goalErr,
                valuationError = valuationErr
            )
        }

        IdeaSubmissionStep.PROTECTION_VISIBILITY -> {
            val ownershipErr = if (!draft.ownershipConfirmed) {
                IdeaSubmissionFieldError.OWNERSHIP_NOT_CONFIRMED
            } else null
            IdeaSubmissionValidationResult(
                stepIndex = step.index,
                ownershipError = ownershipErr
            )
        }

        IdeaSubmissionStep.REVIEW_SUBMIT -> validateFullIdeaSubmission(draft)
    }
}

fun validateFullIdeaSubmission(draft: IdeaSubmissionDraft): IdeaSubmissionValidationResult {
    val s1 = validateIdeaSubmissionStep(IdeaSubmissionStep.BASIC_IDEA, draft)
    val s2 = validateIdeaSubmissionStep(IdeaSubmissionStep.INNOVATION_DETAILS, draft)
    val s3 = validateIdeaSubmissionStep(IdeaSubmissionStep.OPPORTUNITY, draft)
    val s4 = validateIdeaSubmissionStep(IdeaSubmissionStep.PROTECTION_VISIBILITY, draft)
    return IdeaSubmissionValidationResult(
        stepIndex = IdeaSubmissionStep.REVIEW_SUBMIT.index,
        titleError = s1.titleError,
        categoryError = s1.categoryError,
        shortDescriptionError = s1.shortDescriptionError,
        problemError = s1.problemError,
        solutionError = s2.solutionError,
        imageUrlError = s2.imageUrlError,
        fundingGoalError = s3.fundingGoalError,
        valuationError = s3.valuationError,
        ownershipError = s4.ownershipError
    )
}
