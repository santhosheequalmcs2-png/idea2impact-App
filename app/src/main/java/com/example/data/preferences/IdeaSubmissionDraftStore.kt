package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.IdeaSubmissionDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.ideaSubmissionDraftDataStore by preferencesDataStore(name = "idea_submission_draft_prefs")

class IdeaSubmissionDraftStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun keyForUser(userId: String?): androidx.datastore.preferences.core.Preferences.Key<String> {
        val cleanUid = userId?.trim()?.takeIf { it.isNotEmpty() } ?: ANONYMOUS_KEY
        return stringPreferencesKey("idea_submission_draft_v1_$cleanUid")
    }

    fun observeDraft(userId: String?): Flow<IdeaSubmissionDraft?> {
        val key = keyForUser(userId)
        return context.ideaSubmissionDraftDataStore.data.map { prefs ->
            decodeDraft(prefs[key])
        }
    }

    suspend fun loadDraft(userId: String?): IdeaSubmissionDraft? {
        val key = keyForUser(userId)
        val prefs = context.ideaSubmissionDraftDataStore.data.first()
        return decodeDraft(prefs[key])
    }

    suspend fun saveDraft(userId: String?, draft: IdeaSubmissionDraft) {
        val key = keyForUser(userId)
        val stamped = draft.copy(updatedAtMs = System.currentTimeMillis())
        context.ideaSubmissionDraftDataStore.edit { prefs ->
            prefs[key] = json.encodeToString(stamped)
        }
    }

    suspend fun clearDraft(userId: String?) {
        val key = keyForUser(userId)
        context.ideaSubmissionDraftDataStore.edit { prefs ->
            prefs.remove(key)
        }
    }

    internal fun encodeDraft(draft: IdeaSubmissionDraft): String = json.encodeToString(draft)

    internal fun decodeDraft(raw: String?): IdeaSubmissionDraft? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            json.decodeFromString<IdeaSubmissionDraft>(raw)
        }.getOrNull()
    }

    companion object {
        private const val ANONYMOUS_KEY = "guest"
    }
}
