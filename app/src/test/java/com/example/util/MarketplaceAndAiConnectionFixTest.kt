package com.example.util

import com.example.data.model.AiFailureCategory
import com.example.data.model.BackendInnovation
import com.example.data.repository.AiCopilotDiagnosticException
import com.example.data.repository.SanaPromptEngine
import com.example.ui.components.formatCurrency
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Test

class MarketplaceAndAiConnectionFixTest {

    @Test
    fun isValidRecaptchaSiteKey_acceptsRealKeyAndRejectsPlaceholdersOrBlank() {
        assertThat(isValidRecaptchaSiteKey("6LfA1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s")).isTrue()
        assertThat(isValidRecaptchaSiteKey("  6LfA1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6q7r8s  ")).isTrue()

        assertThat(isValidRecaptchaSiteKey(null)).isFalse()
        assertThat(isValidRecaptchaSiteKey("")).isFalse()
        assertThat(isValidRecaptchaSiteKey("   ")).isFalse()
        assertThat(isValidRecaptchaSiteKey("shortkey")).isFalse()
        assertThat(isValidRecaptchaSiteKey("6LfA1b2c 3d4e5f6g7h8i9j0k")).isFalse()
        assertThat(isValidRecaptchaSiteKey("YOUR_RECAPTCHA_ENTERPRISE_SITE_KEY")).isFalse()
        assertThat(isValidRecaptchaSiteKey("REPLACE_WITH_REAL_KEY_1234567890")).isFalse()
        assertThat(isValidRecaptchaSiteKey("TODO_ADD_RECAPTCHA_1234567890")).isFalse()
        assertThat(isValidRecaptchaSiteKey("PLACEHOLDER_KEY_1234567890")).isFalse()
    }

    @Test
    fun isValidDebugAppCheckToken_acceptsUuidAndRejectsInvalidValues() {
        assertThat(isValidDebugAppCheckToken("12345678-1234-5678-90ab-1234567890ab")).isTrue()
        assertThat(isValidDebugAppCheckToken("  12345678-1234-5678-90ab-1234567890ab  ")).isTrue()

        assertThat(isValidDebugAppCheckToken(null)).isFalse()
        assertThat(isValidDebugAppCheckToken("")).isFalse()
        assertThat(isValidDebugAppCheckToken("1234567")).isFalse()
        assertThat(isValidDebugAppCheckToken("1234 5678 90ab")).isFalse()
        assertThat(isValidDebugAppCheckToken("YOUR_DEBUG_TOKEN_UUID")).isFalse()
        assertThat(isValidDebugAppCheckToken("PLACEHOLDER_UUID")).isFalse()
    }

    @Test
    fun networkDiagnosticManager_overallTimeoutNeverLeavesCheckingConnectionStuck() = runBlocking {
        val manager = NetworkDiagnosticManager(
            connectivityProvider = { DeviceConnectivityState.ONLINE_VALIDATED },
            transportProvider = { "Wi-Fi" },
            googleDnsProber = {
                delay(5_000L)
                PublicDnsProbeResult(reachable = true)
            },
            firebaseDiagnosticsRunner = {
                delay(5_000L)
                FirebaseDiagnosticsReport(hasRun = true, overallStatus = DiagnosticStatus.PASS)
            },
            timeLabelProvider = { "10:00" },
            overallTimeoutMs = 150L
        )

        val result = manager.checkConnectivity(context = null, force = true)

        assertThat(result.isChecking).isFalse()
        assertThat(result.health).isEqualTo(AiNetworkHealthStatus.FIREBASE_UNREACHABLE)
        assertThat(result.detailMessage).contains("timed out")
        assertThat(manager.state.value.isChecking).isFalse()
        assertThat(manager.diagnosticsReport.value.isRunning).isFalse()
    }

