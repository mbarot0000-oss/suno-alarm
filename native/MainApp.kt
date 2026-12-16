package com.nbproject.sunoalarm

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var audio: AudioController
    private var resumeTick by mutableIntStateOf(0)
    private var stopTick by mutableIntStateOf(0)
    private var lastBackMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audio = AudioController(applicationContext)
        applyBars(PrefsStore.loadSettings(this).theme == "ceramic")

        setContent {
            SunoAlarmApp(
                audio = audio,
                resumeTick = resumeTick,
                stopTick = stopTick,
                onThemeChange = ::applyBars,
                onExitRequest = {
                    val now = System.currentTimeMillis()
                    if (now - lastBackMs < 1800L) {
                        moveTaskToBack(true)
                    } else {
                        lastBackMs = now
                        Toast.makeText(this, "Press back again to exit", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }

    private fun applyBars(isCeramic: Boolean) {
        val style = if (isCeramic) {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    override fun onStop() {
        audio.stopPreview()
        stopTick++
        super.onStop()
    }

    override fun onDestroy() {
        audio.release()
        super.onDestroy()
    }
}

private data class ConfirmReq(
    val title: String,
    val message: String,
    val label: String = "Delete",
    val onConfirm: () -> Unit
)

private data class PresetRowItem(
    val id: String,
    val title: String,
    val text: String,
    val hour24: Int,
    val minute: Int,
    val days: List<Int>,
    val isCustom: Boolean
)

@Composable
private fun SunoAlarmApp(
    audio: AudioController,
    resumeTick: Int,
    stopTick: Int,
    onThemeChange: (Boolean) -> Unit,
    onExitRequest: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(PrefsStore.loadSettings(ctx)) }
    var alarms by remember { mutableStateOf(PrefsStore.loadAlarms(ctx)) }
    var customAudios by remember { mutableStateOf(PrefsStore.loadCustomAudios(ctx)) }
    var customPresets by remember { mutableStateOf(PrefsStore.loadCustomPresets(ctx)) }
    var systemTones by remember { mutableStateOf<List<SystemTone>>(emptyList()) }
    var perms by remember { mutableStateOf(PermUtils.check(ctx)) }

    var activeTab by remember { mutableIntStateOf(0) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var playingKey by remember { mutableStateOf("") }

    var editorDraft by remember { mutableStateOf<AlarmItem?>(null) }
    var editorIsNew by remember { mutableStateOf(true) }
    var isRecording by remember { mutableStateOf(false) }
    var recStartMs by remember { mutableLongStateOf(0L) }
    var recSeconds by remember { mutableIntStateOf(0) }

    var stLang by remember { mutableStateOf(settings.defaultLang) }
    var stMsg by remember { mutableStateOf(langOf(settings.defaultLang).sample) }
    var stRate by remember { mutableFloatStateOf(0.95f) }
    var stPitch by remember { mutableFloatStateOf(1.0f) }
    var stSpeakTime by remember { mutableStateOf(true) }

    var settingsSheet by remember { mutableStateOf("") }
    var showPresetDialog by remember { mutableStateOf(false) }
    var confirmReq by remember { mutableStateOf<ConfirmReq?>(null) }

    var toastMsg by remember { mutableStateOf<String?>(null) }
    var toastId by remember { mutableIntStateOf(0) }
    var toastDurationMs by remember { mutableLongStateOf(2400L) }

    var askedNotif by remember { mutableStateOf(false) }
    var askedMic by remember { mutableStateOf(false) }
    var pendingSpeechCb by remember { mutableStateOf<((List<String>) -> Unit)?>(null) }
    var pendingMicRecord by remember { mutableStateOf(false) }

    fun showToast(msg: String, long: Boolean = false) {
        toastDurationMs = if (long) 4200L else 2400L
        toastMsg = msg
        toastId++
    }

    fun stopPreview() {
        playingKey = ""
        audio.stopPreview()
    }

    fun previewTone(key: String, soundId: String, voiceClipId: String) {
        if (playingKey == key) {
            stopPreview()
            return
        }
        playingKey = key
        audio.previewTone(soundId, voiceClipId) {
            if (playingKey == key) playingKey = ""
        }
    }

    fun previewTts(key: String, text: String, lang: String, rate: Float, pitch: Float) {
        if (playingKey == key) {
            stopPreview()
            return
        }
        if (text.trim().isEmpty()) {
            showToast("Enter a message first")
            return
        }
        playingKey = key
        audio.previewTts(text, lang, rate, pitch) {
            if (playingKey == key) playingKey = ""
        }
    }

    fun saveAlarms(next: List<AlarmItem>) {
        alarms = next
        PrefsStore.saveAlarms(ctx, next)
        AlarmScheduler.rescheduleAll(ctx)
    }

    fun updateSettings(reschedule: Boolean = false, transform: (AppSettings) -> AppSettings) {
        val next = transform(settings)
        settings = next
        PrefsStore.saveSettings(ctx, next)
        if (reschedule) AlarmScheduler.rescheduleAll(ctx)
    }

    fun loadTones() {
        scope.launch {
            systemTones = withContext(Dispatchers.IO) { ToneRepo.getSystemAlarmTones(ctx) }
        }
    }

    fun refreshStateFromSystem() {
        perms = PermUtils.check(ctx)
        val fired = PrefsStore.consumeFiredOneTimeIds(ctx)
        if (fired.isNotEmpty()) {
            var changed = false
            val next = alarms.map { a ->
                if (fired.contains(a.id) && a.enabled) {
                    changed = true
                    a.copy(enabled = false)
                } else a
            }
            if (changed) {
                alarms = next
                PrefsStore.saveAlarms(ctx, next)
            }
        }
    }

    fun startRecNow(alarmId: String) {
        stopPreview()
        if (audio.startRecording(alarmId)) {
            recStartMs = System.currentTimeMillis()
            recSeconds = 0
            isRecording = true
            PermUtils.haptic(ctx, "medium")
        } else {
            showToast("Could not start recording")
        }
    }

    fun stopRecNow(save: Boolean) {
        isRecording = false
        val saved = audio.stopRecording(save)
        val d = editorDraft ?: return
        if (save && saved) {
            editorDraft = d.copy(hasVoiceClip = true)
            if (!editorIsNew) {
                saveAlarms(alarms.map { if (it.id == d.id) it.copy(hasVoiceClip = true) else it })
            }
            showToast("Voice clip saved")
        } else if (save) {
            showToast("Recording too short")
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        perms = PermUtils.check(ctx)
        if (pendingMicRecord) {
            pendingMicRecord = false
            val d = editorDraft
            if (perms.microphone && d != null) startRecNow(d.id)
            else showToast("Microphone permission required")
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val cb = pendingSpeechCb
        pendingSpeechCb = null
        if (res.resultCode == Activity.RESULT_OK) {
            val list = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.distinct()
                .orEmpty()
            if (list.isNotEmpty()) cb?.invoke(list)
            else showToast("Could not catch that, try again")
        } else if (res.resultCode != Activity.RESULT_CANCELED) {
            showToast("Voice input failed, try again")
        }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showToast("Importing audio...")
        scope.launch {
            val imported = withContext(Dispatchers.IO) { ToneRepo.importCustomAudio(ctx, uri) }
            if (imported != null) {
                val next = listOf(imported) + customAudios
                customAudios = next
                PrefsStore.saveCustomAudios(ctx, next)
                editorDraft = editorDraft?.copy(sound = imported.id)
                showToast("Added: ${imported.name}")
            } else {
                showToast("Import failed (max 25 MB)")
            }
        }
    }

    fun launchSpeechResults(
        lang: String,
        prompt: String,
        maxResults: Int = 5,
        onResults: (List<String>) -> Unit
    ) {
        stopPreview()
        val code = lang.ifBlank { settings.defaultLang }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, code)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, code)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, maxResults.coerceIn(1, 5))
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2000L)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        }
        pendingSpeechCb = onResults
        runCatching { speechLauncher.launch(intent) }.onFailure {
            pendingSpeechCb = null
            showToast("Speech recognition unavailable")
        }
    }

    fun launchSpeech(lang: String, prompt: String, onText: (String) -> Unit) {
        launchSpeechResults(lang, prompt, maxResults = 3) { results ->
            results.firstOrNull()?.let(onText)
        }
    }

    fun openNewAlarm(
        title: String = "",
        message: String = "",
        lang: String = settings.defaultLang,
        hour24: Int? = null,
        minute: Int? = null,
        days: List<Int> = emptyList(),
        rate: Float = 0.95f,
        pitch: Float = 1.0f,
        speakTime: Boolean = true,
        useVoiceClip: Boolean = false
    ) {
        stopPreview()
        val cal = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
        editorIsNew = true
        editorDraft = AlarmItem(
            id = uid("alm"),
            title = title,
            message = message,
            lang = lang,
            hour24 = hour24 ?: cal.get(Calendar.HOUR_OF_DAY),
            minute = minute ?: cal.get(Calendar.MINUTE),
            days = days,
            enabled = true,
            sound = "sys:default",
            useVoiceClip = useVoiceClip,
            hasVoiceClip = false,
            rate = rate,
            pitch = pitch,
            snoozeMin = settings.snoozeMin,
            dismissMode = "slide",
            vibratePattern = "heartbeat",
            fadeInSec = settings.fadeInSec,
            speakTime = speakTime,
            speakPrefix = langOf(lang).prefix,
            alarmMode = "default"
        )
    }

    fun openEditAlarm(item: AlarmItem) {
        stopPreview()
        editorIsNew = false
        editorDraft = item
    }

    fun closeEditor(saved: Boolean) {
        stopPreview()
        if (isRecording) {
            isRecording = false
            audio.stopRecording(false)
        }
        val d = editorDraft
        if (!saved && editorIsNew && d != null && d.hasVoiceClip) {
            ToneRepo.deleteVoiceClips(ctx, d.id)
        }
        editorDraft = null
    }

    fun saveEditor() {
        var d = editorDraft ?: return
        if (isRecording) {
            isRecording = false
            if (audio.stopRecording(true)) d = d.copy(hasVoiceClip = true)
        }
        if (d.useVoiceClip && !d.hasVoiceClip) {
            showToast("Record a voice clip first")
            return
        }
        val clean = d.copy(
            title = d.title.trim().ifEmpty { if (d.useVoiceClip) "Voice alarm" else "Alarm" },
            message = d.message.trim(),
            speakPrefix = d.speakPrefix.trim(),
            enabled = true
        )
        val next = if (editorIsNew) alarms + clean else alarms.map { if (it.id == clean.id) clean else it }
        saveAlarms(next)
        PermUtils.haptic(ctx, "medium")
        val ms = TimeUtils.nextTriggerMs(clean.hour24, clean.minute, clean.days)
        closeEditor(saved = true)
        showToast("Alarm set ${TimeUtils.formatCountdown(ms)}")
    }

    LaunchedEffect(Unit) {
        loadTones()
        AlarmScheduler.rescheduleAll(ctx)
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LaunchedEffect(settings.theme) { onThemeChange(settings.theme == "ceramic") }
    LaunchedEffect(resumeTick) { refreshStateFromSystem() }
    LaunchedEffect(stopTick) { playingKey = "" }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            val sec = ((System.currentTimeMillis() - recStartMs) / 1000L).toInt()
            recSeconds = sec.coerceIn(0, 30)
            if (sec >= 30) {
                stopRecNow(save = true)
                break
            }
            delay(250L)
        }
    }

    LaunchedEffect(toastId) {
        if (toastMsg != null) {
            delay(toastDurationMs)
            toastMsg = null
        }
    }

    BackHandler(enabled = editorDraft == null) {
        when {
            confirmReq != null -> confirmReq = null
            showPresetDialog -> showPresetDialog = false
            settingsSheet.isNotEmpty() -> settingsSheet = ""
            activeTab != 0 -> {
                stopPreview()
                activeTab = 0
            }
            else -> onExitRequest()
        }
    }

    SunoTheme(isCeramic = settings.theme == "ceramic") {
        val c = Suno.colors
        Box(modifier = Modifier.fillMaxSize().background(c.bg)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    Crossfade(targetState = activeTab, animationSpec = tween(140), label = "tab") { tab ->
                        when (tab) {
                            0 -> AlarmsTab(
                                alarms = alarms,
                                settings = settings,
                                perms = perms,
                                systemTones = systemTones,
                                customAudios = customAudios,
                                nowMs = nowMs,
                                onCycleMode = {
                                    val idx = MODE_OPTS.indexOfFirst { it.first == settings.mode }.coerceAtLeast(0)
                                    val next = MODE_OPTS[(idx + 1) % MODE_OPTS.size]
                                    updateSettings(reschedule = true) { it.copy(mode = next.first) }
                                    PermUtils.haptic(ctx, "tick")
                                    showToast("Mode: ${next.second}")
                                },
                                onToggleTheme = {
                                    updateSettings { it.copy(theme = if (it.theme == "ceramic") "dark" else "ceramic") }
                                    PermUtils.haptic(ctx, "tick")
                                },
                                onFixPerms = {
                                    stopPreview()
                                    activeTab = 2
                                },
                                onToggleAlarm = { item ->
                                    val on = !item.enabled
                                    saveAlarms(alarms.map { if (it.id == item.id) it.copy(enabled = on) else it })
                                    PermUtils.haptic(ctx, "medium")
                                    if (on) {
                                        val ms = TimeUtils.nextTriggerMs(item.hour24, item.minute, item.days)
                                        showToast("Rings ${TimeUtils.formatCountdown(ms)}")
                                    }
                                },
                                onEditAlarm = ::openEditAlarm
                            )
                            1 -> VoiceStudioTab(
                                lang = stLang,
                                message = stMsg,
                                rate = stRate,
                                pitch = stPitch,
                                speakTime = stSpeakTime,
                                alarms = alarms,
                                customPresets = customPresets,
                                customAudios = customAudios,
                                playingKey = playingKey,
                                onLangChange = { code ->
                                    val oldSample = langOf(stLang).sample
                                    stLang = code
                                    if (stMsg.isBlank() || stMsg.trim() == oldSample) {
                                        stMsg = langOf(code).sample
                                    }
                                },
                                onMsgChange = { stMsg = it },
                                onRateChange = { stRate = it },
                                onPitchChange = { stPitch = it },
                                onSpeakTimeChange = { stSpeakTime = it },
                                onDictate = {
                                    val hint = when (stLang) {
                                        "gu-IN" -> "Gujarati · તમારો મેસેજ બોલો..."
                                        "en-IN" -> "English · Speak your message..."
                                        else -> "Hindi · अपना मैसेज बोलें..."
                                    }
                                    launchSpeech(stLang, hint) { stMsg = it }
                                },
                                onPreviewStudio = {
                                    val msg = stMsg.trim()
                                    val full = if (stSpeakTime && msg.isNotEmpty()) {
                                        val sep = if (stLang == "en-IN") " " else ", "
                                        val end = if (stLang == "hi-IN") "। " else ". "
                                        "${langOf(stLang).prefix}$sep${TimeUtils.formatShortTime(stLang)}$end$msg"
                                    } else msg
                                    previewTts("studio_tts", full, stLang, stRate, stPitch)
                                },
                                onSetFromStudio = {
                                    val msg = stMsg.trim()
                                    openNewAlarm(
                                        title = msg.take(30).ifEmpty { "Voice alarm" },
                                        message = msg,
                                        lang = stLang,
                                        rate = stRate,
                                        pitch = stPitch,
                                        speakTime = stSpeakTime
                                    )
                                },
                                onNewPreset = { showPresetDialog = true },
                                onPlayPreset = { p -> previewTts("pr_${p.id}", p.text, stLang, stRate, stPitch) },
                                onUsePreset = { p ->
                                    openNewAlarm(
                                        title = p.title,
                                        message = p.text,
                                        lang = stLang,
                                        hour24 = p.hour24,
                                        minute = p.minute,
                                        days = p.days
                                    )
                                },
                                onDeletePreset = { id ->
                                    val next = customPresets.filterNot { it.id == id }
                                    customPresets = next
                                    PrefsStore.saveCustomPresets(ctx, next)
                                    showToast("Preset deleted")
                                },
                                onRecordNew = { openNewAlarm(title = "My voice alarm", useVoiceClip = true) },
                                onPlayClip = { id -> previewTone("vc_$id", "", id) },
                                onEditAlarm = ::openEditAlarm,
                                onDeleteClip = { id ->
                                    confirmReq = ConfirmReq("Delete voice clip", "Remove this recorded clip from its alarm?") {
                                        stopPreview()
                                        ToneRepo.deleteVoiceClips(ctx, id)
                                        saveAlarms(alarms.map { if (it.id == id) it.copy(hasVoiceClip = false, useVoiceClip = false) else it })
                                        showToast("Voice clip deleted")
                                    }
                                },
                                onImportAudio = { audioPicker.launch(arrayOf("audio/*")) },
                                onPlayAudio = { id -> previewTone("ca_$id", id, "") },
                                onDeleteAudio = { id ->
                                    confirmReq = ConfirmReq("Delete custom audio", "Alarms using this tone will switch back to Default Alarm.") {
                                        stopPreview()
                                        ToneRepo.deleteCustomAudio(ctx, id)
                                        val nextAud = customAudios.filterNot { it.id == id }
                                        customAudios = nextAud
                                        PrefsStore.saveCustomAudios(ctx, nextAud)
                                        saveAlarms(alarms.map { if (it.sound == id) it.copy(sound = "sys:default") else it })
                                        showToast("Audio removed")
                                    }
                                }
                            )
                            else -> SettingsTab(
                                settings = settings,
                                perms = perms,
                                onSetTheme = { t ->
                                    updateSettings { it.copy(theme = t) }
                                    PermUtils.haptic(ctx, "tick")
                                },
                                onOpenSheet = { settingsSheet = it },
                                onRefreshPerms = {
                                    perms = PermUtils.check(ctx)
                                    showToast("Permissions checked")
                                },
                                onPermAction = { type ->
                                    when (type) {
                                        "notifications" -> {
                                            if (Build.VERSION.SDK_INT >= 33 && !askedNotif) {
                                                askedNotif = true
                                                permLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                                            } else PermUtils.openSetting(ctx, "notifications")
                                        }
                                        "microphone" -> {
                                            if (!askedMic) {
                                                askedMic = true
                                                permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                            } else PermUtils.openSetting(ctx, "app")
                                        }
                                        else -> PermUtils.openSetting(ctx, type)
                                    }
                                },
                                onOpenPrivacy = {
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APP_PRIVACY_URL)))
                                    }.onFailure { showToast("Could not open link") }
                                }
                            )
                        }
                    }
                }
                SunoBottomBar(
                    activeTab = activeTab,
                    onSelect = { tab ->
                        stopPreview()
                        activeTab = tab
                        if (tab == 2) perms = PermUtils.check(ctx)
                    }
                )
            }

            if (activeTab == 0 && editorDraft == null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 20.dp, bottom = 78.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SunoIconCircle(
                        icon = Icons.Rounded.Mic,
                        contentDescription = "Voice alarm",
                        size = 48.dp,
                        iconSize = 21.dp,
                        onClick = {
                            PermUtils.haptic(ctx, "light")
                            val hint = when (settings.defaultLang) {
                                "gu-IN" -> "Gujarati · જેમ કે: 8 વાગીને 15 મિનિટે મારા જમવાનો ટાઈમ છે"
                                "en-IN" -> "English · e.g. 8:15 it is my dinner time"
                                else -> "Hindi · जैसे: 8 बजकर 15 मिनट पर मेरा खाने का टाइम है"
                            }
                            launchSpeechResults(settings.defaultLang, hint, maxResults = 5) { candidates ->
                                val parsed = VoiceParser.parseBest(candidates, settings.defaultLang)
                                val heard = parsed.rawText.ifBlank { candidates.first() }.take(52)
                                openNewAlarm(
                                    title = parsed.title.ifBlank { "Alarm" },
                                    message = parsed.message,
                                    lang = parsed.lang,
                                    hour24 = parsed.hour24,
                                    minute = parsed.minute
                                )
                                if (parsed.hasTime) {
                                    showToast("Heard: \"$heard\"", long = true)
                                } else {
                                    showToast("Time not detected — check wheel. Heard: \"$heard\"", long = true)
                                }
                            }
                        }
                    )
                    SunoIconCircle(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add alarm",
                        size = 56.dp,
                        iconSize = 28.dp,
                        accent = true,
                        onClick = {
                            PermUtils.haptic(ctx, "light")
                            openNewAlarm()
                        }
                    )
                }
            }

            val draft = editorDraft
            if (draft != null) {
                AlarmEditorOverlay(
                    draft = draft,
                    isNew = editorIsNew,
                    systemTones = systemTones,
                    customAudios = customAudios,
                    playingKey = playingKey,
                    isRecording = isRecording,
                    recSeconds = recSeconds,
                    onDraftChange = { editorDraft = it },
                    onCancel = { closeEditor(saved = false) },
                    onSave = ::saveEditor,
                    onDelete = {
                        val id = draft.id
                        confirmReq = ConfirmReq("Delete alarm", "This alarm and any recorded clip will be removed.") {
                            ToneRepo.deleteVoiceClips(ctx, id)
                            saveAlarms(alarms.filterNot { it.id == id })
                            closeEditor(saved = true)
                            showToast("Alarm deleted")
                        }
                    },
                    onTest = {
                        if (draft.useVoiceClip && !draft.hasVoiceClip) {
                            showToast("Record a voice clip first")
                        } else {
                            stopPreview()
                            val ready = draft.copy(
                                title = draft.title.trim().ifEmpty { "Alarm" },
                                message = draft.message.trim().ifEmpty { langOf(draft.lang).sample }
                            )
                            AlarmScheduler.launchTestAlarm(ctx, RingPayload.fromAlarm(ready, settings, 98_999, isTest = true))
                        }
                    },
                    onPreviewTts = ::previewTts,
                    onPreviewTone = ::previewTone,
                    onDictateMsg = {
                        val hint = when (draft.lang) {
                            "gu-IN" -> "Gujarati · અલાર્મ મેસેજ બોલો..."
                            "en-IN" -> "English · Speak your alarm message..."
                            else -> "Hindi · अलार्म मैसेज बोलें..."
                        }
                        launchSpeech(draft.lang, hint) { txt ->
                            editorDraft = editorDraft?.copy(message = txt)
                        }
                    },
                    onToggleRec = {
                        if (isRecording) {
                            stopRecNow(save = true)
                        } else {
                            val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (ok) startRecNow(draft.id)
                            else {
                                pendingMicRecord = true
                                askedMic = true
                                permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            }
                        }
                    },
                    onDeleteRec = {
                        stopPreview()
                        ToneRepo.deleteVoiceClips(ctx, draft.id)
                        editorDraft = draft.copy(hasVoiceClip = false)
                        if (!editorIsNew) {
                            saveAlarms(alarms.map { if (it.id == draft.id) it.copy(hasVoiceClip = false, useVoiceClip = false) else it })
                        }
                        showToast("Clip deleted")
                    },
                    onImportAudio = { audioPicker.launch(arrayOf("audio/*")) },
                    onStopPreview = ::stopPreview,
                    onRefreshTones = ::loadTones
                )
            }

            SunoToast(
                message = toastMsg,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 78.dp)
            )
        }

        when (settingsSheet) {
            "mode" -> SunoOptionSheet("Alarm mode", MODE_OPTS.map { SheetOption(it.first, it.second) }, settings.mode, { v -> updateSettings(true) { it.copy(mode = v) } }) { settingsSheet = "" }
            "lang" -> SunoOptionSheet(
                "Default language",
                LANG_OPTIONS.map { SheetOption(it.code, it.label) },
                settings.defaultLang,
                { v ->
                    val oldSample = langOf(stLang).sample
                    stLang = v
                    if (stMsg.isBlank() || stMsg.trim() == oldSample) stMsg = langOf(v).sample
                    updateSettings { it.copy(defaultLang = v) }
                }
            ) { settingsSheet = "" }
            "snooze" -> SunoOptionSheet("Snooze duration", SNOOZE_OPTS, settings.snoozeMin, { v -> updateSettings(true) { it.copy(snoozeMin = v) } }) { settingsSheet = "" }
            "fade" -> SunoOptionSheet("Volume fade-in", FADE_OPTS, settings.fadeInSec, { v -> updateSettings(true) { it.copy(fadeInSec = v) } }) { settingsSheet = "" }
            "auto" -> SunoOptionSheet("Auto-stop ringing", AUTO_STOP_OPTS, settings.autoStopMin, { v -> updateSettings(true) { it.copy(autoStopMin = v) } }) { settingsSheet = "" }
            "vol" -> SunoOptionSheet("Volume buttons", VOL_KEY_OPTS, settings.volumeKeyAction, { v -> updateSettings { it.copy(volumeKeyAction = v) } }) { settingsSheet = "" }
        }

        if (showPresetDialog) {
            NewPresetDialog(
                initialMsg = stMsg.trim(),
                onSave = { title, msg ->
                    val next = listOf(VoicePreset(uid("pr"), title, msg)) + customPresets
                    customPresets = next
                    PrefsStore.saveCustomPresets(ctx, next)
                    showPresetDialog = false
                    showToast("Preset saved")
                },
                onDismiss = { showPresetDialog = false }
            )
        }

        confirmReq?.let { req ->
            SunoConfirmDialog(
                title = req.title,
                message = req.message,
                confirmLabel = req.label,
                onConfirm = req.onConfirm,
                onDismiss = { confirmReq = null }
            )
        }
    }
}

