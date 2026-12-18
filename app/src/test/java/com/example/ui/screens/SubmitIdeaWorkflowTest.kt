package com.example.ui.screens

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.model.IdeaSubmissionDraft
import com.example.data.model.IdeaSubmissionFieldError
import com.example.data.model.IdeaSubmissionStep
import com.example.data.model.IdeaVisibilityOption
import com.example.data.model.Innovation
import com.example.data.model.validateFullIdeaSubmission
import com.example.data.model.validateIdeaSubmissionStep
import com.example.data.preferences.IdeaSubmissionDraftStore
import com.example.data.preferences.ThemePreferences
import com.example.data.preferences.TokenManager
import com.example.data.repository.BackendRepository
import com.example.ui.viewmodel.AppViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SubmitIdeaWorkflowTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("com.example.test")
                    .setProjectId("demo-idea2impact-test")
                    .setApiKey("test-api-key")
                    .build()
            )
        }
    }

    @After
    fun tearDown() {
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun validBaseDraft(): IdeaSubmissionDraft = IdeaSubmissionDraft(
        title = "Solar Micro-Desalination Pod",
        category = "Green Tech",
        shortDescription = "Portable solar-powered membrane pod producing drinking water off-grid.",
        problemSolved = "Coastal micro-communities lack reliable freshwater during grid outages.",
        solutionDescription = "Uses modular PV thermal collectors paired with low-pressure reverse osmosis.",
        stageIndex = 1,
        openToLicensing = true,
        seekingFunding = true,
        visibility = IdeaVisibilityOption.RESTRICTED.firestoreValue,
        ownershipConfirmed = true
    )

    @Test
    fun validateSteps_requiresMandatoryFieldsWhileAllowingOptionalFieldsToBeSkipped() {
        val emptyStep1 = validateIdeaSubmissionStep(
            IdeaSubmissionStep.BASIC_IDEA,
            IdeaSubmissionDraft()
        )
        assertFalse(emptyStep1.isValid)
        assertEquals(IdeaSubmissionFieldError.TITLE_REQUIRED, emptyStep1.titleError)
        assertEquals(IdeaSubmissionFieldError.SHORT_DESC_REQUIRED, emptyStep1.shortDescriptionError)
        assertEquals(IdeaSubmissionFieldError.PROBLEM_REQUIRED, emptyStep1.problemError)

        val draft = validBaseDraft()
        assertTrue(validateIdeaSubmissionStep(IdeaSubmissionStep.BASIC_IDEA, draft).isValid)

        // Optional fields blank on Step 2 and Step 3 must still pass validation
        assertTrue(validateIdeaSubmissionStep(IdeaSubmissionStep.INNOVATION_DETAILS, draft).isValid)
        assertTrue(validateIdeaSubmissionStep(IdeaSubmissionStep.OPPORTUNITY, draft).isValid)

        // Invalid optional fields should be caught cleanly
        val badUrl = validateIdeaSubmissionStep(
            IdeaSubmissionStep.INNOVATION_DETAILS,
            draft.copy(imageUrl = "ftp://invalid.example.com/pic.png")
        )
        assertFalse(badUrl.isValid)
        assertEquals(IdeaSubmissionFieldError.IMAGE_URL_INVALID, badUrl.imageUrlError)

        val badGoal = validateIdeaSubmissionStep(
            IdeaSubmissionStep.OPPORTUNITY,
            draft.copy(fundingGoalText = "not-a-number")
        )
        assertFalse(badGoal.isValid)
        assertEquals(IdeaSubmissionFieldError.FUNDING_GOAL_INVALID, badGoal.fundingGoalError)

        val validGoal = validateIdeaSubmissionStep(
            IdeaSubmissionStep.OPPORTUNITY,
            draft.copy(fundingGoalText = "$75,000", valuationText = "650000")
        )
        assertTrue(validGoal.isValid)

        // Step 4 requires creator declaration confirmation
        val unconfirmedStep4 = validateIdeaSubmissionStep(
            IdeaSubmissionStep.PROTECTION_VISIBILITY,
            draft.copy(ownershipConfirmed = false)
        )
        assertFalse(unconfirmedStep4.isValid)
        assertEquals(IdeaSubmissionFieldError.OWNERSHIP_NOT_CONFIRMED, unconfirmedStep4.ownershipError)

        val fullInvalid = validateFullIdeaSubmission(draft.copy(solutionDescription = ""))
        assertFalse(fullInvalid.isValid)
        assertEquals(IdeaSubmissionStep.INNOVATION_DETAILS.index, fullInvalid.firstInvalidStepIndex())

        assertTrue(validateFullIdeaSubmission(draft).isValid)
    }

    @Test
    fun draftStore_persistsIsolatesAndClearsDraftPerUser() = runBlocking(Dispatchers.IO) {
        val store = IdeaSubmissionDraftStore(context)
        val draft = validBaseDraft().copy(
            marketUseCase = "Island emergency relief NGOs",
            currentStepIndex = 3
        )

        store.saveDraft("user_creator_1", draft)
        val loaded = store.loadDraft("user_creator_1")
        assertNotNull(loaded)
        assertEquals("Solar Micro-Desalination Pod", loaded?.title)
        assertEquals(3, loaded?.currentStepIndex)
        assertEquals("RESTRICTED", loaded?.visibility)
        assertEquals("Island emergency relief NGOs", loaded?.marketUseCase)

        // Different user must not see user_creator_1's draft
        assertNull(store.loadDraft("user_creator_2"))

        store.clearDraft("user_creator_1")
        assertNull(store.loadDraft("user_creator_1"))
    }

    @Test
    fun innovationModel_preservesRestrictedVisibilityAndStructuredFieldsAcrossMaps() {
        val innovation = Innovation(
            id = "idea_123",
            creatorId = "uid_creator",
            authorName = "Maya Lin",
            title = "Graphene Heat Spreader",
            description = "Compact passive cooling laminate.",
            shortDescription = "Passive graphene cooling film for compact robotics.",
            problemStatement = "Mobile robotics suffer thermal throttling in sealed enclosures.",
            solutionDescription = "Anisotropic graphene-copper laminate dissipates 2x heat.",
            innovationDetails = "120-micron adhesive roll format.",
            targetUsers = "Drone and wearable OEMs",
            supportingInfo = "Lab bench test datasheet v2",
            marketUseCase = "Autonomous inspection drones",
            potentialApplications = "AR headsets, medical probes",
            collaborationRequirements = "Thermal simulation engineer",
            category = "Inventions",
            price = 85_000.0,
            valuation = 900_000.0,
            visibility = "RESTRICTED",
            licensing = true,
            funding = true,
            ownershipConfirmed = true,
            stageIndex = 1L
        )

        val createMap = innovation.toCreateMap()
        assertEquals("RESTRICTED", createMap["visibility"])
        assertEquals("Passive graphene cooling film for compact robotics.", createMap["shortDescription"])
        assertEquals("Autonomous inspection drones", createMap["marketUseCase"])
        assertEquals(900_000.0, createMap["valuation"])

        val backendItem = innovation.toBackendInnovation()
        assertEquals("RESTRICTED", backendItem.visibility)
        assertEquals("Prototype", backendItem.stage)
        assertEquals(85_000.0, backendItem.fundingGoal, 0.01)
        assertEquals(900_000.0, backendItem.valuation, 0.01)
        assertEquals("Mobile robotics suffer thermal throttling in sealed enclosures.", backendItem.problemStatement)
        assertEquals("Thermal simulation engineer", backendItem.collaborationRequirements)
        assertTrue(backendItem.ndaRequired)
    }

    @Test
    fun appViewModel_unauthenticatedSubmitIdeaRedirectsToAuthModalAndClearsOnDismiss() {
        val tokenManager = TokenManager(context).apply { clearToken() }
        val themePreferences = ThemePreferences(context)
        val repository = BackendRepository(tokenManager = tokenManager)
        val draftStore = IdeaSubmissionDraftStore(context)

        val vm = AppViewModel(
            repository = repository,
            tokenManager = tokenManager,
            themePreferences = themePreferences,
            appContext = null,
            ideaDraftStore = draftStore
        )

        var immediateNavTriggered = false
        vm.requestSubmitIdeaNavigation {
            immediateNavTriggered = true
        }

        assertFalse(immediateNavTriggered)
        assertTrue(vm.showAuthModal.value)
        assertTrue(vm.pendingSubmitIdeaAfterAuth.value)
        assertFalse(vm.authModalContextNote.value.isNullOrBlank())

        vm.dismissAuthModal()
        assertFalse(vm.showAuthModal.value)
        assertFalse(vm.pendingSubmitIdeaAfterAuth.value)
        assertNull(vm.authModalContextNote.value)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun stringResources_exposeExpectedUserFacingSubmitIdeaAndEmptyStateCopy() {
        assertEquals("+ Submit Your Idea", context.getString(R.string.submit_idea_cta_primary))
        assertEquals("+ Submit New Idea", context.getString(R.string.submit_idea_cta_dashboard))
        assertEquals("+ Submit Your First Idea", context.getString(R.string.submit_idea_cta_first))
        assertEquals("Have an idea? Bring it to life.", context.getString(R.string.home_creator_cta_title))
        assertEquals(
            "Share your innovation, discover opportunities and connect with companies, startups and builders.",
            context.getString(R.string.home_creator_cta_subtitle)
        )
        assertEquals("Your innovation journey starts here.", context.getString(R.string.dashboard_empty_title))
        assertEquals(
            "You haven’t submitted an idea yet. Share your first innovation and start connecting with opportunities.",
            context.getString(R.string.dashboard_empty_description)
        )
    }
}