    @Test
    fun networkDiagnosticManager_cancellationMidProbeResetsIsCheckingState() = runBlocking {
        val manager = NetworkDiagnosticManager(
            connectivityProvider = { DeviceConnectivityState.ONLINE_VALIDATED },
            transportProvider = { "Wi-Fi" },
            googleDnsProber = {
                delay(5_000L)
                PublicDnsProbeResult(reachable = true)
            },
            firebaseDiagnosticsRunner = {
                delay(5_000L)
                FirebaseDiagnosticsReport(hasRun = true, overallStatus = DiagnosticStatus.PASS)
            },
            timeLabelProvider = { "10:01" },
            overallTimeoutMs = 4_000L
        )

        val job = launch {
            try {
                manager.checkConnectivity(context = null, force = true)
            } catch (_: CancellationException) {
                // Expected cancellation
            }
        }
        delay(80L)
        job.cancel()
        job.join()

        assertThat(manager.state.value.isChecking).isFalse()
        assertThat(manager.state.value.health).isNotEqualTo(AiNetworkHealthStatus.CHECKING)
        assertThat(manager.diagnosticsReport.value.isRunning).isFalse()
    }

    @Test
    fun networkDiagnosticManager_unexpectedProberExceptionClearsCheckingAndReportsError() = runBlocking {
        val manager = NetworkDiagnosticManager(
            connectivityProvider = { DeviceConnectivityState.ONLINE_VALIDATED },
            transportProvider = { "Mobile Data" },
            googleDnsProber = { PublicDnsProbeResult(reachable = true) },
            firebaseDiagnosticsRunner = { throw IllegalStateException("Unexpected socket failure") },
            timeLabelProvider = { "10:02" }
        )

        val result = manager.checkConnectivity(context = null, force = true)

        assertThat(result.isChecking).isFalse()
        assertThat(result.health).isEqualTo(AiNetworkHealthStatus.FIREBASE_UNREACHABLE)
        assertThat(result.detailMessage).contains("Unexpected socket failure")
        assertThat(manager.diagnosticsReport.value.isRunning).isFalse()
    }

    @Test
    fun networkDiagnosticManager_reportsAppCheckIssueWhenReleaseAppCheckUnconfigured() = runBlocking {
        val releaseInitStatus = AppCheckInitStatus(
            initialized = false,
            buildType = "release",
            projectId = "gen-lang-client-0372725226",
            packageName = "com.aistudio.idea2impact.qwxzrk",
            provider = "RecaptchaAppCheckProviderFactory",
            tokenSource = "recaptcha_key_missing",
            errorMessage = "Release App Check is not configured: missing recaptcha_site_key string resource."
        )

        val report = NetworkDiagnostics.runFirebaseDiagnostics(
            context = null,
            connectivityProvider = { DeviceConnectivityState.ONLINE_VALIDATED },
            transportProvider = { "Wi-Fi" },
            httpsProber = { FirebaseHttpsProbeResult.Reachable(404) },
            appCheckProber = {
                AppCheckProbeOutcome(
                    statusLabel = "unconfigured:recaptcha_key_missing",
                    abortCategory = AiFailureCategory.APP_CHECK_OR_AUTH,
                    detail = releaseInitStatus.errorMessage.orEmpty()
                )
            },
            initStatusProvider = { releaseInitStatus },
            timeLabelProvider = { "10:03" }
        )

        assertThat(report.overallStatus).isEqualTo(DiagnosticStatus.ERROR)
        assertThat(report.headline).isEqualTo("Firebase Reachable · App Check Rejected")
        assertThat(report.appCheckSummary).contains("Not configured")
        assertThat(report.actionHint).contains("recaptcha_site_key")

        val manager = NetworkDiagnosticManager(
            connectivityProvider = { DeviceConnectivityState.ONLINE_VALIDATED },
            transportProvider = { "Wi-Fi" },
            googleDnsProber = { PublicDnsProbeResult(reachable = true, latencyMs = 18L) },
            firebaseDiagnosticsRunner = { report },
            timeLabelProvider = { "10:03" }
        )

        val state = manager.checkConnectivity(context = null, force = true)
        assertThat(state.isChecking).isFalse()
        assertThat(state.health).isEqualTo(AiNetworkHealthStatus.APP_CHECK_ISSUE)
        assertThat(state.streamLabel).isEqualTo(NetworkDiagnosticManager.LABEL_APP_CHECK_ISSUE)
        assertThat(state.firebaseReachable).isTrue()
    }

