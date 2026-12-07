package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Base64
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class TagProfileInfo(
    val tagHandle: String = "",
    val displayName: String = "",
    val bio: String = "",
    val hideFromDirectory: Boolean = false,
    val lowDataPref: Boolean = false,
    val inviteUri: String = ""
) {
    val isClaimed: Boolean get() = tagHandle.isNotBlank()
}

data class TagDirectoryUser(
    val tagHandle: String,
    val displayName: String,
    val bio: String,
    val online: Boolean,
    val lastSeenAt: Long = 0L
)

data class TagVoiceNoteItem(
    val noteId: String,
    val isOutgoing: Boolean,
    val senderTag: String,
    val senderDisplay: String,
    val recipientTag: String,
    val durationSec: Int,
    val mimeType: String,
    val codec: String,
    val sizeBytes: Int,
    val contextNote: String,
    val isRead: Boolean,
    val createdAt: Long
)

data class RoomMemberInfo(
    val tagHandle: String,
    val displayName: String,
    val isMuted: Boolean,
    val isSpeaking: Boolean,
    val isMe: Boolean,
    val isHost: Boolean
)

data class CallLiveChatMessage(
    val id: Long,
    val senderLabel: String,
    val isMe: Boolean,
    val body: String,
    val createdAt: Long
)

data class IncomingTagCall(
    val callId: String,
    val callerTag: String,
    val callerDisplay: String,
    val lowData: Boolean,
    val createdAt: Long
)

data class ActiveTagCallState(
    val active: Boolean = false,
    val callId: String = "",
    val peerTag: String = "",
    val peerDisplay: String = "",
    val isOutgoing: Boolean = false,
    val status: String = "", // ringing, accepted, ended, rejected, missed, busy
    val statusDetail: String = "",
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = false,
    val lowDataMode: Boolean = false,
    val connectedAtMs: Long = 0L,
    val bytesSavedKb: Int = 0,
    val speakingLocal: Boolean = false,
    val speakingRemote: Boolean = false
)

data class ActiveRoomState(
    val active: Boolean = false,
    val roomCode: String = "",
    val title: String = "",
    val hostTag: String = "",
    val isHost: Boolean = false,
    val isBurnable: Boolean = false,
    val hasPin: Boolean = false,
    val inviteUri: String = "",
    val isMuted: Boolean = false,
    val isSpeaker: Boolean = true,
    val lowDataMode: Boolean = false,
    val members: List<RoomMemberInfo> = emptyList(),
    val messages: List<CallLiveChatMessage> = emptyList(),
    val unreadChatCount: Int = 0,
    val chatOpen: Boolean = false,
    val joinedAtMs: Long = 0L,
    val burnedNotice: String? = null
)

data class TagHubState(
    val profile: TagProfileInfo = TagProfileInfo(),
    val isLoadingProfile: Boolean = false,
    val isSavingProfile: Boolean = false,
    val directoryUsers: List<TagDirectoryUser> = emptyList(),
    val isLoadingDirectory: Boolean = false,
    val directoryQuery: String = "",
    val voiceNotes: List<TagVoiceNoteItem> = emptyList(),
    val unreadVoiceNotesCount: Int = 0,
    val isLoadingNotes: Boolean = false,
    val blockedTags: List<String> = emptyList(),
    val serverNeedsUpdate: Boolean = false,
    val pendingSync: Boolean = false,
    val lastSyncError: String = ""
)

/**
 * Manages numberless @tag profiles, QR/directory search, full-duplex internet voice calls
 * (HD G.711 u-law + Low-Data 4 kHz VAD/DTX mode), Group Voice Rooms, PIN-locked Burnable
 * Secret Rooms, In-Call Live Text Chat, Voice Notes, and Block/Report controls.
 */
class SalamTagManager(context: Context) {
    private val appContext = context.applicationContext

    private val _hubState = MutableStateFlow(
        TagHubState(
            profile = TagProfileInfo(
                tagHandle = PrivacyLockStore.getCachedTagHandle(appContext),
                displayName = PrivacyLockStore.getCachedDisplayName(appContext),
                bio = PrivacyLockStore.getCachedBio(appContext),
                hideFromDirectory = PrivacyLockStore.getConfig(appContext).hideFromDirectory,
                lowDataPref = PrivacyLockStore.isLowDataMode(appContext),
                inviteUri = PrivacyLockStore.getCachedTagHandle(appContext)
                    .takeIf { it.isNotBlank() }?.let { QrCodeHelper.tagInviteUri(it) }.orEmpty()
            ),
            blockedTags = PrivacyLockStore.getLocalBlockedTags(appContext).sorted(),
            pendingSync = PrivacyLockStore.isTagPendingSync(appContext)
        )
    )
    val hubState: StateFlow<TagHubState> = _hubState.asStateFlow()

    private val _incomingCall = MutableStateFlow<IncomingTagCall?>(null)
    val incomingCall: StateFlow<IncomingTagCall?> = _incomingCall.asStateFlow()

    private val _activeCall = MutableStateFlow(ActiveTagCallState())
    val activeCall: StateFlow<ActiveTagCallState> = _activeCall.asStateFlow()

    private val _activeRoom = MutableStateFlow(ActiveRoomState())
    val activeRoom: StateFlow<ActiveRoomState> = _activeRoom.asStateFlow()

    private val _inCallChatMessages = MutableStateFlow<List<CallLiveChatMessage>>(emptyList())
    val inCallChatMessages: StateFlow<List<CallLiveChatMessage>> = _inCallChatMessages.asStateFlow()

    private val _inCallChatUnread = MutableStateFlow(0)
    val inCallChatUnread: StateFlow<Int> = _inCallChatUnread.asStateFlow()

    var onStatusMessage: ((String) -> Unit)? = null
    var onIncomingTagCallAlert: ((IncomingTagCall) -> Unit)? = null
    var onCallEndedUnanswered: ((peerTag: String, peerDisplay: String, reason: String) -> Unit)? = null
    var onCallStateChanged: (() -> Unit)? = null

    private val callAudioRunning = AtomicBoolean(false)
    private val roomAudioRunning = AtomicBoolean(false)
    private val inCallChatRunning = AtomicBoolean(false)
    private val callSessionGen = AtomicInteger(0)
    private val roomSessionGen = AtomicInteger(0)
    private val chatSessionGen = AtomicInteger(0)
    private var lastAlertedCallId: String = ""
    private var lastInCallChatId: Long = 0L
    private var activeChatChannelKey: String = ""
    @Volatile private var inCallChatDrawerVisible: Boolean = false

    private val deviceId: String
        get() = IPDialFeatureStore.getDeviceId(appContext).trim().ifEmpty { "android_unknown" }

    // -------------------- HTTP JSON Helper (OkHttp) --------------------

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun postApi(action: String, fields: JSONObject.() -> Unit = {}): JSONObject? {
        return try {
            val payload = JSONObject().apply {
                put("action", action)
                put("device_id", deviceId)
                fields()
            }
            val reqUrl = IPDialRemoteConfigManager.API_URL + "?action=" + action
            val req = Request.Builder()
                .url(reqUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val code = resp.code
                val text = resp.body?.string()?.trim().orEmpty()
                if (code in 200..299 || text.startsWith("{")) {
                    IPDialRemoteConfigManager.markVerifiedOnline()
                }
                if (text.startsWith("{")) {
                    val obj = JSONObject(text)
                    obj.put("_http_code", code)
                    val err = obj.optString("error", "")
                    if (err.equals("Unknown action", ignoreCase = true)) {
                        _hubState.update { it.copy(serverNeedsUpdate = true) }
                    }
                    obj
                } else {
                    if (code >= 500 || code == 400 || code == 404) {
                        _hubState.update { it.copy(serverNeedsUpdate = true) }
                    }
                    JSONObject().apply {
                        put("ok", false)
                        put("_http_code", code)
                        put("_non_json", true)
                        put(
                            "error",
                            when {
                                code == 500 -> "Server HTTP 500 — please upload the latest api.php to salam864.shop."
                                code == 403 -> "Server firewall returned HTTP 403 on salam864.shop."
                                code == 404 -> "API endpoint not found (HTTP 404) on salam864.shop."
                                code in 400..499 -> "Server rejected request (HTTP $code)."
                                else -> "Server returned unexpected response (HTTP $code)."
                            }
                        )
                    }
                }
            }
        } catch (t: Throwable) {
            null
        }
    }

