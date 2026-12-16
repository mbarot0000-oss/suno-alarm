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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

    var askedNotif by remember { mutableStateOf(false) }
    var askedMic by remember { mutableStateOf(false) }
    var pendingSpeechCb by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var pendingMicRecord by remember { mutableStateOf(false) }

    fun showToast(msg: String) {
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
            if (perms.microphone && d != null) {
                startRecNow(d.id)
            } else {
                showToast("Microphone permission required")
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val cb = pendingSpeechCb
        pendingSpeechCb = null
        if (res.resultCode == Activity.RESULT_OK) {
            val txt = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()?.trim().orEmpty()
            if (txt.isNotEmpty()) cb?.invoke(txt)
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

    fun launchSpeech(lang: String, prompt: String, onText: (String) -> Unit) {
        stopPreview()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        pendingSpeechCb = onText
        runCatching { speechLauncher.launch(intent) }.onFailure {
            pendingSpeechCb = null
            showToast("Speech recognition unavailable")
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
            title = d.title.trim().ifEmpty { if (d.useVoiceClip) "Voice Alarm" else "Alarm" },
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

    LaunchedEffect(settings.theme) {
        onThemeChange(settings.theme == "ceramic")
    }

    LaunchedEffect(resumeTick) {
        refreshStateFromSystem()
    }

    LaunchedEffect(stopTick) {
        playingKey = ""
    }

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
            delay(2400L)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    when (activeTab) {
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
                                launchSpeech(stLang, "Speak your message...") { stMsg = it }
                            },
                            onPreviewStudio = {
                                val msg = stMsg.trim()
                                val full = if (stSpeakTime && msg.isNotEmpty()) {
                                    "${langOf(stLang).prefix}. ${TimeUtils.formatShortTime(stLang)}. $msg"
                                } else msg
                                previewTts("studio_tts", full, stLang, stRate, stPitch)
                            },
                            onSetFromStudio = {
                                val msg = stMsg.trim()
                                openNewAlarm(
                                    title = msg.take(30).ifEmpty { "Voice Alarm" },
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
                            onRecordNew = { openNewAlarm(title = "My Voice Alarm", useVoiceClip = true) },
                            onPlayClip = { id -> previewTone("vc_$id", "", id) },
                            onEditAlarm = ::openEditAlarm,
                            onDeleteClip = { id ->
                                confirmReq = ConfirmReq("Delete Voice Clip", "Remove this recorded clip from its alarm?") {
                                    stopPreview()
                                    ToneRepo.deleteVoiceClips(ctx, id)
                                    saveAlarms(alarms.map { if (it.id == id) it.copy(hasVoiceClip = false, useVoiceClip = false) else it })
                                    showToast("Voice clip deleted")
                                }
                            },
                            onImportAudio = { audioPicker.launch(arrayOf("audio/*")) },
                            onPlayAudio = { id -> previewTone("ca_$id", id, "") },
                            onDeleteAudio = { id ->
                                confirmReq = ConfirmReq("Delete Custom Audio", "Alarms using this tone will switch back to Default Alarm.") {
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
                            },
                            onTestAlarm = {
                                stopPreview()
                                val lang = langOf(settings.defaultLang)
                                val cal = Calendar.getInstance()
                                AlarmScheduler.launchTestAlarm(
                                    ctx,
                                    RingPayload(
                                        id = "test_alarm",
                                        title = "Test Alarm",
                                        message = lang.sample,
                                        lang = lang.code,
                                        sound = "sys:default",
                                        snoozeMin = settings.snoozeMin,
                                        fadeInSec = settings.fadeInSec.coerceIn(0, 4),
                                        speakTime = true,
                                        speakPrefix = lang.prefix,
                                        autoStopMin = 2,
                                        alarmMode = settings.mode,
                                        hour24 = cal.get(Calendar.HOUR_OF_DAY),
                                        minute = cal.get(Calendar.MINUTE),
                                        isTest = true
                                    )
                                )
                            }
                        )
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
                        .padding(end = 18.dp, bottom = 80.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SunoIconCircle(
                        icon = Icons.Rounded.Mic,
                        contentDescription = "Voice alarm",
                        size = 50.dp,
                        iconSize = 22.dp,
                        shape = RoundedCornerShape(16.dp),
                        onClick = {
                            PermUtils.haptic(ctx, "light")
                            launchSpeech(settings.defaultLang, "e.g. Subah 7 baje dawai leni hai") { txt ->
                                val parsed = VoiceParser.parse(txt)
                                openNewAlarm(
                                    title = parsed.message.take(32),
                                    message = parsed.message,
                                    lang = settings.defaultLang,
                                    hour24 = parsed.hour24,
                                    minute = parsed.minute
                                )
                            }
                        }
                    )
                    SunoIconCircle(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add alarm",
                        size = 58.dp,
                        iconSize = 28.dp,
                        accent = true,
                        shape = RoundedCornerShape(19.dp),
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
                        confirmReq = ConfirmReq("Delete Alarm", "This alarm and any recorded clip will be removed.") {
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
                                title = draft.title.trim().ifEmpty { "Test Alarm" },
                                message = draft.message.trim().ifEmpty { langOf(draft.lang).sample }
                            )
                            AlarmScheduler.launchTestAlarm(ctx, RingPayload.fromAlarm(ready, settings, 98_999, isTest = true))
                        }
                    },
                    onPreviewTts = ::previewTts,
                    onPreviewTone = ::previewTone,
                    onDictateMsg = {
                        launchSpeech(draft.lang, "Speak your alarm message...") { txt ->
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
                    .padding(horizontal = 24.dp, vertical = 82.dp)
            )
        }

        when (settingsSheet) {
            "mode" -> SunoOptionSheet("Global Alarm Mode", MODE_OPTS.map { SheetOption(it.first, it.second) }, settings.mode, { v -> updateSettings(true) { it.copy(mode = v) } }) { settingsSheet = "" }
            "lang" -> SunoOptionSheet("Default Language", LANG_OPTIONS.map { SheetOption(it.code, it.label) }, settings.defaultLang, { v -> stLang = v; updateSettings { it.copy(defaultLang = v) } }) { settingsSheet = "" }
            "snooze" -> SunoOptionSheet("Default Snooze", SNOOZE_OPTS, settings.snoozeMin, { v -> updateSettings(true) { it.copy(snoozeMin = v) } }) { settingsSheet = "" }
            "fade" -> SunoOptionSheet("Volume Fade-In", FADE_OPTS, settings.fadeInSec, { v -> updateSettings(true) { it.copy(fadeInSec = v) } }) { settingsSheet = "" }
            "auto" -> SunoOptionSheet("Auto-Stop Ringing", AUTO_STOP_OPTS, settings.autoStopMin, { v -> updateSettings(true) { it.copy(autoStopMin = v) } }) { settingsSheet = "" }
            "vol" -> SunoOptionSheet("Volume Buttons", VOL_KEY_OPTS, settings.volumeKeyAction, { v -> updateSettings { it.copy(volumeKeyAction = v) } }) { settingsSheet = "" }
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
    val isScrolled by remember { derivedStateOf { scroll.value > 8 } }
    val sorted = remember(alarms) { alarms.sortedBy { it.hour24 * 60 + it.minute } }

    val cal = remember(nowMs / 1000L) { Calendar.getInstance().apply { timeInMillis = nowMs } }
    val (hh, mm, ap) = TimeUtils.fmt12(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    val sec = cal.get(Calendar.SECOND).toString().padStart(2, '0')
    val dateStr = remember(cal.get(Calendar.DAY_OF_YEAR)) {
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
        SunoTopHeader("Alarms", isScrolled = isScrolled) {
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .tactileCard(shape = CircleShape, elevation = 3.dp)
                    .clickable(onClick = onCycleMode)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                Text(labelOfMode(settings.mode), color = c.text, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
            SunoIconCircle(
                icon = if (c.isLight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                contentDescription = "Theme",
                size = 36.dp,
                iconSize = 18.dp,
                onClick = onToggleTheme
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            // Open tactile hero clock card (no nested bordered box)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactileCard(shape = RoundedCornerShape(26.dp), elevation = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = 240.dp, height = 140.dp)
                        .background(
                            Brush.radialGradient(
                                listOf(c.accent.copy(alpha = if (c.isLight) 0.08f else 0.14f), Color.Transparent)
                            )
                        )
                )
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 14.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "$hh:$mm",
                            color = c.clock,
                            fontSize = 62.sp,
                            lineHeight = 62.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-2.2).sp,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Column(Modifier.padding(bottom = 8.dp)) {
                            Text(sec, color = c.textMuted, fontSize = 14.sp, fontWeight = FontWeight.Medium, style = TextStyle(fontFeatureSettings = "tnum"))
                            Text(ap, color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(dateStr, color = c.textSub, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(18.dp))
                    SunoDivider(startIndent = 0.dp)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (nextPair != null) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = if (nextPair != null) c.accent else c.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            val lbl = if (nextPair != null) {
                                val nt = TimeUtils.fmt12(nextPair.first.hour24, nextPair.first.minute)
                                "${nt.first}:${nt.second} ${nt.third} · ${nextPair.first.title.ifBlank { "Alarm" }}"
                            } else "No active alarm"
                            Text(lbl, color = if (nextPair != null) c.text else c.textSub, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (nextPair != null) TimeUtils.formatCountdown(nextPair.second) else "All off",
                            color = if (nextPair != null) c.accent else c.textMuted,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }

            if (perms.missingCritical) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.warnSoft)
                        .border(0.8.dp, c.warn.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, null, tint = c.warn, modifier = Modifier.size(20.dp))
                    Text("Allow permissions so alarms ring on time", color = c.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    SunoSoftButton("Fix", tinted = true, compact = true, onClick = onFixPerms)
                }
            }

            SunoSectionHeader(if (sorted.size == 1) "1 Alarm" else "${sorted.size} Alarms")

            if (sorted.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileCard(shape = RoundedCornerShape(22.dp), elevation = 3.dp)
                        .padding(horizontal = 24.dp, vertical = 38.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Alarm, null, tint = c.textMuted, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("No alarms yet", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap + to add a talking alarm or use the mic.", color = c.textSub, fontSize = 13.sp, textAlign = TextAlign.Center)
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

            Spacer(Modifier.height(100.dp))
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
    val (hh, mm, ap) = TimeUtils.fmt12(alarm.hour24, alarm.minute)
    val inText = remember(alarm.enabled, alarm.hour24, alarm.minute, alarm.days, nowMs / 30_000L) {
        if (!alarm.enabled) null
        else TimeUtils.nextTriggerMs(alarm.hour24, alarm.minute, alarm.days)
            .takeIf { it > 0L }?.let(TimeUtils::formatCountdown)
    }
    val meta = buildList {
        add(TimeUtils.repeatLabel(alarm.days))
        add(if (alarm.useVoiceClip && alarm.hasVoiceClip) "My Voice" else toneName)
        if (alarm.dismissMode != "slide") add(labelOfDismiss(alarm.dismissMode))
        if (alarm.alarmMode != "default" && alarm.alarmMode != "normal") add(labelOfMode(alarm.alarmMode))
    }.joinToString("  ·  ")

    val subMsg = when {
        alarm.useVoiceClip && alarm.hasVoiceClip -> "Personal voice clip"
        alarm.message.isNotBlank() -> alarm.message
        alarm.speakTime -> "Speaks current time"
        else -> ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (alarm.enabled) 1f else 0.62f)
            .tactileCard(shape = RoundedCornerShape(22.dp), elevation = if (alarm.enabled) 5.dp else 2.dp)
            .clickable(remember { MutableInteractionSource() }, ripple(color = c.text.copy(alpha = 0.12f)), onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "$hh:$mm",
                    color = c.text,
                    fontSize = 36.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.2).sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(ap, color = c.accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                if (inText != null) {
                    Text(inText, color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 4.dp, bottom = 5.dp), maxLines = 1)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(alarm.title.ifBlank { "Alarm" }, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subMsg.isNotEmpty()) {
                Spacer(Modifier.height(1.dp))
                Text(subMsg, color = c.textSub, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(6.dp))
            Text(meta, color = c.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        SunoSwitch(checked = alarm.enabled, onCheckedChange = { onToggle() })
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
    val isScrolled by remember { derivedStateOf { scroll.value > 8 } }

    val presets = remember(customPresets, lang) {
        customPresets.map { PresetRowItem(it.id, it.title, it.message, it.hour24, it.minute, it.days, true) } +
            DEFAULT_PRESETS.map { PresetRowItem(it.id, it.title, it.messages[lang] ?: it.messages["hi-IN"].orEmpty(), it.hour24, it.minute, it.days, false) }
    }
    val clips = remember(alarms) { alarms.filter { it.hasVoiceClip } }

    Column(Modifier.fillMaxSize()) {
        SunoTopHeader("Voice Studio", isScrolled = isScrolled)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(6.dp))
            SunoGroup(elevation = 5.dp) {
                Column(Modifier.padding(14.dp)) {
                    SunoSegmented(
                        options = LANG_OPTIONS.map { it.code to it.label },
                        selected = lang,
                        onSelect = onLangChange
                    )
                    Spacer(Modifier.height(12.dp))
                    SunoTextField(
                        value = message,
                        onValueChange = onMsgChange,
                        placeholder = "Type message to preview or tap mic...",
                        singleLine = false,
                        minLines = 3,
                        maxChars = 260,
                        trailing = {
                            SunoIconCircle(Icons.Rounded.Mic, "Speak", size = 36.dp, iconSize = 18.dp, onClick = onDictate)
                        }
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        SunoSlider("Speed", String.format(Locale.US, "%.2fx", rate), rate, 0.6f..1.4f, { onRateChange((it * 20).roundToInt() / 20f) }, Modifier.weight(1f), steps = 15)
                        SunoSlider("Pitch", String.format(Locale.US, "%.2f", pitch), pitch, 0.7f..1.35f, { onPitchChange((it * 20).roundToInt() / 20f) }, Modifier.weight(1f), steps = 12)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SunoSoftButton(
                            text = if (playingKey == "studio_tts") "Stop" else "Preview",
                            icon = if (playingKey == "studio_tts") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            onClick = onPreviewStudio,
                            modifier = Modifier.weight(1f)
                        )
                        SunoPrimaryButton("Set Alarm", onClick = onSetFromStudio, height = 48.dp, modifier = Modifier.weight(1f))
                    }
                }
                SunoDivider()
                SunoRow(
                    title = "Speak Current Time",
                    subtitle = "Announce time before message",
                    trailingContent = { SunoSwitch(speakTime, onSpeakTimeChange) }
                )
            }

            SunoSectionHeader("Voice Routines", actionLabel = "+ New", onAction = onNewPreset)
            SunoGroup {
                presets.forEachIndexed { idx, p ->
                    val t = TimeUtils.fmt12(p.hour24, p.minute)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SunoIconCircle(
                            icon = if (playingKey == "pr_${p.id}") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = "Play",
                            size = 38.dp,
                            iconSize = 18.dp,
                            active = playingKey == "pr_${p.id}",
                            onClick = { onPlayPreset(p) }
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.title, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${t.first}:${t.second} ${t.third} · ${p.text}", color = c.textSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                    if (idx < presets.lastIndex) SunoDivider(startIndent = 64.dp)
                }
            }

            SunoSectionHeader("Personal Voice Clips", actionLabel = "Record", onAction = onRecordNew)
            SunoGroup {
                if (clips.isEmpty()) {
                    SunoRow("No voice clips yet", subtitle = "Tap Record to create an alarm in your voice")
                } else {
                    clips.forEachIndexed { idx, a ->
                        val t = TimeUtils.fmt12(a.hour24, a.minute)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onEditAlarm(a) }.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SunoIconCircle(
                                icon = if (playingKey == "vc_${a.id}") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                size = 38.dp,
                                iconSize = 18.dp,
                                active = playingKey == "vc_${a.id}",
                                onClick = { onPlayClip(a.id) }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.title.ifBlank { "Voice Alarm" }, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${t.first}:${t.second} ${t.third} · ${if (a.useVoiceClip) "Active" else "Saved"}", color = c.textSub, fontSize = 12.sp)
                            }
                            Icon(
                                Icons.Rounded.DeleteOutline, "Delete", tint = c.textMuted,
                                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onDeleteClip(a.id) }.padding(6.dp)
                            )
                        }
                        if (idx < clips.lastIndex) SunoDivider(startIndent = 64.dp)
                    }
                }
            }

            SunoSectionHeader("Custom Audio", actionLabel = "+ Import", onAction = onImportAudio)
            SunoGroup {
                if (customAudios.isEmpty()) {
                    SunoRow("No custom audio yet", subtitle = "Import MP3, M4A, OGG or WAV from your phone")
                } else {
                    customAudios.forEachIndexed { idx, ca ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SunoIconCircle(
                                icon = if (playingKey == "ca_${ca.id}") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = "Play",
                                size = 38.dp,
                                iconSize = 18.dp,
                                active = playingKey == "ca_${ca.id}",
                                onClick = { onPlayAudio(ca.id) }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ca.name, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(ca.ext.uppercase(Locale.ROOT), color = c.textSub, fontSize = 12.sp)
                            }
                            Icon(
                                Icons.Rounded.DeleteOutline, "Delete", tint = c.textMuted,
                                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onDeleteAudio(ca.id) }.padding(6.dp)
                            )
                        }
                        if (idx < customAudios.lastIndex) SunoDivider(startIndent = 64.dp)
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
    onOpenPrivacy: () -> Unit,
    onTestAlarm: () -> Unit
) {
    val c = Suno.colors
    val scroll = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scroll.value > 8 } }

    Column(Modifier.fillMaxSize()) {
        SunoTopHeader("Settings", isScrolled = isScrolled)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
        ) {
            SunoSectionHeader("Finish", Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemeSwatchCard("Dark", "Obsidian finish", selected = settings.theme != "ceramic", dark = true, modifier = Modifier.weight(1f)) { onSetTheme("dark") }
                ThemeSwatchCard("Ceramic", "Warm matte finish", selected = settings.theme == "ceramic", dark = false, modifier = Modifier.weight(1f)) { onSetTheme("ceramic") }
            }

            SunoSectionHeader("Defaults")
            SunoGroup {
                SunoRow("Alarm Mode", trailingText = labelOfMode(settings.mode), showChevron = true) { onOpenSheet("mode") }
                SunoDivider()
                SunoRow("Default Language", trailingText = langOf(settings.defaultLang).label, showChevron = true) { onOpenSheet("lang") }
                SunoDivider()
                SunoRow("Snooze Duration", trailingText = "${settings.snoozeMin} min", showChevron = true) { onOpenSheet("snooze") }
                SunoDivider()
                SunoRow("Volume Fade-In", trailingText = if (settings.fadeInSec == 0) "Off" else "${settings.fadeInSec} sec", showChevron = true) { onOpenSheet("fade") }
                SunoDivider()
                SunoRow("Auto-Stop Ringing", trailingText = "${settings.autoStopMin} min", showChevron = true) { onOpenSheet("auto") }
                SunoDivider()
                SunoRow("Volume Buttons", trailingText = labelOfVolKey(settings.volumeKeyAction), showChevron = true) { onOpenSheet("vol") }
            }

            SunoSectionHeader("Permissions", actionLabel = "Refresh", onAction = onRefreshPerms)
            SunoGroup {
                val rows = listOf(
                    Triple("notifications", "Notifications", "Show active alarms") to perms.notifications,
                    Triple("exactAlarm", "Exact Alarms", "Ring at the exact minute") to perms.exactAlarm,
                    Triple("fullScreen", "Lock Screen Display", "Show alarm over locked phone") to perms.fullScreenIntent,
                    Triple("battery", "Battery Unrestricted", "Prevent background stops") to perms.batteryUnrestricted,
                    Triple("microphone", "Microphone", "Voice recording and commands") to perms.microphone
                )
                rows.forEachIndexed { idx, (info, ok) ->
                    SunoRow(
                        title = info.second,
                        subtitle = info.third,
                        leadingIcon = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        leadingTint = if (ok) c.ok else c.warn,
                        leadingBg = if (ok) c.okSoft else c.warnSoft,
                        trailingContent = {
                            if (ok) SunoBadge("Ready", tint = c.ok, bg = c.okSoft)
                            else SunoSoftButton("Allow", tinted = true, compact = true, onClick = { onPermAction(info.first) })
                        }
                    )
                    if (idx < rows.lastIndex) SunoDivider(startIndent = 65.dp)
                }
            }

            SunoSectionHeader("Voice & Privacy")
            SunoGroup {
                SunoRow(
                    title = "Offline Voice Data",
                    subtitle = "Download Hindi or Gujarati TTS voices",
                    leadingIcon = Icons.Rounded.RecordVoiceOver,
                    showChevron = true,
                    onClick = { onPermAction("tts") }
                )
                SunoDivider(startIndent = 65.dp)
                SunoRow(
                    title = "Privacy Policy",
                    leadingIcon = Icons.Rounded.PrivacyTip,
                    showChevron = true,
                    onClick = onOpenPrivacy
                )
            }

            Spacer(Modifier.height(20.dp))
            SunoPrimaryButton(
                text = "Test Alarm Screen Now",
                icon = Icons.Rounded.NotificationsActive,
                onClick = onTestAlarm,
                modifier = Modifier.fillMaxWidth()
            )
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
    Column(
        modifier = modifier
            .tactileCard(shape = shape, elevation = if (selected) 6.dp else 3.dp)
            .border(if (selected) 1.6.dp else 0.dp, if (selected) c.accent else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        if (dark) listOf(Color(0xFF1C212C), Color(0xFF0C0E12))
                        else listOf(Color(0xFFFFFFFF), Color(0xFFE6E0D5))
                    )
                )
                .border(0.7.dp, if (dark) Color(0x22FFFFFF) else Color(0x18000000), RoundedCornerShape(12.dp))
                .padding(10.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.45f)
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFFFFC163) else Color(0xFF151820))
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (dark) Color(0xFFFF6B2B) else Color(0xFFE5530E))
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(title, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = c.textSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                .tactileCard(shape = RoundedCornerShape(24.dp), elevation = 16.dp)
                .padding(20.dp)
        ) {
            Text("Save Voice Preset", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            SunoTextField(title, { title = it }, "Preset title", maxChars = 40)
            Spacer(Modifier.height(10.dp))
            SunoTextField(msg, { msg = it }, "Message to speak...", singleLine = false, minLines = 3, maxChars = 220)
            Spacer(Modifier.height(18.dp))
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