    @Test
    fun networkDiagnosticManager_reportsConnectedWhenDnsFirebaseAndAppCheckSucceed() = runBlocking {
        val debugInitStatus = AppCheckInitStatus(
            initialized = true,
            buildType = "debug",
            projectId = "gen-lang-client-0372725226",
            packageName = "com.aistudio.idea2impact.qwxzrk",
            provider = "DebugAppCheckProviderFactory",
            tokenSource = "intent_debug_token"
        )
        val report = NetworkDiagnostics.runFirebaseDiagnostics(
            context = null,
            connectivityProvider = { DeviceConnectivityState.ONLINE_VALIDATED },
            transportProvider = { "Wi-Fi" },
            httpsProber = { FirebaseHttpsProbeResult.Reachable(404) },
            appCheckProber = { AppCheckProbeOutcome(statusLabel = "token_ready") },
            initStatusProvider = { debugInitStatus },
            timeLabelProvider = { "10:04" }
        )

        val manager = NetworkDiagnosticManager(
            connectivityProvider = { DeviceConnectivityState.ONLINE_VALIDATED },
            transportProvider = { "Wi-Fi" },
            googleDnsProber = { PublicDnsProbeResult(reachable = true, latencyMs = 12L) },
            firebaseDiagnosticsRunner = { report },
            timeLabelProvider = { "10:04" }
        )

        val state = manager.checkConnectivity(context = null, force = true)
        assertThat(state.isChecking).isFalse()
        assertThat(state.health).isEqualTo(AiNetworkHealthStatus.CONNECTED)
        assertThat(state.streamLabel).isEqualTo(NetworkDiagnosticManager.LABEL_CONNECTED)
        assertThat(state.googleDnsReachable).isTrue()
        assertThat(state.firebaseReachable).isTrue()
    }

    @Test
    fun sanaPromptEngine_diagnoseAiError_explainsAppCheckAttestationClearly() {
        val err = AiCopilotDiagnosticException(
            route = "fast_flash_lite",
            modelName = "gemini-3.5-flash-lite",
            phase = "app_check_probe",
            elapsedMs = 420L,
            chunkCount = 0,
            appCheckStatus = "rejected:http_403",
            cause = IllegalStateException("App attestation failed")
        )

        val message = SanaPromptEngine.diagnoseAiError(err, "fast_flash_lite")
        assertThat(message).contains("App Check")
        assertThat(message).contains("fast_flash_lite")
        assertThat(message).contains("Firebase Console")
    }

    @Test
    fun formatCurrency_formatsPositiveAmountsAndReturnsStealthForNonPositive() {
        assertThat(formatCurrency(0.0)).isEqualTo("Stealth / TBD")
        assertThat(formatCurrency(-500.0)).isEqualTo("Stealth / TBD")
        assertThat(formatCurrency(150_000.0)).isEqualTo("$150,000")
        assertThat(formatCurrency(1_250_000.0)).isEqualTo("$1,250,000")
    }

    @Test
    fun profilePhotoStorage_computeInSampleSize_scalesLargePhotosDownSafely() {
        assertThat(computeInSampleSize(rawWidth = 0, rawHeight = 0, targetSize = 512)).isEqualTo(1)
        assertThat(computeInSampleSize(rawWidth = 400, rawHeight = 400, targetSize = 512)).isEqualTo(1)
        assertThat(computeInSampleSize(rawWidth = 1024, rawHeight = 1024, targetSize = 512)).isEqualTo(2)
        assertThat(computeInSampleSize(rawWidth = 4032, rawHeight = 3024, targetSize = 512)).isEqualTo(4)
        assertThat(computeInSampleSize(rawWidth = 8000, rawHeight = 6000, targetSize = 512)).isEqualTo(8)
    }

    @Test
    fun profilePhotoStorage_sanitizeUserIdForFileName_stripsUnsafeCharactersAndCapsLength() {
        assertThat(sanitizeUserIdForFileName("  ")).isEqualTo("user")
        assertThat(sanitizeUserIdForFileName("../etc/passwd")).isEqualTo("etcpasswd")
        assertThat(sanitizeUserIdForFileName("uid_123-ABC")).isEqualTo("uid_123-ABC")
        assertThat(sanitizeUserIdForFileName("a".repeat(60)).length).isEqualTo(36)
    }

