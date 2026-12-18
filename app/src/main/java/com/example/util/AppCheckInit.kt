package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_TOKEN_RES = "firebase_appcheck_debug_token"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"

data class AppCheckInitStatus(
    val initialized: Boolean = false,
    val buildType: String = if (BuildConfig.DEBUG) "debug" else "release",
    val projectId: String = "unknown",
    val packageName: String = "",
    val provider: String = "uninitialized",
    val tokenSource: String = "not_configured",
    val errorMessage: String? = null,
    val isPlaceholderKey: Boolean = false
)

@Volatile
var lastAppCheckInitStatus: AppCheckInitStatus = AppCheckInitStatus()
    private set

/**
 * Validates a release reCAPTCHA Enterprise site key string, rejecting blank, malformed,
 * or template placeholder values so release builds never attempt attestation with a dummy key.
 */
fun isValidRecaptchaSiteKey(rawKey: String?): Boolean {
    val trimmed = rawKey?.trim().orEmpty()
    if (trimmed.length < 16) return false
    if (trimmed.any { it.isWhitespace() }) return false
    val upper = trimmed.uppercase()
    val placeholderTokens = listOf(
        "YOUR_",
        "REPLACE_",
        "PLACEHOLDER",
        "TODO",
        "CHANGE_ME",
        "ENTER_",
        "EXAMPLE",
        "SITE_KEY"
    )
    if (placeholderTokens.any { upper.contains(it) }) return false
    return true
}

/**
 * Validates an optional debug App Check secret token string (UUID-like / non-placeholder).
 */
fun isValidDebugAppCheckToken(rawToken: String?): Boolean {
    val trimmed = rawToken?.trim().orEmpty()
    if (trimmed.length < 8) return false
    if (trimmed.any { it.isWhitespace() }) return false
    val upper = trimmed.uppercase()
    if (upper.contains("YOUR_") || upper.contains("PLACEHOLDER") || upper.contains("TODO") || upper.contains("REPLACE_")) {
        return false
    }
    return true
}

fun configureAppCheck(context: Context, intent: Intent?): String {
    val buildType = if (BuildConfig.DEBUG) "debug" else "release"
    val packageName = context.packageName
    return try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context) ?: FirebaseApp.getInstance()
        } else {
            FirebaseApp.getInstance()
        }
        val projectId = app.options.projectId.orEmpty().ifBlank { "unknown" }

        val tokenSource: String
        val providerName: String

        if (BuildConfig.DEBUG) {
            val intentDebugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
                ?.trim()
                ?.takeIf { isValidDebugAppCheckToken(it) }

            // Avoid redundant provider re-installation on onNewIntent when no fresh debug token was passed.
            val current = lastAppCheckInitStatus
            if (current.initialized && current.buildType == "debug" && intentDebugToken == null) {
                return current.tokenSource
            }

            val persistenceKey = app.persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )

            val resDebugToken = runCatching {
                val resId = context.resources.getIdentifier(DEBUG_TOKEN_RES, "string", packageName)
                if (resId != 0) context.getString(resId).trim().takeIf { isValidDebugAppCheckToken(it) } else null
            }.getOrNull()

            tokenSource = when {
                intentDebugToken != null -> {
                    // Synchronous commit() ensures the secret is written before DebugAppCheckProviderFactory reads it
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, intentDebugToken)
                        .commit()
                    Log.d(TAG, "App Check debug secret applied from launch Intent [project=$projectId, pkg=$packageName].")
                    "intent_debug_token"
                }
                !prefs.getString(DEBUG_SECRET_KEY, null).isNullOrBlank() -> {
                    Log.d(TAG, "App Check using persisted debug secret from SharedPreferences [project=$projectId, pkg=$packageName].")
                    "persisted_debug_token"
                }
                resDebugToken != null -> {
                    // Synchronous commit() ensures resource-provided debug secret is persisted before provider init
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, resDebugToken)
                        .commit()
                    Log.d(TAG, "App Check debug secret applied from debug string resource [project=$projectId, pkg=$packageName].")
                    "resource_debug_token"
                }
                else -> {
                    Log.w(
                        TAG,
                        "No Launch Intent debug token found [project=$projectId, pkg=$packageName]. " +
                            "On a physical device or local emulator, check Logcat tag 'DebugAppCheckProvider' " +
                            "('Enter this debug secret into the allow list...') and register that UUID in " +
                            "Firebase Console > App Check > Apps > Manage debug tokens."
                    )
                    "generated_or_default_debug_token"
                }
            }
            providerName = "DebugAppCheckProviderFactory"
        } else {
            val current = lastAppCheckInitStatus
            if (current.initialized && current.buildType == "release") {
                return current.tokenSource
            }
            tokenSource = "play_integrity_configured"
            providerName = "PlayIntegrityAppCheckProviderFactory"
        }

        val factory = if (BuildConfig.DEBUG) {
            DebugAppCheckProviderFactory.getInstance()
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        FirebaseAppCheck.getInstance().apply {
            installAppCheckProviderFactory(factory)
            setTokenAutoRefreshEnabled(true)
        }

        lastAppCheckInitStatus = AppCheckInitStatus(
            initialized = true,
            buildType = buildType,
            projectId = projectId,
            packageName = packageName,
            provider = providerName,
            tokenSource = tokenSource,
            errorMessage = null,
            isPlaceholderKey = false
        )
        Log.d(TAG, "$providerName installed with auto-refresh enabled [project=$projectId, source=$tokenSource].")
        tokenSource
    } catch (e: Exception) {
        val message = "Firebase App Check initialization failed: ${e.message ?: e.javaClass.simpleName}"
        lastAppCheckInitStatus = AppCheckInitStatus(
            initialized = false,
            buildType = buildType,
            projectId = "unknown",
            packageName = packageName,
            provider = "error",
            tokenSource = "init_failed:${e.javaClass.simpleName}",
            errorMessage = message,
            isPlaceholderKey = false
        )
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        "init_failed:${e.javaClass.simpleName}"
    }
}