    private fun extractError(resp: JSONObject?, fallback: String): String {
        if (resp == null) return fallback
        val err = resp.optString("error", "").trim()
        if (err.equals("Unknown action", ignoreCase = true)) {
            return "Upload updated api.php to salam864.shop to enable online @tag sync."
        }
        return err.ifEmpty { fallback }
    }

    // -------------------- Profile & Directory --------------------

    fun refreshProfileAsync() {
        _hubState.update { it.copy(isLoadingProfile = true) }
        Thread({
            try {
                // If user claimed a @tag locally while offline or before uploading api.php, try auto-sync first
                if (PrivacyLockStore.isTagPendingSync(appContext)) {
                    val localHandle = PrivacyLockStore.getCachedTagHandle(appContext)
                    if (QrCodeHelper.isValidTag(localHandle)) {
                        val syncResp = postApi("tag_profile_set") {
                            put("tag_handle", localHandle)
                            put("display_name", PrivacyLockStore.getCachedDisplayName(appContext).ifEmpty { "@$localHandle" })
                            put("bio", PrivacyLockStore.getCachedBio(appContext))
                            put("hide_from_directory", PrivacyLockStore.getConfig(appContext).hideFromDirectory)
                            put("low_data_pref", PrivacyLockStore.isLowDataMode(appContext))
                        }
                        if (syncResp != null && syncResp.optBoolean("ok", false)) {
                            PrivacyLockStore.setTagPendingSync(appContext, false)
                            _hubState.update { it.copy(pendingSync = false, serverNeedsUpdate = false, lastSyncError = "") }
                        }
                    }
                }

                val resp = postApi("tag_profile_get")
                if (resp != null && resp.optBoolean("ok", false)) {
                    val p = resp.optJSONObject("profile")
                    if (p != null) {
                        val th = QrCodeHelper.normalizeTag(p.optString("tag_handle", ""))
                        val info = TagProfileInfo(
                            tagHandle = th,
                            displayName = p.optString("display_name", ""),
                            bio = p.optString("bio", ""),
                            hideFromDirectory = p.optBoolean("hide_from_directory", false),
                            lowDataPref = p.optBoolean("low_data_pref", PrivacyLockStore.isLowDataMode(appContext)),
                            inviteUri = QrCodeHelper.tagInviteUri(th)
                        )
                        PrivacyLockStore.saveCachedProfile(
                            appContext, info.tagHandle, info.displayName, info.bio, info.hideFromDirectory
                        )
                        PrivacyLockStore.setTagPendingSync(appContext, false)
                        _hubState.update {
                            it.copy(
                                profile = info,
                                isLoadingProfile = false,
                                serverNeedsUpdate = false,
                                pendingSync = false,
                                lastSyncError = ""
                            )
                        }
                        return@Thread
                    }
                    _hubState.update { it.copy(isLoadingProfile = false, serverNeedsUpdate = false, lastSyncError = "") }
                    return@Thread
                }
                val errTxt = if (resp != null) extractError(resp, "") else ""
                _hubState.update { it.copy(isLoadingProfile = false, lastSyncError = errTxt) }
            } catch (_: Throwable) {
                _hubState.update { it.copy(isLoadingProfile = false) }
            }
        }, "SC-TAG-PROF").start()
    }

    fun saveProfileAsync(
        rawHandle: String,
        displayName: String,
        bio: String,
        hideFromDirectory: Boolean,
        lowDataPref: Boolean,
        onDone: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val clean = QrCodeHelper.normalizeTag(rawHandle)
        if (!QrCodeHelper.isValidTag(clean)) {
            onDone(false, "@tag must be 3–24 chars, start with a letter, and use only a–z, 0–9, or _")
            return
        }
        val cleanDisplay = displayName.trim().ifEmpty { "@$clean" }
        val cleanBio = bio.trim()
        _hubState.update { it.copy(isSavingProfile = true, lastSyncError = "") }
        Thread({
            try {
                val resp = postApi("tag_profile_set") {
                    put("tag_handle", clean)
                    put("display_name", cleanDisplay)
                    put("bio", cleanBio)
                    put("hide_from_directory", hideFromDirectory)
                    put("low_data_pref", lowDataPref)
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val p = resp.optJSONObject("profile")
                    val finalHandle = QrCodeHelper.normalizeTag(p?.optString("tag_handle", clean) ?: clean)
                    val info = TagProfileInfo(
                        tagHandle = finalHandle,
                        displayName = p?.optString("display_name", cleanDisplay) ?: cleanDisplay,
                        bio = p?.optString("bio", cleanBio) ?: cleanBio,
                        hideFromDirectory = hideFromDirectory,
                        lowDataPref = lowDataPref,
                        inviteUri = QrCodeHelper.tagInviteUri(finalHandle)
                    )
                    PrivacyLockStore.saveCachedProfile(appContext, info.tagHandle, info.displayName, info.bio, hideFromDirectory)
                    PrivacyLockStore.setLowDataMode(appContext, lowDataPref)
                    PrivacyLockStore.setTagPendingSync(appContext, false)
                    _hubState.update {
                        it.copy(
                            profile = info,
                            isSavingProfile = false,
                            serverNeedsUpdate = false,
                            pendingSync = false,
                            lastSyncError = ""
                        )
                    }
                    onDone(true, "Claimed ${QrCodeHelper.fullDomainTag(info.tagHandle)}")
                    return@Thread
                }

                // Only block saving if server explicitly rejected due to taken/reserved/blocked/validation
                val code = resp?.optString("code", "").orEmpty()
                val httpCode = resp?.optInt("_http_code", 0) ?: 0
                val isHardReject = code == "tag_taken" ||
                    httpCode == 409 ||
                    (httpCode == 403 && resp?.optBoolean("_non_json", false) == false)

                if (isHardReject) {
                    _hubState.update { it.copy(isSavingProfile = false) }
                    onDone(false, extractError(resp, "@$clean is unavailable. Try another username."))
                    return@Thread
                }

                // Server offline OR old api.php OR HTTP 500: save locally right away so QR & Offline Wi-Fi/Hotspot calling work immediately!
                val localInfo = TagProfileInfo(
                    tagHandle = clean,
                    displayName = cleanDisplay,
                    bio = cleanBio,
                    hideFromDirectory = hideFromDirectory,
                    lowDataPref = lowDataPref,
                    inviteUri = QrCodeHelper.tagInviteUri(clean)
                )
                PrivacyLockStore.saveCachedProfile(appContext, clean, cleanDisplay, cleanBio, hideFromDirectory)
                PrivacyLockStore.setLowDataMode(appContext, lowDataPref)
                PrivacyLockStore.setTagPendingSync(appContext, true)

                val reason = when {
                    resp == null && !IPDialRemoteConfigManager.hasRawNetworkTransport(appContext) ->
                        "Saved @${clean}@${QrCodeHelper.TAG_DOMAIN} for Offline Wi-Fi/Hotspot calling (will auto-sync when online)."
                    resp == null ->
                        "Saved locally for Offline calling. Could not reach ${QrCodeHelper.TAG_DOMAIN} — tap Sync later."
                    resp.optString("error", "").equals("Unknown action", ignoreCase = true) || httpCode == 500 ->
                        "Saved locally! Upload the updated api.php to ${QrCodeHelper.TAG_DOMAIN} for online calling."
                    else ->
                        "Saved locally (${extractError(resp, "pending server sync")})."
                }
                _hubState.update {
                    it.copy(
                        profile = localInfo,
                        isSavingProfile = false,
                        pendingSync = true,
                        serverNeedsUpdate = (httpCode == 500 || resp?.optString("error", "").equals("Unknown action", ignoreCase = true)),
                        lastSyncError = reason
                    )
                }
                onDone(true, reason)
            } catch (_: Throwable) {
                _hubState.update { it.copy(isSavingProfile = false) }
                onDone(false, "Unable to save @tag right now.")
            }
        }, "SC-TAG-SAVE").start()
    }