    @Test
    fun profilePhotoStorage_computeNormalizedCropRect_matchesCenterZoomAndPanBounds() {
        // Landscape photo centered at 1x zoom
        val centeredLandscape = computeNormalizedCropRect(
            sourceWidth = 1200,
            sourceHeight = 800,
            zoom = 1f,
            panX = 0f,
            panY = 0f
        )
        assertThat(centeredLandscape).isEqualTo(CropSquareRect(left = 200, top = 0, size = 800))

        // Dragging right (panX = +1f) shifts crop window to left edge (left = 0)
        val pannedRight = computeNormalizedCropRect(
            sourceWidth = 1200,
            sourceHeight = 800,
            zoom = 1f,
            panX = 1f,
            panY = 0f
        )
        assertThat(pannedRight).isEqualTo(CropSquareRect(left = 0, top = 0, size = 800))

        // Dragging left (panX = -1f) shifts crop window to right edge (left = 400)
        val pannedLeft = computeNormalizedCropRect(
            sourceWidth = 1200,
            sourceHeight = 800,
            zoom = 1f,
            panX = -1f,
            panY = 0f
        )
        assertThat(pannedLeft).isEqualTo(CropSquareRect(left = 400, top = 0, size = 800))

        // Square photo zoomed 2x and panned to bottom-right edge
        val zoomedSquare = computeNormalizedCropRect(
            sourceWidth = 1000,
            sourceHeight = 1000,
            zoom = 2f,
            panX = -1f,
            panY = -1f
        )
        assertThat(zoomedSquare).isEqualTo(CropSquareRect(left = 500, top = 500, size = 500))
    }

    @Test
    fun circularBitmapCropper_selectCompressionSteps_descendsDimensionsAndQuality() {
        val steps = selectCompressionSteps(initialSizePx = 256, minSizePx = 128)
        assertThat(steps).isNotEmpty()
        assertThat(steps.first()).isEqualTo(256 to 84)
        assertThat(steps.last().first).isEqualTo(128)
        assertThat(steps.map { it.first }.distinct()).isEqualTo(listOf(256, 192, 144, 128))
        // Each dimension has strictly descending quality values
        steps.groupBy { it.first }.values.forEach { group ->
            val qualities = group.map { it.second }
            assertThat(qualities).isEqualTo(qualities.sortedDescending())
        }
    }

    @Test
    fun circularBitmapCropper_isValidFirestoreAvatarDataUri_enforcesPrefixAndSizeCeiling() {
        val validWebp = "data:image/webp;base64," + "A".repeat(20_000)
        assertThat(isValidFirestoreAvatarDataUri(validWebp)).isTrue()

        val validPng = "data:image/png;base64,iVBORw0KGgo="
        assertThat(isValidFirestoreAvatarDataUri(validPng)).isTrue()

        assertThat(isValidFirestoreAvatarDataUri("")).isFalse()
        assertThat(isValidFirestoreAvatarDataUri("https://example.com/avatar.png")).isFalse()
        assertThat(isValidFirestoreAvatarDataUri("data:image/webp;base64,")).isFalse()
        assertThat(isValidFirestoreAvatarDataUri("data:text/plain;base64,SGVsbG8=")).isFalse()

        val oversized = "data:image/webp;base64," + "A".repeat(FIRESTORE_AVATAR_MAX_CHARS)
        assertThat(isValidFirestoreAvatarDataUri(oversized)).isFalse()
    }

    @Test
    fun circularBitmapCropper_formatKilobytesLabel_formatsHumanReadableSizes() {
        assertThat(formatKilobytesLabel(0)).isEqualTo("0.0 KB")
        assertThat(formatKilobytesLabel(-512)).isEqualTo("0.0 KB")
        assertThat(formatKilobytesLabel(1024)).isEqualTo("1.0 KB")
        assertThat(formatKilobytesLabel(28 * 1024)).isEqualTo("28.0 KB")
    }