@Composable
private fun AlarmsTab(
    alarms: List<AlarmItem>,
    settings: AppSettings,
    perms: PermStatus,
    systemTones: List<SystemTone>,
    customAudios: List<CustomAudio>,
    nowMs: Long,
    onCycleMode: () -> Unit,
    onToggleTheme: () -> Unit,
    onFixPerms: () -> Unit,
    onToggleAlarm: (AlarmItem) -> Unit,
    onEditAlarm: (AlarmItem) -> Unit
) {
    val c = Suno.colors
    val scroll = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scroll.value > 12 } }
    val sorted = remember(alarms) { alarms.sortedBy { it.hour24 * 60 + it.minute } }

    val cal = remember(nowMs / 1000L) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val (hh, mm, ap) = TimeUtils.fmt12(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    val dateStr = remember(cal.get(Calendar.DAY_OF_YEAR), cal.get(Calendar.YEAR)) {
        SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(Date(nowMs))
    }

    val nextPair = remember(alarms, nowMs / 15_000L) {
        alarms.filter { it.enabled }
            .map { it to TimeUtils.nextTriggerMs(it.hour24, it.minute, it.days) }
            .filter { it.second > 0L }
            .minByOrNull { it.second }
    }

    val dotColor = when (settings.mode) {
        "silent" -> c.danger
        "vibrate" -> c.warn
        "sound" -> c.accent
        else -> c.ok
    }

    Column(Modifier.fillMaxSize()) {
        SunoTopHeader("Alarms", isScrolled = isScrolled, compact = true) {
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(c.well)
                    .clickable(onClick = onCycleMode)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
                Text(labelOfMode(settings.mode), color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
            SunoIconCircle(
                icon = if (c.isLight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                contentDescription = "Theme",
                size = 34.dp,
                iconSize = 17.dp,
                onClick = onToggleTheme
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
        ) {
            // Open live clock directly on the canvas (no card or border)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "$hh:$mm",
                        color = c.clock,
                        fontSize = 70.sp,
                        lineHeight = 70.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-2.6).sp,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = ap,
                        color = c.textSub,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 11.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(text = dateStr, color = c.textSub, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                if (nextPair != null) {
                    val nt = TimeUtils.fmt12(nextPair.first.hour24, nextPair.first.minute)
                    val title = nextPair.first.title.ifBlank { "Alarm" }
                    Text(
                        text = "Rings ${TimeUtils.formatCountdown(nextPair.second)} · ${nt.first}:${nt.second} ${nt.third}",
                        color = c.accent,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (title.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = title,
                            color = c.textMuted,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "All alarms are off",
                        color = c.textMuted,
                        fontSize = 13.5.sp
                    )
                }
            }

            if (perms.missingCritical) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.warnSoft)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = c.warn, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Allow permissions so alarms ring on time",
                        color = c.text,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Fix",
                        color = c.warn,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onFixPerms)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            if (sorted.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileCard(RoundedCornerShape(22.dp), elevation = 1.dp)
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Alarm, null, tint = c.textMuted, modifier = Modifier.size(34.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No alarms", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap + to add a talking alarm or use the mic.",
                        color = c.textSub,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sorted.forEach { item ->
                        AlarmRowCard(
                            alarm = item,
                            toneName = ToneRepo.toneLabel(item.sound, systemTones, customAudios),
                            nowMs = nowMs,
                            onToggle = { onToggleAlarm(item) },
                            onClick = { onEditAlarm(item) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(98.dp))
        }
    }
}

@Composable
private fun AlarmRowCard(
    alarm: AlarmItem,
    toneName: String,
    nowMs: Long,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val c = Suno.colors
    val on = alarm.enabled
    val (hh, mm, ap) = TimeUtils.fmt12(alarm.hour24, alarm.minute)
    val inText = remember(on, alarm.hour24, alarm.minute, alarm.days, nowMs / 30_000L) {
        if (!on) null
        else TimeUtils.nextTriggerMs(alarm.hour24, alarm.minute, alarm.days)
            .takeIf { it > 0L }?.let(TimeUtils::formatCountdown)
    }
    val meta = buildList {
        add(TimeUtils.repeatLabel(alarm.days))
        add(if (alarm.useVoiceClip && alarm.hasVoiceClip) "My voice" else toneName)
        if (alarm.dismissMode != "slide") add(labelOfDismiss(alarm.dismissMode))
        if (alarm.alarmMode != "default" && alarm.alarmMode != "normal") add(labelOfMode(alarm.alarmMode))
    }.joinToString(" · ")

    val displayTitle = alarm.title.ifBlank { "Alarm" }
    val subMsg = when {
        alarm.useVoiceClip && alarm.hasVoiceClip -> "Personal voice clip"
        alarm.message.isNotBlank() -> {
            val tNorm = displayTitle.trim().trimEnd('.', '।', '!', '?')
            val mNorm = alarm.message.trim().trimEnd('.', '।', '!', '?')
            if (mNorm.isEmpty() || mNorm.equals(tNorm, ignoreCase = true)) "" else alarm.message.trim()
        }
        alarm.speakTime -> "Speaks current time"
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactileCard(RoundedCornerShape(22.dp), elevation = if (on) 1.dp else 0.dp)
            .clickable(remember { MutableInteractionSource() }, ripple(color = c.text.copy(alpha = 0.10f)), onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "$hh:$mm",
                    color = if (on) c.text else c.textSub,
                    fontSize = 38.sp,
                    lineHeight = 38.sp,
                    fontWeight = if (on) FontWeight.Normal else FontWeight.Light,
                    letterSpacing = (-1.3).sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = ap,
                    color = if (on) c.textSub else c.textMuted,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
                if (inText != null) {
                    Text(
                        text = inText,
                        color = c.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 5.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = displayTitle,
                color = if (on) c.text else c.textSub,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subMsg.isNotEmpty()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subMsg,
                    color = if (on) c.textSub else c.textMuted,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                color = c.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        SunoSwitch(checked = on, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun VoiceStudioTab(
    lang: String,
    message: String,
    rate: Float,
    pitch: Float,
    speakTime: Boolean,
    alarms: List<AlarmItem>,
    customPresets: List<VoicePreset>,
    customAudios: List<CustomAudio>,
    playingKey: String,
    onLangChange: (String) -> Unit,
    onMsgChange: (String) -> Unit,
    onRateChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeakTimeChange: (Boolean) -> Unit,
    onDictate: () -> Unit,
    onPreviewStudio: () -> Unit,
    onSetFromStudio: () -> Unit,
    onNewPreset: () -> Unit,
    onPlayPreset: (PresetRowItem) -> Unit,
    onUsePreset: (PresetRowItem) -> Unit,
    onDeletePreset: (String) -> Unit,
    onRecordNew: () -> Unit,
    onPlayClip: (String) -> Unit,
    onEditAlarm: (AlarmItem) -> Unit,
    onDeleteClip: (String) -> Unit,
    onImportAudio: () -> Unit,
    onPlayAudio: (String) -> Unit,
    onDeleteAudio: (String) -> Unit
) {
    val c = Suno.colors
    val scroll = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scroll.value > 10 } }
    val hdrAlpha by remember { derivedStateOf { ((scroll.value - 45f) / 55f).coerceIn(0f, 1f) } }

    val presets = remember(customPresets, lang) {
        customPresets.map { PresetRowItem(it.id, it.title, it.message, it.hour24, it.minute, it.days, true) } +
            DEFAULT_PRESETS.map { PresetRowItem(it.id, it.title, it.messages[lang] ?: it.messages["hi-IN"].orEmpty(), it.hour24, it.minute, it.days, false) }
    }
    val clips = remember(alarms) { alarms.filter { it.hasVoiceClip } }

    Column(Modifier.fillMaxSize()) {
        SunoTopHeader("Voice", isScrolled = isScrolled, compact = true, titleAlpha = hdrAlpha)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
        ) {
            SunoLargeTitle("Voice", scroll.value)

            SunoSegmented(
                options = LANG_OPTIONS.map { it.code to it.label },
                selected = lang,
                onSelect = onLangChange
            )
            Spacer(Modifier.height(14.dp))

            SunoTextField(
                value = message,
                onValueChange = onMsgChange,
                placeholder = "Type a message to preview or tap mic...",
                singleLine = false,
                minLines = 3,
                maxChars = 260,
                containerColor = c.surface,
                trailing = {
                    SunoIconCircle(Icons.Rounded.Mic, "Speak", size = 34.dp, iconSize = 18.dp, onClick = onDictate)
                }
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SunoSoftButton(
                    text = if (playingKey == "studio_tts") "Stop" else "Preview",
                    icon = if (playingKey == "studio_tts") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    onClick = onPreviewStudio,
                    modifier = Modifier.weight(1f)
                )
                SunoPrimaryButton(
                    text = "Set alarm",
                    onClick = onSetFromStudio,
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                )
            }

            SunoSectionHeader("Voice tuning")
            SunoGroup(elevation = 1.dp) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    SunoSlider(
                        label = "Speed",
                        valueText = String.format(Locale.US, "%.2fx", rate),
                        value = rate,
                        valueRange = 0.6f..1.4f,
                        onValueChange = { onRateChange((it * 20).roundToInt() / 20f) },
                        steps = 15
                    )
                }
                SunoDivider()
                Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    SunoSlider(
                        label = "Pitch",
                        valueText = String.format(Locale.US, "%.2f", pitch),
                        value = pitch,
                        valueRange = 0.7f..1.35f,
                        onValueChange = { onPitchChange((it * 20).roundToInt() / 20f) },
                        steps = 12
                    )
                }
                SunoDivider()
                SunoRow(
                    title = "Speak current time",
                    subtitle = "Announce time before message",
                    trailingContent = { SunoSwitch(speakTime, onSpeakTimeChange) }
                )
            }

            SunoSectionHeader("Voice routines", actionLabel = "New", onAction = onNewPreset)
            SunoGroup(elevation = 1.dp) {
                presets.forEachIndexed { idx, p ->
                    val t = TimeUtils.fmt12(p.hour24, p.minute)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SunoIconCircle(
                            icon = if (playingKey == "pr_${p.id}") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            size = 36.dp,
                            iconSize = 18.dp,
                            active = playingKey == "pr_${p.id}",
                            onClick = { onPlayPreset(p) }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title, color = c.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(1.dp))
                            Text("${t.first}:${t.second} ${t.third} · ${p.text}", color = c.textSub, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(8.dp))
                        SunoSoftButton("Use", tinted = true, compact = true, onClick = { onUsePreset(p) })
                        if (p.isCustom) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Rounded.DeleteOutline, "Delete", tint = c.textMuted,
                                modifier = Modifier.size(30.dp).clip(CircleShape).clickable { onDeletePreset(p.id) }.padding(5.dp)
                            )
                        }
                    }
                    if (idx < presets.lastIndex) SunoDivider(startIndent = 62.dp)
                }
            }

            SunoSectionHeader("Personal voice clips", actionLabel = "Record", onAction = onRecordNew)
            SunoGroup(elevation = 1.dp) {
                if (clips.isEmpty()) {
                    SunoRow(title = "No voice clips yet", subtitle = "Tap Record to create an alarm in your voice")
                } else {
                    clips.forEachIndexed { idx, a ->
                        val t = TimeUtils.fmt12(a.hour24, a.minute)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(remember { MutableInteractionSource() }, ripple(color = c.text.copy(alpha = 0.10f))) { onEditAlarm(a) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SunoIconCircle(
                                icon = if (playingKey == "vc_${a.id}") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                size = 36.dp,
                                iconSize = 18.dp,
                                active = playingKey == "vc_${a.id}",
                                onClick = { onPlayClip(a.id) }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.title.ifBlank { "Voice alarm" }, color = c.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(1.dp))
                                Text("${t.first}:${t.second} ${t.third} · ${if (a.useVoiceClip) "Active" else "Saved"}", color = c.textSub, fontSize = 12.5.sp)
                            }
                            Icon(
                                Icons.Rounded.DeleteOutline, "Delete", tint = c.textMuted,
                                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onDeleteClip(a.id) }.padding(6.dp)
                            )
                        }
                        if (idx < clips.lastIndex) SunoDivider(startIndent = 62.dp)
                    }
                }
            }

            SunoSectionHeader("Custom audio", actionLabel = "Import", onAction = onImportAudio)
            SunoGroup(elevation = 1.dp) {
                if (customAudios.isEmpty()) {
                    SunoRow(title = "No custom audio yet", subtitle = "Import MP3, M4A, OGG or WAV from your phone")
                } else {
                    customAudios.forEachIndexed { idx, ca ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SunoIconCircle(
                                icon = if (playingKey == "ca_${ca.id}") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                size = 36.dp,
                                iconSize = 18.dp,
                                active = playingKey == "ca_${ca.id}",
                                onClick = { onPlayAudio(ca.id) }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ca.name, color = c.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(1.dp))
                                Text(ca.ext.uppercase(Locale.ROOT), color = c.textSub, fontSize = 12.5.sp)
                            }
                            Icon(
                                Icons.Rounded.DeleteOutline, "Delete", tint = c.textMuted,
                                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onDeleteAudio(ca.id) }.padding(6.dp)
                            )
                        }
                        if (idx < customAudios.lastIndex) SunoDivider(startIndent = 62.dp)
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SettingsTab(
    settings: AppSettings,
    perms: PermStatus,
    onSetTheme: (String) -> Unit,
    onOpenSheet: (String) -> Unit,
    onRefreshPerms: () -> Unit,
    onPermAction: (String) -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val c = Suno.colors
    val scroll = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scroll.value > 10 } }
    val hdrAlpha by remember { derivedStateOf { ((scroll.value - 45f) / 55f).coerceIn(0f, 1f) } }

    Column(Modifier.fillMaxSize()) {
        SunoTopHeader("Settings", isScrolled = isScrolled, compact = true, titleAlpha = hdrAlpha)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
        ) {
            SunoLargeTitle("Settings", scroll.value)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemeSwatchCard("Dark", "Pure black", selected = settings.theme != "ceramic", dark = true, modifier = Modifier.weight(1f)) { onSetTheme("dark") }
                ThemeSwatchCard("Ceramic", "Warm light", selected = settings.theme == "ceramic", dark = false, modifier = Modifier.weight(1f)) { onSetTheme("ceramic") }
            }

            SunoSectionHeader("Alarm defaults")
            SunoGroup(elevation = 1.dp) {
                SunoRow(title = "Alarm mode", trailingText = labelOfMode(settings.mode), showChevron = true, onClick = { onOpenSheet("mode") })
                SunoDivider()
                SunoRow(title = "Default language", trailingText = langOf(settings.defaultLang).label, showChevron = true, onClick = { onOpenSheet("lang") })
                SunoDivider()
                SunoRow(title = "Snooze duration", trailingText = "${settings.snoozeMin} min", showChevron = true, onClick = { onOpenSheet("snooze") })
                SunoDivider()
                SunoRow(title = "Volume fade-in", trailingText = if (settings.fadeInSec == 0) "Off" else "${settings.fadeInSec} sec", showChevron = true, onClick = { onOpenSheet("fade") })
                SunoDivider()
                SunoRow(title = "Auto-stop ringing", trailingText = "${settings.autoStopMin} min", showChevron = true, onClick = { onOpenSheet("auto") })
                SunoDivider()
                SunoRow(title = "Volume buttons", trailingText = labelOfVolKey(settings.volumeKeyAction), showChevron = true, onClick = { onOpenSheet("vol") })
            }

            SunoSectionHeader("Permissions", actionLabel = "Refresh", onAction = onRefreshPerms)
            SunoGroup(elevation = 1.dp) {
                val rows = listOf(
                    Triple("notifications", "Notifications", "Show active alarms") to perms.notifications,
                    Triple("exactAlarm", "Exact alarms", "Ring at the exact minute") to perms.exactAlarm,
                    Triple("fullScreen", "Lock screen display", "Show alarm over locked phone") to perms.fullScreenIntent,
                    Triple("battery", "Battery unrestricted", "Prevent background stops") to perms.batteryUnrestricted,
                    Triple("microphone", "Microphone", "Voice recording and commands") to perms.microphone
                )
                rows.forEachIndexed { idx, (info, ok) ->
                    SunoRow(
                        title = info.second,
                        subtitle = info.third,
                        leadingIcon = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        leadingTint = if (ok) c.ok else c.warn,
                        leadingBg = Color.Transparent,
                        trailingContent = {
                            if (ok) SunoBadge("Ready", tint = c.ok, bg = Color.Transparent)
                            else SunoSoftButton("Allow", tinted = true, compact = true, onClick = { onPermAction(info.first) })
                        }
                    )
                    if (idx < rows.lastIndex) SunoDivider(startIndent = 51.dp)
                }
            }

            SunoSectionHeader("Voice & privacy")
            SunoGroup(elevation = 1.dp) {
                SunoRow(
                    title = "Offline voice data",
                    subtitle = "Download Hindi or Gujarati TTS voices",
                    leadingIcon = Icons.Rounded.RecordVoiceOver,
                    leadingTint = c.textSub,
                    leadingBg = Color.Transparent,
                    showChevron = true,
                    onClick = { onPermAction("tts") }
                )
                SunoDivider(startIndent = 51.dp)
                SunoRow(
                    title = "Privacy policy",
                    leadingIcon = Icons.Rounded.PrivacyTip,
                    leadingTint = c.textSub,
                    leadingBg = Color.Transparent,
                    showChevron = true,
                    onClick = onOpenPrivacy
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = Suno.colors
    val shape = RoundedCornerShape(20.dp)
    val outerBg = if (dark) Color(0xFF000000) else Color(0xFFF4F3EF)
    val cardBg = if (dark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)
    val barColor = if (dark) Color(0xFFFFFFFF) else Color(0xFF111113)
    val dotColor = if (dark) Color(0xFF2F80FF) else Color(0xFF1A6BFF)

    Column(
        modifier = modifier
            .tactileCard(shape = shape, elevation = 1.dp)
            .then(if (selected) Modifier.border(1.8.dp, c.accent, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(outerBg)
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(cardBg)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(Modifier.width(34.dp).height(5.dp).clip(CircleShape).background(barColor))
                    Box(Modifier.size(width = 16.dp, height = 10.dp).clip(CircleShape).background(dotColor))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(title, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                Text(subtitle, color = c.textSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, null, tint = c.accent, modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun NewPresetDialog(
    initialMsg: String,
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = Suno.colors
    var title by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf(initialMsg) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(if (c.isLight) Color.White else Color(0xFF1C1C1E))
                .padding(22.dp)
        ) {
            Text("Save voice preset", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            SunoTextField(title, { title = it }, "Preset title", maxChars = 40)
            Spacer(Modifier.height(10.dp))
            SunoTextField(msg, { msg = it }, "Message to speak...", singleLine = false, minLines = 3, maxChars = 220)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SunoSoftButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
                SunoPrimaryButton(
                    text = "Save",
                    height = 48.dp,
                    enabled = title.trim().isNotEmpty() && msg.trim().isNotEmpty(),
                    onClick = { onSave(title.trim(), msg.trim()) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
