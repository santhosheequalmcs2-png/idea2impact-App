package com.example.ui.components

import com.example.data.model.BackendInnovation
import com.example.data.model.BackendTalent
import com.example.data.repository.SanaPromptEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Idea2ImpactImprovementsTest {

    @After
    fun tearDown() {
        CollaborationProposalDraftStore.clearAll()
        MutualNdaDraftStore.clearAll()
        PrivacyProposalDraftStore.clearAll()
    }

    @Test
    fun collaborationProposalDraftStore_preservesDraftAcrossReopenUntilCleared() {
        val draft = CollaborationProposalDraftStore.getOrCreate("seed_chromadesk")
        draft.selectedType = "Investment"
        draft.amount = "$75,000"
        draft.message = "Strong industrial design moat and clear B2B channel."
        draft.contactInfo = "founder@venture.io"

        val reopened = CollaborationProposalDraftStore.getOrCreate("seed_chromadesk")
        assertEquals("Investment", reopened.selectedType)
        assertEquals("$75,000", reopened.amount)
        assertEquals("Strong industrial design moat and clear B2B channel.", reopened.message)
        assertEquals("founder@venture.io", reopened.contactInfo)

        clearCollaborationProposalDraft("seed_chromadesk")
        val fresh = CollaborationProposalDraftStore.getOrCreate("seed_chromadesk")
        assertEquals("", fresh.amount)
        assertEquals("", fresh.message)
        assertEquals("", fresh.contactInfo)
    }

    @Test
    fun mutualNdaAndPrivacyProposalDraftStores_preserveAcrossReopenUntilCleared() {
        val nda = MutualNdaDraftStore.getOrCreate("seed_chromadesk", "Alex Founder")
        nda.signerOrg = "Vertex Seed Fund"
        nda.agreed = true

        val ndaReopened = MutualNdaDraftStore.getOrCreate("seed_chromadesk", "Other")
        assertEquals("Alex Founder", ndaReopened.signerName)
        assertEquals("Vertex Seed Fund", ndaReopened.signerOrg)
        assertTrue(ndaReopened.agreed)

        MutualNdaDraftStore.clear("seed_chromadesk")
        val ndaFresh = MutualNdaDraftStore.getOrCreate("seed_chromadesk", "Alex Founder")
        assertEquals("", ndaFresh.signerOrg)
        assertFalse(ndaFresh.agreed)

        val privacy = PrivacyProposalDraftStore.getOrCreate("privacy_u1_", null)
        privacy.message = "Interested in co-building hardware prototype."
        privacy.amount = "10% Equity"
        assertEquals("Interested in co-building hardware prototype.", PrivacyProposalDraftStore.getOrCreate("privacy_u1_", null).message)
        clearPrivacyProposalDraft(targetTalentId = "u1")
        assertEquals("", PrivacyProposalDraftStore.getOrCreate("privacy_u1_", null).message)
    }

    @Test
    fun validateCollaborationProposalInput_validatesRequiredAndOptionalFields() {
        val emptyMsg = validateCollaborationProposalInput("Investment", "", "", "")
        assertFalse(emptyMsg.isValid)
        assertNotNull(emptyMsg.messageError)

        val shortMsg = validateCollaborationProposalInput("Investment", "$50k", "Hi", "")
        assertFalse(shortMsg.isValid)
        assertNotNull(shortMsg.messageError)

        val badAmount = validateCollaborationProposalInput("Investment", "$$$", "Interested in leading your seed round.", "")
        assertFalse(badAmount.isValid)
        assertNotNull(badAmount.amountError)

        val badContact = validateCollaborationProposalInput("Investment", "$50k", "Interested in leading your seed round.", "a@")
        assertFalse(badContact.isValid)
        assertNotNull(badContact.contactError)

        val validNoOptional = validateCollaborationProposalInput("Co-Founder", "", "Let us build the hardware prototype together.", "")
        assertTrue(validNoOptional.isValid)
        assertNull(validNoOptional.messageError)
        assertNull(validNoOptional.amountError)
        assertNull(validNoOptional.contactError)
    }

    @Test
    fun pitchDeckStreamingProgressAndJsonParsing_handleFencesAndPartialProgress() {
        assertEquals(0, com.example.data.repository.detectPitchSlideProgressCount(""))
        assertEquals(
            2,
            com.example.data.repository.detectPitchSlideProgressCount(
                """{"slides":[{"slideNumber":1,"title":"Vision"},{"slideNumber":2,"title":"Tech"""
            )
        )

        val fencedJson = """
            ```json
            {
              "slides": [
                {"slideNumber": 1, "title": "01. Vision", "subtitle": "Modular Desk", "bullets": ["Snap-on power rails", "Zero cable clutter"]},
                {"slideNumber": 2, "title": "02. Architecture", "subtitle": "Magnetic Bus", "bullets": ["Safe 24V DC bus"]},
                {"slideNumber": 3, "title": "03. Market", "subtitle": "Remote Creators", "bullets": ["Growing prosumer desk demand"]},
                {"slideNumber": 4, "title": "04. IP Moat", "subtitle": "Connector Patent", "bullets": ["Proprietary magnetic latch"]},
                {"slideNumber": 5, "title": "05. Roadmap", "subtitle": "90-Day Plan", "bullets": ["Ship DVT units"]}
              ]
            }
            ```
        """.trimIndent()
        val parsed = com.example.data.repository.parsePitchDeckJson(fencedJson, "ChromaDesk")
        assertEquals("ChromaDesk", parsed.innovationTitle)
        assertEquals(5, parsed.slides.size)
        assertEquals("01. Vision", parsed.slides.first().title)
        assertEquals(2, parsed.slides.first().bullets.size)
    }

    @Test
    fun filterInvitableCollaborators_matchesNameRoleSkillsLocationAndHandlesEmptyState() {
        val talents = listOf(
            BackendTalent(
                id = "u1",
                name = "Ananya Verma",
                role = "Lead Hardware Engineer",
                roleCategory = "Builders",
                headline = "PCB & Magnetic Actuators Specialist",
                skills = listOf("CAD", "Embedded C", "Prototyping"),
                location = "Bengaluru",
                avatarUrl = null
            ),
            BackendTalent(
                id = "u2",
                name = "Rohan Mehta",
                role = "Seed Investor",
                roleCategory = "Investors",
                headline = "DeepTech & Climate Fund",
                skills = listOf("Unit Economics", "Go-To-Market"),
                location = "Mumbai",
                avatarUrl = null
            )
        )

        assertEquals(2, filterInvitableCollaborators(talents, "").size)
        assertEquals(listOf("u1"), filterInvitableCollaborators(talents, "ananya").map { it.id })
        assertEquals(listOf("u1"), filterInvitableCollaborators(talents, "embedded bengaluru").map { it.id })
        assertEquals(listOf("u2"), filterInvitableCollaborators(talents, "climate").map { it.id })
        assertTrue(filterInvitableCollaborators(talents, "quantum-space-xyz").isEmpty())
    }

    @Test
    fun sanaPromptEngine_comparesSimilarIdeasWithLinksAndMarksNoMatchAndEmptyCatalogClearly() {
        val chromaDesk = BackendInnovation(
            id = "seed_chromadesk",
            title = "ChromaDesk Modular Workstation",
            description = "Modular magnetic minimalist workstation desk with snap-on power rails for remote creators.",
            category = "Physical Products",
            stage = "Prototype",
            fundingGoal = 120000.0,
            valuation = 800000.0,
            imageUrl = null,
            authorId = "author_1",
            authorName = "Maya Lin",
            authorTitle = "Industrial Designer",
            authorAvatar = null,
            isVerifiedCreator = true,
            likeCount = 42,
            commentCount = 4,
            isLiked = false,
            isBookmarked = false,
            ndaRequired = true
        )
        val magneticHub = chromaDesk.copy(
            id = "seed_maghub",
            title = "MagRail Creator Desk Hub",
            description = "Snap-on magnetic desk power rail and organizer built for remote video creators."
        )
        val sampleCatalog = listOf(chromaDesk, magneticHub)

        val matchBundle = SanaPromptEngine.analyzeAndBuildContext(
            prompt = "Compare my idea: a modular magnetic desk with power rails for remote creators. Does this already exist?",
            activeInnovation = null,
            catalogContext = sampleCatalog
        )
        assertTrue(matchBundle.isIdeaEvaluation)
        assertTrue(matchBundle.referenceContextBlock.contains("<existing_platform_ideas>"))
        assertTrue(matchBundle.referenceContextBlock.contains("ChromaDesk Modular Workstation"))
        assertTrue(matchBundle.referenceContextBlock.contains("https://idea2impact-yges.vercel.app/innovations/seed_chromadesk"))

        // Focused innovation should compare against OTHER platform listings while excluding itself
        val focusedBundle = SanaPromptEngine.analyzeAndBuildContext(
            prompt = "Analyze this innovation and compare similar ideas",
            activeInnovation = chromaDesk,
            catalogContext = sampleCatalog
        )
        assertTrue(focusedBundle.referenceContextBlock.contains("<existing_platform_ideas>"))
        assertTrue(focusedBundle.referenceContextBlock.contains("MagRail Creator Desk Hub"))
        assertFalse(focusedBundle.referenceContextBlock.contains("https://idea2impact-yges.vercel.app/innovations/seed_chromadesk"))

        val noMatchBundle = SanaPromptEngine.analyzeAndBuildContext(
            prompt = "Evaluate my startup idea: an underwater kelp-farming insurance marketplace for Arctic fishermen.",
            activeInnovation = null,
            catalogContext = sampleCatalog
        )
        assertTrue(noMatchBundle.isIdeaEvaluation)
        assertTrue(noMatchBundle.referenceContextBlock.contains("NO_CLOSE_MATCH"))

        val emptyCatalogBundle = SanaPromptEngine.analyzeAndBuildContext(
            prompt = "I'm building a mobile app for farm cold-storage monitoring. Analyze it.",
            activeInnovation = null,
            catalogContext = emptyList()
        )
        assertTrue(emptyCatalogBundle.isIdeaEvaluation)
        assertTrue(emptyCatalogBundle.referenceContextBlock.contains("NO_PLATFORM_LISTINGS_LOADED"))

        val sysPrompt = SanaPromptEngine.buildSystemInstruction(isFastMode = false)
        assertTrue(sysPrompt.contains("Problem"))
        assertTrue(sysPrompt.contains("Target Users"))
        assertTrue(sysPrompt.contains("Solution"))
        assertTrue(sysPrompt.contains("Business Model"))
        assertTrue(sysPrompt.contains("Confirmed Evidence"))
    }

    @Test
    fun validateProfileSettingsInput_enforcesDisplayNameBoundsAndEmptyFieldErrors() {
        val emptyBoth = com.example.ui.screens.validateProfileSettingsInput(
            displayName = "   ",
            bio = ""
        )
        assertFalse(emptyBoth.isValid)
        assertEquals(com.example.ui.screens.ProfileFieldError.NAME_REQUIRED, emptyBoth.displayNameErrorType)
        assertEquals(com.example.ui.screens.ProfileFieldError.BIO_REQUIRED, emptyBoth.bioErrorType)

        val shortName = com.example.ui.screens.validateProfileSettingsInput(
            displayName = "A",
            bio = "Building clean energy hardware."
        )
        assertFalse(shortName.isValid)
        assertEquals(com.example.ui.screens.ProfileFieldError.NAME_TOO_SHORT, shortName.displayNameErrorType)
        assertEquals(null, shortName.bioErrorType)

        val longName = com.example.ui.screens.validateProfileSettingsInput(
            displayName = "X".repeat(101),
            bio = "Valid bio"
        )
        assertFalse(longName.isValid)
        assertEquals(com.example.ui.screens.ProfileFieldError.NAME_TOO_LONG, longName.displayNameErrorType)

        val longBio = com.example.ui.screens.validateProfileSettingsInput(
            displayName = "Maya Chen",
            bio = "B".repeat(2001)
        )
        assertFalse(longBio.isValid)
        assertEquals(null, longBio.displayNameErrorType)
        assertEquals(com.example.ui.screens.ProfileFieldError.BIO_TOO_LONG, longBio.bioErrorType)

        val validMinBounds = com.example.ui.screens.validateProfileSettingsInput(
            displayName = "Li",
            bio = "I"
        )
        assertTrue(validMinBounds.isValid)

        val validMaxBounds = com.example.ui.screens.validateProfileSettingsInput(
            displayName = "N".repeat(100),
            bio = "B".repeat(2000)
        )
        assertTrue(validMaxBounds.isValid)
    }
}