    @Test
    fun marketAnalyticsCalculator_computesSectorDistributionAndStageFiltering() {
        fun sample(
            id: String,
            category: String,
            stage: String,
            funding: Double,
            valuation: Double,
            likes: Int,
            verified: Boolean = true
        ) = BackendInnovation(
            id = id,
            title = "Innovation $id",
            description = "Description",
            category = category,
            stage = stage,
            fundingGoal = funding,
            valuation = valuation,
            imageUrl = null,
            authorId = "u_$id",
            authorName = "Author $id",
            authorTitle = "Founder",
            authorAvatar = null,
            isVerifiedCreator = verified,
            likeCount = likes,
            commentCount = 0,
            isLiked = false,
            isBookmarked = false
        )

        val items = listOf(
            sample("1", "AI & Robotics", "MVP", 500_000.0, 2_000_000.0, likes = 42),
            sample("2", "AI & Robotics", "Prototype", 250_000.0, 1_000_000.0, likes = 18, verified = false),
            sample("3", "Green Tech", "MVP", 1_000_000.0, 4_000_000.0, likes = 65),
            sample("4", "Software", "Idea", 50_000.0, 0.0, likes = 5)
        )

        val allSnapshot = computeMarketAnalytics(items, stageFilter = "All")
        assertThat(allSnapshot.totalInnovations).isEqualTo(4)
        assertThat(allSnapshot.activeSectorCount).isEqualTo(3)
        assertThat(allSnapshot.totalFundingDemand).isEqualTo(1_800_000.0)
        assertThat(allSnapshot.totalVerifiedCount).isEqualTo(3)
        assertThat(allSnapshot.leadingSector?.sector).isEqualTo("AI & Robotics")
        assertThat(allSnapshot.leadingSector?.count).isEqualTo(2)
        assertThat(allSnapshot.leadingSector?.sharePercent).isWithin(0.01f).of(50f)
        assertThat(allSnapshot.leadingSector?.averageValuation).isEqualTo(1_500_000.0)
        assertThat(allSnapshot.leadingSector?.topInnovationTitle).isEqualTo("Innovation 1")
        assertThat(allSnapshot.stageCounts["MVP"]).isEqualTo(2)

        val mvpSnapshot = computeMarketAnalytics(items, stageFilter = "MVP")
        assertThat(mvpSnapshot.totalInnovations).isEqualTo(2)
        assertThat(mvpSnapshot.activeSectorCount).isEqualTo(2)
        // Tied at count=1, Green Tech leads by higher fundingGoal
        assertThat(mvpSnapshot.leadingSector?.sector).isEqualTo("Green Tech")
    }

    @Test
    fun marketAnalyticsCalculator_formatCompactUsd_and_hitTestPieSlice() {
        assertThat(formatCompactUsd(0.0)).isEqualTo("$0")
        assertThat(formatCompactUsd(750.0)).isEqualTo("$750")
        assertThat(formatCompactUsd(45_000.0)).isEqualTo("$45K")
        assertThat(formatCompactUsd(2_500_000.0)).isEqualTo("$2.5M")
        assertThat(formatCompactUsd(1_200_000_000.0)).isEqualTo("$1.2B")

        val quadrants = listOf(90f, 90f, 90f, 90f)
        // Center hole -> -1
        assertThat(hitTestPieSlice(100f, 100f, 100f, 100f, 80f, 40f, quadrants)).isEqualTo(-1)
        // Outside outer radius -> -1
        assertThat(hitTestPieSlice(195f, 100f, 100f, 100f, 80f, 40f, quadrants)).isEqualTo(-1)
        // Top-right quadrant (0..90 deg clockwise from 12 o'clock) -> slice 0
        assertThat(hitTestPieSlice(145f, 55f, 100f, 100f, 80f, 40f, quadrants)).isEqualTo(0)
        // Bottom-right quadrant (90..180 deg) -> slice 1
        assertThat(hitTestPieSlice(145f, 145f, 100f, 100f, 80f, 40f, quadrants)).isEqualTo(1)
        // Bottom-left quadrant (180..270 deg) -> slice 2
        assertThat(hitTestPieSlice(55f, 145f, 100f, 100f, 80f, 40f, quadrants)).isEqualTo(2)
        // Top-left quadrant (270..360 deg) -> slice 3
        assertThat(hitTestPieSlice(55f, 55f, 100f, 100f, 80f, 40f, quadrants)).isEqualTo(3)
    }
}