    fun updateHideFromDirectoryAsync(hide: Boolean, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        PrivacyLockStore.setHideFromDirectory(appContext, hide)
        val cur = _hubState.value.profile
        _hubState.update { it.copy(profile = cur.copy(hideFromDirectory = hide)) }
        if (cur.isClaimed) {
            saveProfileAsync(cur.tagHandle, cur.displayName, cur.bio, hide, cur.lowDataPref, onDone)
        } else {
            onDone(true, if (hide) "Hidden from directory" else "Visible in directory")
        }
    }

    fun searchDirectoryAsync(query: String = _hubState.value.directoryQuery) {
        _hubState.update { it.copy(directoryQuery = query, isLoadingDirectory = true) }
        Thread({
            try {
                val resp = postApi("tag_directory_search") {
                    put("query", query.trim())
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val arr = resp.optJSONArray("users")
                    val list = ArrayList<TagDirectoryUser>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            list.add(
                                TagDirectoryUser(
                                    tagHandle = o.optString("tag_handle", ""),
                                    displayName = o.optString("display_name", ""),
                                    bio = o.optString("bio", ""),
                                    online = o.optBoolean("online", false),
                                    lastSeenAt = o.optLong("last_seen_at", 0L)
                                )
                            )
                        }
                    }
                    _hubState.update { it.copy(directoryUsers = list, isLoadingDirectory = false, serverNeedsUpdate = false) }
                } else {
                    _hubState.update { it.copy(isLoadingDirectory = false) }
                }
            } catch (_: Throwable) {
                _hubState.update { it.copy(isLoadingDirectory = false) }
            }
        }, "SC-TAG-DIR").start()
    }

    // -------------------- Block & Report --------------------

    fun refreshBlockedTagsAsync() {
        Thread({
            try {
                val resp = postApi("tag_block_list")
                if (resp != null && resp.optBoolean("ok", false)) {
                    val arr = resp.optJSONArray("blocked")
                    val out = ArrayList<String>()
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val t = arr.optJSONObject(i)?.optString("tag_handle", "").orEmpty().trim()
                            if (t.isNotEmpty()) out.add(t)
                        }
                    }
                    PrivacyLockStore.saveLocalBlockedTags(appContext, out)
                    _hubState.update { it.copy(blockedTags = out) }
                }
            } catch (_: Throwable) {}
        }, "SC-TAG-BLK-LIST").start()
    }

    fun setTagBlockedAsync(targetTag: String, blocked: Boolean, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val clean = QrCodeHelper.normalizeTag(targetTag)
        if (clean.isEmpty()) {
            onDone(false, "Invalid @tag")
            return
        }
        // Update local cache immediately for instant UI feedback
        val next = _hubState.value.blockedTags.toMutableSet()
        if (blocked) next.add(clean) else next.remove(clean)
        PrivacyLockStore.saveLocalBlockedTags(appContext, next)
        _hubState.update {
            it.copy(
                blockedTags = next.sorted(),
                directoryUsers = if (blocked) it.directoryUsers.filterNot { u -> u.tagHandle.equals(clean, true) } else it.directoryUsers
            )
        }
        Thread({
            try {
                val resp = postApi("tag_block_set") {
                    put("target_tag", clean)
                    put("blocked", blocked)
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    onDone(true, if (blocked) "Blocked @$clean" else "Unblocked @$clean")
                } else {
                    onDone(true, if (blocked) "Blocked @$clean locally" else "Unblocked @$clean")
                }
            } catch (_: Throwable) {
                onDone(true, if (blocked) "Blocked @$clean locally" else "Unblocked @$clean")
            }
        }, "SC-TAG-BLK").start()
    }

    fun reportTagUserAsync(
        targetTag: String,
        reason: String,
        details: String,
        alsoBlock: Boolean,
        onDone: (Boolean, String) -> Unit
    ) {
        val clean = QrCodeHelper.normalizeTag(targetTag)
        if (clean.isEmpty()) {
            onDone(false, "Invalid @tag")
            return
        }
        Thread({
            try {
                val resp = postApi("tag_report_user") {
                    put("target_tag", clean)
                    put("reason", reason.trim())
                    put("details", details.trim())
                    put("also_block", alsoBlock)
                }
                if (alsoBlock) {
                    val next = _hubState.value.blockedTags.toMutableSet().apply { add(clean) }
                    PrivacyLockStore.saveLocalBlockedTags(appContext, next)
                    _hubState.update {
                        it.copy(
                            blockedTags = next.sorted(),
                            directoryUsers = it.directoryUsers.filterNot { u -> u.tagHandle.equals(clean, true) }
                        )
                    }
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    onDone(true, if (alsoBlock) "Reported & blocked @$clean" else "Report submitted for @$clean")
                } else {
                    onDone(false, extractError(resp, "Could not submit report right now."))
                }
            } catch (_: Throwable) {
                onDone(false, "Network error while submitting report.")
            }
        }, "SC-TAG-RPT").start()
    }

    // -------------------- Voice Notes --------------------

    fun refreshVoiceNotesAsync() {
        _hubState.update { it.copy(isLoadingNotes = true) }
        Thread({
            try {
                val resp = postApi("voice_note_list")
                if (resp != null && resp.optBoolean("ok", false)) {
                    val arr = resp.optJSONArray("notes")
                    val list = ArrayList<TagVoiceNoteItem>()
                    var unread = 0
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val item = TagVoiceNoteItem(
                                noteId = o.optString("note_id", ""),
                                isOutgoing = o.optBoolean("is_outgoing", false),
                                senderTag = o.optString("sender_tag", ""),
                                senderDisplay = o.optString("sender_display", ""),
                                recipientTag = o.optString("recipient_tag", ""),
                                durationSec = o.optInt("duration_sec", 0),
                                mimeType = o.optString("mime_type", "audio/mp4"),
                                codec = o.optString("codec", "aac"),
                                sizeBytes = o.optInt("size_bytes", 0),
                                contextNote = o.optString("context_note", ""),
                                isRead = o.optBoolean("is_read", true),
                                createdAt = o.optLong("created_at", 0L)
                            )
                            if (!item.isOutgoing && !item.isRead) unread++
                            list.add(item)
                        }
                    }
                    _hubState.update {
                        it.copy(
                            voiceNotes = list,
                            unreadVoiceNotesCount = unread,
                            isLoadingNotes = false,
                            serverNeedsUpdate = false
                        )
                    }
                } else {
                    _hubState.update { it.copy(isLoadingNotes = false) }
                }
            } catch (_: Throwable) {
                _hubState.update { it.copy(isLoadingNotes = false) }
            }
        }, "SC-VN-LIST").start()
    }

    fun sendVoiceNoteAsync(
        recipientTag: String,
        clip: RecordedVoiceClip,
        contextNote: String = "",
        onDone: (Boolean, String) -> Unit
    ) {
        val clean = QrCodeHelper.normalizeTag(recipientTag)
        if (clean.isEmpty()) {
            onDone(false, "Invalid recipient @tag")
            return
        }
        Thread({
            try {
                val resp = postApi("voice_note_send") {
                    put("recipient_tag", clean)
                    put("duration_sec", clip.durationSec)
                    put("mime_type", clip.mimeType)
                    put("codec", clip.codec)
                    put("context_note", contextNote.trim())
                    put("audio_b64", clip.base64)
                }
                try { clip.file.delete() } catch (_: Throwable) {}
                if (resp != null && resp.optBoolean("ok", false)) {
                    refreshVoiceNotesAsync()
                    onDone(true, "Voice note (${clip.durationSec}s) sent to @$clean")
                } else {
                    onDone(false, extractError(resp, "Could not send voice note."))
                }
            } catch (_: Throwable) {
                onDone(false, "Network error sending voice note.")
            }
        }, "SC-VN-SEND").start()
    }

    fun fetchVoiceNoteAudioAsync(noteId: String, onDone: (Boolean, String?, String, String) -> Unit) {
        Thread({
            try {
                val resp = postApi("voice_note_get") { put("note_id", noteId) }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val b64 = resp.optString("audio_b64", "")
                    val codec = resp.optString("codec", "aac")
                    _hubState.update { st ->
                        val updated = st.voiceNotes.map { if (it.noteId == noteId) it.copy(isRead = true) else it }
                        st.copy(
                            voiceNotes = updated,
                            unreadVoiceNotesCount = updated.count { !it.isOutgoing && !it.isRead }
                        )
                    }
                    onDone(true, b64, codec, "")
                } else {
                    onDone(false, null, "aac", extractError(resp, "Voice note unavailable."))
                }
            } catch (_: Throwable) {
                onDone(false, null, "aac", "Network error loading voice note.")
            }
        }, "SC-VN-GET").start()
    }

    fun deleteVoiceNoteAsync(noteId: String) {
        _hubState.update { st ->
            val filtered = st.voiceNotes.filterNot { it.noteId == noteId }
            st.copy(voiceNotes = filtered, unreadVoiceNotesCount = filtered.count { !it.isOutgoing && !it.isRead })
        }
        Thread({
            try { postApi("voice_note_delete") { put("note_id", noteId) } } catch (_: Throwable) {}
        }, "SC-VN-DEL").start()
    }

    // -------------------- Numberless @Tag Voice Calling --------------------

    /** Lightweight synchronous poll callable from IPDialBackgroundService when screen is locked! */
    fun pollIncomingTagCallSync(): IncomingTagCall? {
        val currentCallId = _activeCall.value.takeIf { it.active }?.callId.orEmpty()
        val resp = postApi("tag_call_poll") {
            if (currentCallId.isNotEmpty()) put("call_id", currentCallId)
        } ?: return null
        if (!resp.optBoolean("ok", false)) return null

        val unread = resp.optInt("unread_voice_notes", -1)
        if (unread >= 0) {
            _hubState.update { it.copy(unreadVoiceNotesCount = unread) }
        }

        // Handle active outgoing/connected call state update
        val activeObj = resp.optJSONObject("call")
        if (activeObj != null && currentCallId.isNotEmpty()) {
            val status = activeObj.optString("status", "")
            val cur = _activeCall.value
            if (cur.active && cur.callId == currentCallId) {
                when (status) {
                    "accepted" -> if (cur.status != "accepted") {
                        _activeCall.update {
                            it.copy(
                                status = "accepted",
                                statusDetail = if (it.lowDataMode) "Connected • Low-Data Mode" else "Connected • HD Voice",
                                connectedAtMs = System.currentTimeMillis()
                            )
                        }
                        startTagCallAudioEngine(currentCallId)
                        startInCallChatPolling("tagcall:$currentCallId")
                        onCallStateChanged?.invoke()
                    }
                    "rejected", "missed", "busy", "ended" -> {
                        val wasUnanswered = cur.isOutgoing && cur.status == "ringing" && status in listOf("rejected", "missed", "busy")
                        val pTag = cur.peerTag
                        val pDisp = cur.peerDisplay
                        stopTagCallInternal()
                        if (wasUnanswered) {
                            onCallEndedUnanswered?.invoke(pTag, pDisp, status)
                        } else {
                            onStatusMessage?.invoke("@$pTag call ended")
                        }
                    }
                }
            }
        }

        val inObj = resp.optJSONObject("incoming_call")
        if (inObj != null) {
            val cid = inObj.optString("call_id", "")
            val cTag = inObj.optString("caller_tag", "")
            val cDisp = inObj.optString("caller_display", "@$cTag")
            val lowData = inObj.optBoolean("low_data", false)
            val createdAt = inObj.optLong("created_at", 0L)
            if (cid.isNotEmpty() && !_activeCall.value.active && !PrivacyLockStore.getLocalBlockedTags(appContext).contains(cTag.lowercase())) {
                val inc = IncomingTagCall(cid, cTag, cDisp.ifBlank { "@$cTag" }, lowData, createdAt)
                _incomingCall.value = inc
                if (cid != lastAlertedCallId) {
                    lastAlertedCallId = cid
                    onIncomingTagCallAlert?.invoke(inc)
                }
                return inc
            }
        } else if (_incomingCall.value != null) {
            _incomingCall.value = null
            IPDialCallNotificationManager.cancelIncomingTagCallNotification(appContext)
        }
        return null
    }

    fun startOutgoingTagCall(targetRaw: String, displayName: String = "") {
        val clean = QrCodeHelper.normalizeTag(targetRaw)
        if (!QrCodeHelper.isValidTag(clean)) {
            onStatusMessage?.invoke("Enter a valid @tag (e.g. @salam_caller)")
            return
        }
        if (!_hubState.value.profile.isClaimed) {
            onStatusMessage?.invoke("First claim your @tag username in the @Tag Call hub.")
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onStatusMessage?.invoke("Microphone permission is required for @tag voice calls.")
            return
        }
        if (_activeRoom.value.active) leaveOrBurnRoom(burn = false)
        stopTagCallInternal()

        val lowData = PrivacyLockStore.isLowDataMode(appContext)
        val gen = callSessionGen.incrementAndGet()
        _activeCall.value = ActiveTagCallState(
            active = true,
            callId = "",
            peerTag = clean,
            peerDisplay = displayName.ifBlank { "@$clean" },
            isOutgoing = true,
            status = "ringing",
            statusDetail = "Connecting to @$clean...",
            lowDataMode = lowData
        )
        onCallStateChanged?.invoke()

        Thread({
            try {
                val resp = postApi("tag_call_invite") {
                    put("target_tag", clean)
                    put("low_data", lowData)
                }
                if (callSessionGen.get() != gen) return@Thread
                if (resp == null || !resp.optBoolean("ok", false)) {
                    val code = resp?.optString("code", "").orEmpty()
                    val err = extractError(resp, "Could not start @tag call.")
                    stopTagCallInternal()
                    onStatusMessage?.invoke(err)
                    if (code == "blocked" || code == "not_found") return@Thread
                    return@Thread
                }
                val cid = resp.optString("call_id", "")
                val disp = resp.optString("callee_display", displayName.ifBlank { "@$clean" })
                val online = resp.optBoolean("callee_online", false)
                _activeCall.update {
                    it.copy(
                        callId = cid,
                        peerDisplay = disp.ifBlank { "@$clean" },
                        status = "ringing",
                        statusDetail = if (online) "Ringing @$clean..." else "Ringing @$clean (background wake)..."
                    )
                }
                onCallStateChanged?.invoke()
                // Fast signaling poll while ringing
                val startMs = System.currentTimeMillis()
                while (callSessionGen.get() == gen && _activeCall.value.active && _activeCall.value.status == "ringing") {
                    if (System.currentTimeMillis() - startMs > 48_000L) {
                        postApi("tag_call_respond") {
                            put("call_id", cid)
                            put("decision", "end")
                        }
                        stopTagCallInternal()
                        onCallEndedUnanswered?.invoke(clean, disp, "missed")
                        return@Thread
                    }
                    try { Thread.sleep(1100L) } catch (_: InterruptedException) { return@Thread }
                    if (callSessionGen.get() != gen) return@Thread
                    pollIncomingTagCallSync()
                }
            } catch (_: Throwable) {
                if (callSessionGen.get() == gen) {
                    stopTagCallInternal()
                    onStatusMessage?.invoke("Network error during @tag call.")
                }
            }
        }, "SC-TAG-CALL-OUT").start()
    }

    fun acceptIncomingTagCall(call: IncomingTagCall? = _incomingCall.value) {
        val inc = call ?: return
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onStatusMessage?.invoke("Microphone permission is required to answer.")
            return
        }
        _incomingCall.value = null
        IPDialCallNotificationManager.cancelIncomingTagCallNotification(appContext)
        IPDialSoundManager.stopAll()
        if (_activeRoom.value.active) leaveOrBurnRoom(burn = false)

        val gen = callSessionGen.incrementAndGet()
        val useLowData = PrivacyLockStore.isLowDataMode(appContext) || inc.lowData
        _activeCall.value = ActiveTagCallState(
            active = true,
            callId = inc.callId,
            peerTag = inc.callerTag,
            peerDisplay = inc.callerDisplay,
            isOutgoing = false,
            status = "accepted",
            statusDetail = if (useLowData) "Connected • Low-Data Mode" else "Connected • HD Voice",
            lowDataMode = useLowData,
            connectedAtMs = System.currentTimeMillis()
        )
        onCallStateChanged?.invoke()

        Thread({
            try {
                val resp = postApi("tag_call_respond") {
                    put("call_id", inc.callId)
                    put("decision", "accept")
                }
                if (callSessionGen.get() != gen) return@Thread
                if (resp != null && resp.optBoolean("ok", false)) {
                    startTagCallAudioEngine(inc.callId)
                    startInCallChatPolling("tagcall:${inc.callId}")
                } else {
                    stopTagCallInternal()
                    onStatusMessage?.invoke("Call is no longer active.")
                }
            } catch (_: Throwable) {
                if (callSessionGen.get() == gen) stopTagCallInternal()
            }
        }, "SC-TAG-CALL-ANS").start()
    }

    fun rejectIncomingTagCall(call: IncomingTagCall? = _incomingCall.value) {
        val inc = call ?: return
        _incomingCall.value = null
        IPDialCallNotificationManager.cancelIncomingTagCallNotification(appContext)
        IPDialSoundManager.stopAll()
        Thread({
            try {
                postApi("tag_call_respond") {
                    put("call_id", inc.callId)
                    put("decision", "reject")
                }
            } catch (_: Throwable) {}
        }, "SC-TAG-CALL-REJ").start()
    }

    fun endActiveTagCall() {
        val cur = _activeCall.value
        val cid = cur.callId
        stopTagCallInternal()
        if (cid.isNotEmpty()) {
            Thread({
                try {
                    postApi("tag_call_respond") {
                        put("call_id", cid)
                        put("decision", "end")
                    }
                } catch (_: Throwable) {}
            }, "SC-TAG-CALL-END").start()
        }
    }

    fun toggleTagCallMute() {
        _activeCall.update { it.copy(isMuted = !it.isMuted) }
        onCallStateChanged?.invoke()
    }

    fun toggleTagCallSpeaker() {
        val next = !_activeCall.value.isSpeaker
        _activeCall.update { it.copy(isSpeaker = next) }
        applySpeakerRouting(next)
        onCallStateChanged?.invoke()
    }

    fun toggleTagCallLowData() {
        val next = !_activeCall.value.lowDataMode
        PrivacyLockStore.setLowDataMode(appContext, next)
        _activeCall.update {
            it.copy(
                lowDataMode = next,
                statusDetail = if (it.status == "accepted") {
                    if (next) "Connected • Low-Data Mode" else "Connected • HD Voice"
                } else it.statusDetail
            )
        }
    }

    private fun stopTagCallInternal() {
        callSessionGen.incrementAndGet()
        callAudioRunning.set(false)
        stopInCallChatPolling()
        _activeCall.value = ActiveTagCallState()
        resetAudioRouting()
        onCallStateChanged?.invoke()
    }

    // -------------------- Real-Time Voice Relay Engine (1-to-1 @Tag Call) --------------------

    private fun startTagCallAudioEngine(callId: String) {
        callAudioRunning.set(true)
        val gen = callSessionGen.get()
        applySpeakerRouting(_activeCall.value.isSpeaker)

        // Capture + Upload Thread
        Thread({
            var audioRecord: AudioRecord? = null
            var aec: AcousticEchoCanceler? = null
            var ns: NoiseSuppressor? = null
            var agc: AutomaticGainControl? = null
            try {
                if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    return@Thread
                }
                val sr = 8000
                // 240ms chunk = 1920 samples (1.9 KB normal u-law, ~960 bytes in Low-Data mode!)
                val chunkSamples = 1920
                val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    .coerceAtLeast(chunkSamples * 2)
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sr,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) return@Thread
                val sid = audioRecord.audioSessionId
                try { if (AcousticEchoCanceler.isAvailable()) aec = AcousticEchoCanceler.create(sid)?.apply { enabled = true } } catch (_: Throwable) {}
                try { if (NoiseSuppressor.isAvailable()) ns = NoiseSuppressor.create(sid)?.apply { enabled = true } } catch (_: Throwable) {}
                try { if (AutomaticGainControl.isAvailable()) agc = AutomaticGainControl.create(sid)?.apply { enabled = true } } catch (_: Throwable) {}

                audioRecord.startRecording()
                val pcm = ShortArray(chunkSamples)
                var seq = 0
                var savedBytes = 0L

                while (callAudioRunning.get() && callSessionGen.get() == gen && _activeCall.value.active) {
                    var filled = 0
                    while (filled < chunkSamples && callAudioRunning.get()) {
                        val n = audioRecord.read(pcm, filled, chunkSamples - filled)
                        if (n <= 0) break
                        filled += n
                    }
                    if (filled <= 0 || !callAudioRunning.get()) break
                    val st = _activeCall.value
                    if (st.isMuted) {
                        if (st.speakingLocal) _activeCall.update { it.copy(speakingLocal = false) }
                        continue
                    }

                    val rms = computeRms(pcm, filled)
                    val vadThreshold = if (st.lowDataMode) 290.0 else 115.0
                    val isSpeech = rms >= vadThreshold
                    if (st.speakingLocal != isSpeech) {
                        _activeCall.update { it.copy(speakingLocal = isSpeech) }
                    }

                    if (!isSpeech && st.lowDataMode) {
                        // DTX silence suppression saves full chunk bandwidth!
                        savedBytes += filled
                        val kb = (savedBytes / 1024L).toInt()
                        if (kb != st.bytesSavedKb) _activeCall.update { it.copy(bytesSavedKb = kb) }
                        continue
                    }

                    val encoded: ByteArray
                    val codecName: String
                    val outSr: Int
                    if (st.lowDataMode) {
                        // 2x decimated low-pass averaged 4 kHz u-law (~50% extra compression)
                        val half = filled / 2
                        encoded = ByteArray(half)
                        for (i in 0 until half) {
                            val avg = ((pcm[i * 2].toInt() + pcm[i * 2 + 1].toInt()) / 2).toShort()
                            encoded[i] = SipHdAudioEngine.linearToUlaw(avg)
                        }
                        codecName = "pcmu_ld"
                        outSr = 4000
                        savedBytes += (filled - half)
                        val kb = (savedBytes / 1024L).toInt()
                        if (kb != st.bytesSavedKb) _activeCall.update { it.copy(bytesSavedKb = kb) }
                    } else {
                        encoded = ByteArray(filled)
                        for (i in 0 until filled) {
                            encoded[i] = SipHdAudioEngine.linearToUlaw(pcm[i])
                        }
                        codecName = "pcmu"
                        outSr = 8000
                    }

                    seq++
                    val b64 = Base64.encodeToString(encoded, Base64.NO_WRAP)
                    val resp = postApi("tag_audio_push") {
                        put("call_id", callId)
                        put("seq", seq)
                        put("sample_rate", outSr)
                        put("codec", codecName)
                        put("audio_b64", b64)
                    }
                    if (resp != null && !resp.optBoolean("ok", true)) {
                        val s = resp.optString("status", "")
                        if (s == "ended" || s == "rejected") {
                            stopTagCallInternal()
                            break
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try { aec?.release() } catch (_: Throwable) {}
                try { ns?.release() } catch (_: Throwable) {}
                try { agc?.release() } catch (_: Throwable) {}
                try { audioRecord?.stop() } catch (_: Throwable) {}
                try { audioRecord?.release() } catch (_: Throwable) {}
            }
        }, "SC-TAG-TX").start()

        // Pull + Playback Thread
        Thread({
            var track: AudioTrack? = null
            try {
                track = createVoiceAudioTrack(8000)
                track?.play()
                var sinceSeq = 0
                while (callAudioRunning.get() && callSessionGen.get() == gen && _activeCall.value.active) {
                    val resp = postApi("tag_audio_pull") {
                        put("call_id", callId)
                        put("since_seq", sinceSeq)
                    }
                    if (resp != null) {
                        val status = resp.optString("status", "")
                        if (status == "ended" || status == "rejected") {
                            stopTagCallInternal()
                            break
                        }
                        val chunks = resp.optJSONArray("chunks")
                        var gotAudio = false
                        if (chunks != null && chunks.length() > 0) {
                            for (i in 0 until chunks.length()) {
                                val c = chunks.optJSONObject(i) ?: continue
                                val seq = c.optInt("seq", 0)
                                if (seq > sinceSeq) sinceSeq = seq
                                val codec = c.optString("codec", "pcmu")
                                val b64 = c.optString("audio_b64", "")
                                if (b64.isNotEmpty()) {
                                    val decoded = decodeUlawChunkTo8kPcm(b64, codec)
                                    if (decoded.isNotEmpty()) {
                                        gotAudio = true
                                        track?.write(decoded, 0, decoded.size)
                                    }
                                }
                            }
                        }
                        if (_activeCall.value.speakingRemote != gotAudio) {
                            _activeCall.update { it.copy(speakingRemote = gotAudio) }
                        }
                    }
                    try { Thread.sleep(160L) } catch (_: InterruptedException) { break }
                }
            } catch (_: Throwable) {
            } finally {
                try { track?.stop() } catch (_: Throwable) {}
                try { track?.release() } catch (_: Throwable) {}
            }
        }, "SC-TAG-RX").start()
    }

    // -------------------- Group Voice Rooms & Burnable Secret Rooms --------------------

    fun createRoomAsync(
        title: String,
        isBurnable: Boolean,
        pin: String,
        onDone: (Boolean, String) -> Unit
    ) {
        val cleanPin = pin.trim()
        if (isBurnable && !cleanPin.matches(Regex("^[0-9]{4,8}$"))) {
            onDone(false, "Burnable Secret Room requires a 4–8 digit PIN.")
            return
        }
        if (cleanPin.isNotEmpty() && !cleanPin.matches(Regex("^[0-9]{4,8}$"))) {
            onDone(false, "Room PIN must be 4–8 digits.")
            return
        }
        Thread({
            try {
                val resp = postApi("room_create") {
                    put("title", title.trim().ifEmpty { if (isBurnable) "Secret Burn Room" else "Group Voice Room" })
                    put("is_burnable", isBurnable)
                    put("pin", cleanPin)
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val r = resp.optJSONObject("room") ?: return@Thread
                    enterRoomInternal(r)
                    onDone(true, "Room ${r.optString("room_code")} created!")
                } else {
                    onDone(false, extractError(resp, "Could not create room."))
                }
            } catch (_: Throwable) {
                onDone(false, "Network error creating room.")
            }
        }, "SC-ROOM-NEW").start()
    }

    fun joinRoomAsync(roomCode: String, pin: String = "", onDone: (Boolean, String, String) -> Unit) {
        val cleanCode = roomCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        if (cleanCode.length !in 5..12) {
            onDone(false, "invalid", "Enter a valid 6-character room code.")
            return
        }
        Thread({
            try {
                val resp = postApi("room_join") {
                    put("room_code", cleanCode)
                    put("pin", pin.trim())
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val r = resp.optJSONObject("room") ?: return@Thread
                    enterRoomInternal(r)
                    onDone(true, "ok", "Joined room $cleanCode")
                } else {
                    val code = resp?.optString("code", "error").orEmpty()
                    onDone(false, code, extractError(resp, "Unable to join room."))
                }
            } catch (_: Throwable) {
                onDone(false, "network", "Network error joining room.")
            }
        }, "SC-ROOM-JOIN").start()
    }

    private fun enterRoomInternal(r: JSONObject) {
        if (_activeCall.value.active) endActiveTagCall()
        roomAudioRunning.set(false)
        val gen = roomSessionGen.incrementAndGet()
        val code = r.optString("room_code", "")
        val lowData = PrivacyLockStore.isLowDataMode(appContext)
        _activeRoom.value = ActiveRoomState(
            active = true,
            roomCode = code,
            title = r.optString("title", "Voice Room"),
            hostTag = r.optString("host_tag", ""),
            isHost = r.optBoolean("is_host", false),
            isBurnable = r.optBoolean("is_burnable", false),
            hasPin = r.optBoolean("has_pin", false),
            inviteUri = r.optString("invite_uri", QrCodeHelper.roomInviteUri(code)),
            isMuted = false,
            isSpeaker = true,
            lowDataMode = lowData,
            joinedAtMs = System.currentTimeMillis()
        )
        startRoomLoops(code, gen)
    }

    private fun startRoomLoops(roomCode: String, gen: Int) {
        roomAudioRunning.set(true)
        applySpeakerRouting(true)

        // State + Members + Live Chat Poll Thread
        Thread({
            var lastMsgId = 0L
            while (roomAudioRunning.get() && roomSessionGen.get() == gen && _activeRoom.value.active) {
                val cur = _activeRoom.value
                val resp = postApi("room_poll") {
                    put("room_code", roomCode)
                    put("since_msg_id", lastMsgId)
                    put("is_muted", cur.isMuted)
                    put("is_speaking", !cur.isMuted)
                }
                if (resp != null) {
                    if (resp.optBoolean("burned", false) || resp.optString("code") == "not_member") {
                        val wasBurn = _activeRoom.value.isBurnable
                        stopRoomInternal(
                            burnedNotice = if (wasBurn) "Secret Room burned & permanently deleted." else "Room closed."
                        )
                        onStatusMessage?.invoke(
                            if (wasBurn) "🔥 Secret room & all chat messages were permanently wiped." else "Voice room ended."
                        )
                        break
                    }
                    if (resp.optBoolean("ok", false)) {
                        val mArr = resp.optJSONArray("members")
                        val members = ArrayList<RoomMemberInfo>()
                        if (mArr != null) {
                            for (i in 0 until mArr.length()) {
                                val mo = mArr.optJSONObject(i) ?: continue
                                members.add(
                                    RoomMemberInfo(
                                        tagHandle = mo.optString("tag_handle", ""),
                                        displayName = mo.optString("display_name", ""),
                                        isMuted = mo.optBoolean("is_muted", false),
                                        isSpeaking = mo.optBoolean("is_speaking", false),
                                        isMe = mo.optBoolean("is_me", false),
                                        isHost = mo.optBoolean("is_host", false)
                                    )
                                )
                            }
                        }
                        val cArr = resp.optJSONArray("messages")
                        val added = ArrayList<CallLiveChatMessage>()
                        if (cArr != null) {
                            for (i in 0 until cArr.length()) {
                                val co = cArr.optJSONObject(i) ?: continue
                                val id = co.optLong("id", 0L)
                                if (id > lastMsgId) lastMsgId = id
                                added.add(
                                    CallLiveChatMessage(
                                        id = id,
                                        senderLabel = co.optString("sender_label", ""),
                                        isMe = co.optBoolean("is_me", false),
                                        body = co.optString("body", ""),
                                        createdAt = co.optLong("created_at", 0L)
                                    )
                                )
                            }
                        }
                        _activeRoom.update { st ->
                            val existingIds = st.messages.map { it.id }.toSet()
                            val uniqueNew = added.filter { it.id !in existingIds }
                            val incUnread = if (st.chatOpen) 0 else uniqueNew.count { !it.isMe }
                            st.copy(
                                members = members,
                                messages = if (uniqueNew.isEmpty()) st.messages else (st.messages + uniqueNew).takeLast(120),
                                unreadChatCount = if (st.chatOpen) 0 else (st.unreadChatCount + incUnread),
                                isHost = resp.optBoolean("is_host", st.isHost)
                            )
                        }
                    }
                }
                try { Thread.sleep(1500L) } catch (_: InterruptedException) { break }
            }
        }, "SC-ROOM-POLL").start()

        // Multi-Party Room Audio TX Thread
        Thread({
            var audioRecord: AudioRecord? = null
            try {
                if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    return@Thread
                }
                val sr = 8000
                val chunkSamples = 1920
                val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                    .coerceAtLeast(chunkSamples * 2)
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf * 2
                )
                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) return@Thread
                audioRecord.startRecording()
                val pcm = ShortArray(chunkSamples)
                var seq = 0
                while (roomAudioRunning.get() && roomSessionGen.get() == gen && _activeRoom.value.active) {
                    var filled = 0
                    while (filled < chunkSamples && roomAudioRunning.get()) {
                        val n = audioRecord.read(pcm, filled, chunkSamples - filled)
                        if (n <= 0) break
                        filled += n
                    }
                    val st = _activeRoom.value
                    if (filled <= 0 || st.isMuted) continue
                    val rms = computeRms(pcm, filled)
                    // Always gate silence in group rooms to prevent background noise buildup
                    if (rms < (if (st.lowDataMode) 310.0 else 170.0)) continue
                    val lowData = st.lowDataMode
                    val encoded = if (lowData) {
                        val half = filled / 2
                        ByteArray(half) { i ->
                            val avg = ((pcm[i * 2].toInt() + pcm[i * 2 + 1].toInt()) / 2).toShort()
                            SipHdAudioEngine.linearToUlaw(avg)
                        }
                    } else {
                        ByteArray(filled) { i -> SipHdAudioEngine.linearToUlaw(pcm[i]) }
                    }
                    seq++
                    val resp = postApi("room_audio_push") {
                        put("room_code", roomCode)
                        put("seq", seq)
                        put("sample_rate", if (lowData) 4000 else 8000)
                        put("codec", if (lowData) "pcmu_ld" else "pcmu")
                        put("audio_b64", Base64.encodeToString(encoded, Base64.NO_WRAP))
                    }
                    if (resp?.optBoolean("burned", false) == true) break
                }
            } catch (_: Throwable) {
            } finally {
                try { audioRecord?.stop() } catch (_: Throwable) {}
                try { audioRecord?.release() } catch (_: Throwable) {}
            }
        }, "SC-ROOM-TX").start()

        // Multi-Party Room Audio RX + Soft-Clipping Mixer Thread
        Thread({
            var track: AudioTrack? = null
            val sinceMap = ConcurrentHashMap<String, Int>()
            try {
                track = createVoiceAudioTrack(8000)
                track?.play()
                while (roomAudioRunning.get() && roomSessionGen.get() == gen && _activeRoom.value.active) {
                    val mapJson = JSONObject()
                    sinceMap.forEach { (k, v) -> mapJson.put(k, v) }
                    val resp = postApi("room_audio_pull") {
                        put("room_code", roomCode)
                        put("since_map", mapJson)
                    }
                    if (resp != null) {
                        if (resp.optBoolean("burned", false)) break
                        val arr = resp.optJSONArray("chunks")
                        if (arr != null && arr.length() > 0) {
                            val perSender = ArrayList<ShortArray>()
                            var maxLen = 0
                            for (i in 0 until arr.length()) {
                                val c = arr.optJSONObject(i) ?: continue
                                val tag = c.optString("sender_tag", "")
                                val seq = c.optInt("seq", 0)
                                val prev = sinceMap[tag] ?: 0
                                if (seq > prev) sinceMap[tag] = seq
                                val decoded = decodeUlawChunkTo8kPcm(c.optString("audio_b64", ""), c.optString("codec", "pcmu"))
                                if (decoded.isNotEmpty()) {
                                    perSender.add(decoded)
                                    if (decoded.size > maxLen) maxLen = decoded.size
                                }
                            }
                            if (perSender.size == 1) {
                                track?.write(perSender[0], 0, perSender[0].size)
                            } else if (perSender.size > 1 && maxLen > 0) {
                                // Soft-clipped multi-speaker mix
                                val mixed = ShortArray(maxLen)
                                for (idx in 0 until maxLen) {
                                    var sum = 0
                                    for (buf in perSender) {
                                        if (idx < buf.size) sum += buf[idx].toInt()
                                    }
                                    mixed[idx] = sum.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                                }
                                track?.write(mixed, 0, mixed.size)
                            }
                        }
                    }
                    try { Thread.sleep(210L) } catch (_: InterruptedException) { break }
                }
            } catch (_: Throwable) {
            } finally {
                try { track?.stop() } catch (_: Throwable) {}
                try { track?.release() } catch (_: Throwable) {}
            }
        }, "SC-ROOM-RX").start()
    }

    fun sendRoomChatMessage(body: String) {
        val code = _activeRoom.value.roomCode
        val clean = body.trim()
        if (code.isEmpty() || clean.isEmpty()) return
        Thread({
            try {
                val resp = postApi("room_chat_send") {
                    put("room_code", code)
                    put("body", clean)
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val msg = CallLiveChatMessage(
                        id = resp.optLong("id", System.currentTimeMillis()),
                        senderLabel = resp.optString("sender_label", "You"),
                        isMe = true,
                        body = clean,
                        createdAt = resp.optLong("created_at", System.currentTimeMillis() / 1000L)
                    )
                    _activeRoom.update { st ->
                        if (st.messages.any { it.id == msg.id }) st
                        else st.copy(messages = (st.messages + msg).takeLast(120))
                    }
                }
            } catch (_: Throwable) {}
        }, "SC-ROOM-CHAT").start()
    }

    fun toggleRoomMute() {
        _activeRoom.update { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleRoomSpeaker() {
        val next = !_activeRoom.value.isSpeaker
        _activeRoom.update { it.copy(isSpeaker = next) }
        applySpeakerRouting(next)
    }

    fun toggleRoomLowData() {
        val next = !_activeRoom.value.lowDataMode
        PrivacyLockStore.setLowDataMode(appContext, next)
        _activeRoom.update { it.copy(lowDataMode = next) }
    }

    fun setRoomChatOpen(open: Boolean) {
        _activeRoom.update { it.copy(chatOpen = open, unreadChatCount = if (open) 0 else it.unreadChatCount) }
    }

    fun leaveOrBurnRoom(burn: Boolean) {
        val cur = _activeRoom.value
        val code = cur.roomCode
        val wasBurnable = cur.isBurnable
        stopRoomInternal(null)
        if (code.isNotEmpty()) {
            Thread({
                try {
                    val resp = postApi(if (burn) "room_burn" else "room_leave") {
                        put("room_code", code)
                    }
                    val wiped = burn || (resp?.optBoolean("burned", false) == true)
                    if (wiped && wasBurnable) {
                        onStatusMessage?.invoke("🔥 Secret room $code & all messages permanently burned!")
                    } else if (burn) {
                        onStatusMessage?.invoke("Room $code closed & wiped.")
                    }
                } catch (_: Throwable) {}
            }, "SC-ROOM-LEAVE").start()
        }
    }

    private fun stopRoomInternal(burnedNotice: String?) {
        roomSessionGen.incrementAndGet()
        roomAudioRunning.set(false)
        _activeRoom.value = ActiveRoomState(burnedNotice = burnedNotice)
        resetAudioRouting()
    }

    fun clearBurnedNotice() {
        _activeRoom.update { it.copy(burnedNotice = null) }
    }

    // -------------------- In-Call Live Text Chat (SIP & @Tag Calls) --------------------

    fun buildSipChatChannelKey(mySip: String, peerSip: String): String {
        val a = mySip.trim().lowercase().substringBefore('@').replace(Regex("[^a-z0-9._-]"), "")
        val b = peerSip.trim().lowercase().substringBefore('@').replace(Regex("[^a-z0-9._-]"), "")
        val pair = listOf(a.ifEmpty { deviceId.take(8) }, b.ifEmpty { "peer" }).sorted()
        return "sip:${pair[0]}_${pair[1]}"
    }

    fun startInCallChatPolling(channelKey: String) {
        val cleanKey = channelKey.trim()
        if (cleanKey.isEmpty()) return
        if (inCallChatRunning.get() && activeChatChannelKey == cleanKey) return
        activeChatChannelKey = cleanKey
        lastInCallChatId = 0L
        _inCallChatMessages.value = emptyList()
        _inCallChatUnread.value = 0
        inCallChatRunning.set(true)
        val gen = chatSessionGen.incrementAndGet()

        Thread({
            while (inCallChatRunning.get() && chatSessionGen.get() == gen) {
                val resp = postApi("incall_chat_poll") {
                    put("channel_key", cleanKey)
                    put("since_id", lastInCallChatId)
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val arr = resp.optJSONArray("messages")
                    if (arr != null && arr.length() > 0) {
                        val added = ArrayList<CallLiveChatMessage>()
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val id = o.optLong("id", 0L)
                            if (id > lastInCallChatId) lastInCallChatId = id
                            added.add(
                                CallLiveChatMessage(
                                    id = id,
                                    senderLabel = o.optString("sender_label", ""),
                                    isMe = o.optBoolean("is_me", false),
                                    body = o.optString("body", ""),
                                    createdAt = o.optLong("created_at", 0L)
                                )
                            )
                        }
                        val existing = _inCallChatMessages.value.map { it.id }.toSet()
                        val unique = added.filter { it.id !in existing }
                        if (unique.isNotEmpty()) {
                            _inCallChatMessages.update { (it + unique).takeLast(120) }
                            if (!inCallChatDrawerVisible) {
                                val inc = unique.count { !it.isMe }
                                if (inc > 0) _inCallChatUnread.update { it + inc }
                            }
                        }
                    }
                }
                try { Thread.sleep(1600L) } catch (_: InterruptedException) { break }
            }
        }, "SC-INCALL-CHAT").start()
    }

    fun setInCallChatVisible(visible: Boolean) {
        inCallChatDrawerVisible = visible
        if (visible) _inCallChatUnread.value = 0
    }

    fun sendInCallChatMessage(body: String, senderLabel: String = "") {
        val clean = body.trim()
        val key = activeChatChannelKey
        if (clean.isEmpty() || key.isEmpty()) return
        Thread({
            try {
                val resp = postApi("incall_chat_send") {
                    put("channel_key", key)
                    put("body", clean)
                    if (senderLabel.isNotBlank()) put("sender_label", senderLabel.trim())
                }
                if (resp != null && resp.optBoolean("ok", false)) {
                    val msg = CallLiveChatMessage(
                        id = resp.optLong("id", System.currentTimeMillis()),
                        senderLabel = resp.optString("sender_label", senderLabel.ifBlank { "You" }),
                        isMe = true,
                        body = clean,
                        createdAt = resp.optLong("created_at", System.currentTimeMillis() / 1000L)
                    )
                    _inCallChatMessages.update { list ->
                        if (list.any { it.id == msg.id }) list else (list + msg).takeLast(120)
                    }
                }
            } catch (_: Throwable) {}
        }, "SC-INCALL-SEND").start()
    }

    fun stopInCallChatPolling() {
        chatSessionGen.incrementAndGet()
        inCallChatRunning.set(false)
        activeChatChannelKey = ""
        inCallChatDrawerVisible = false
        _inCallChatMessages.value = emptyList()
        _inCallChatUnread.value = 0
    }

    // -------------------- Audio DSP Helpers --------------------

    private fun computeRms(samples: ShortArray, count: Int): Double {
        if (count <= 0) return 0.0
        var sumSq = 0.0
        for (i in 0 until count) {
            val v = samples[i].toDouble()
            sumSq += v * v
        }
        return kotlin.math.sqrt(sumSq / count)
    }

    private fun ulawByteToLinear(u: Byte): Short {
        val x = u.toInt().inv() and 0xFF
        val sign = x and 0x80
        val exp = (x shr 4) and 0x07
        val mant = x and 0x0F
        var v = ((mant shl 3) + 0x84) shl exp
        v -= 0x84
        return (if (sign != 0) -v else v).toShort()
    }

    private fun decodeUlawChunkTo8kPcm(b64: String, codec: String): ShortArray {
        return try {
            val raw = Base64.decode(b64, Base64.DEFAULT)
            if (raw.isEmpty()) return ShortArray(0)
            if (codec == "pcmu_ld") {
                // Linearly interpolate 4 kHz back up to 8 kHz for smooth voice playback
                val out = ShortArray(raw.size * 2)
                for (i in raw.indices) {
                    val s0 = ulawByteToLinear(raw[i]).toInt()
                    val s1 = if (i + 1 < raw.size) ulawByteToLinear(raw[i + 1]).toInt() else s0
                    out[i * 2] = s0.toShort()
                    out[i * 2 + 1] = ((s0 + s1) / 2).toShort()
                }
                out
            } else {
                ShortArray(raw.size) { i -> ulawByteToLinear(raw[i]) }
            }
        } catch (_: Throwable) {
            ShortArray(0)
        }
    }

    private fun createVoiceAudioTrack(sampleRate: Int): AudioTrack? {
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3840)
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 3)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            null
        }
    }

    private fun applySpeakerRouting(speakerOn: Boolean) {
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                else android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                val dev = am.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (dev != null) am.setCommunicationDevice(dev)
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = speakerOn
            }
        } catch (_: Throwable) {}
    }

    private fun resetAudioRouting() {
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            am.mode = AudioManager.MODE_NORMAL
        } catch (_: Throwable) {}
    }

    fun release() {
        endActiveTagCall()
        leaveOrBurnRoom(burn = false)
        stopInCallChatPolling()
    }

    companion object {
        @Volatile private var lastBgAlertedCallId: String = ""

        @JvmStatic
        fun pollIncomingTagCallInBackground(context: Context) {
            if (PrivacyLockStore.getCachedTagHandle(context).isEmpty()) return
            if (!IPDialRemoteConfigManager.hasRawNetworkTransport(context)) return
            var conn: HttpURLConnection? = null
            try {
                val devId = IPDialFeatureStore.getDeviceId(context).trim()
                if (devId.isEmpty()) return
                val payload = JSONObject().apply {
                    put("action", "tag_call_poll")
                    put("device_id", devId)
                }
                val url = URL(IPDialRemoteConfigManager.API_URL)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 4500
                    readTimeout = 4500
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("User-Agent", "SalamCaller/4.1 Android")
                }
                val bytes = payload.toString().toByteArray(Charsets.UTF_8)
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
                if (conn.responseCode !in 200..299) return
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
                if (!text.startsWith("{")) return
                val obj = JSONObject(text)
                if (!obj.optBoolean("ok", false)) return
                val inc = obj.optJSONObject("incoming_call")
                if (inc != null) {
                    val cid = inc.optString("call_id", "")
                    val cTag = inc.optString("caller_tag", "")
                    val cDisp = inc.optString("caller_display", "@$cTag")
                    val lowData = inc.optBoolean("low_data", false)
                    if (cid.isNotEmpty() && cid != lastBgAlertedCallId
                        && !PrivacyLockStore.getLocalBlockedTags(context).contains(cTag.lowercase())
                    ) {
                        lastBgAlertedCallId = cid
                        IPDialCallNotificationManager.showIncomingTagCallNotification(
                            context, cid, cTag, cDisp, lowData
                        )
                        try {
                            IPDialSoundManager.startIncomingRingtone(context)
                        } catch (_: Throwable) {}
                    }
                } else if (lastBgAlertedCallId.isNotEmpty()) {
                    lastBgAlertedCallId = ""
                    IPDialCallNotificationManager.cancelIncomingTagCallNotification(context)
                }
            } catch (_: Throwable) {
            } finally {
                try { conn?.disconnect() } catch (_: Throwable) {}
            }
        }
    }
}
