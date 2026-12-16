package com.nbproject.sunoalarm

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import java.util.Locale
import kotlin.math.roundToInt

internal val MODE_OPTS = listOf(
    "normal" to "Normal",
    "sound" to "Sound",
    "vibrate" to "Vibrate",
    "silent" to "Silent"
)

internal val SNOOZE_OPTS = listOf(1, 3, 5, 10, 15, 30).map { SheetOption(it, "$it min") }
internal val FADE_OPTS = listOf(0, 4, 6, 12, 20, 30).map { SheetOption(it, if (it == 0) "Off" else "$it sec") }
internal val AUTO_STOP_OPTS = listOf(1, 5, 10, 15, 30).map { SheetOption(it, "$it min") }

internal val VOL_KEY_OPTS = listOf(
    SheetOption("snooze", "Snooze alarm"),
    SheetOption("stop", "Stop alarm", "Ignored for Math or Shake"),
    SheetOption("none", "Do nothing")
)

internal val DISMISS_OPTS = listOf(
    SheetOption("slide", "Slide to stop", "Swipe across the bar"),
    SheetOption("tap", "Single tap", "One-tap stop button"),
    SheetOption("math", "Math puzzle", "Solve a quick sum"),
    SheetOption("shake", "Shake phone", "Shake to turn off")
)

internal val VIBE_OPTS = listOf(
    SheetOption("heartbeat", "Heartbeat"),
    SheetOption("gentle", "Gentle"),
    SheetOption("strong", "Strong"),
    SheetOption("none", "Off")
)

internal fun labelOfMode(id: String) = when (id) {
    "default" -> "Default"
    "sound" -> "Sound"
    "vibrate" -> "Vibrate"
    "silent" -> "Silent"
    else -> "Normal"
}

internal fun labelOfDismiss(id: String) = when (id) {
    "tap" -> "Tap"
    "math" -> "Math"
    "shake" -> "Shake"
    else -> "Slide"
}

internal fun labelOfVibe(id: String) = when (id) {
    "gentle" -> "Gentle"
    "strong" -> "Strong"
    "none" -> "Off"
    else -> "Heartbeat"
}

internal fun labelOfVolKey(id: String) = when (id) {
    "stop" -> "Stop"
    "none" -> "Ignore"
    else -> "Snooze"
}

@Composable
internal fun AlarmEditorOverlay(
    draft: AlarmItem,
    isNew: Boolean,
    systemTones: List<SystemTone>,
    customAudios: List<CustomAudio>,
    playingKey: String,
    isRecording: Boolean,
    recSeconds: Int,
    onDraftChange: (AlarmItem) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
    onPreviewTts: (String, String, String, Float, Float) -> Unit,
    onPreviewTone: (String, String, String) -> Unit,
    onDictateMsg: () -> Unit,
    onToggleRec: () -> Unit,
    onDeleteRec: () -> Unit,
    onImportAudio: () -> Unit,
    onStopPreview: () -> Unit,
    onRefreshTones: () -> Unit
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    val scroll = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scroll.value > 8 } }
    var sheet by remember { mutableStateOf("") }

    fun closeSheet() {
        if (sheet == "tone") onStopPreview()
        sheet = ""
    }

    BackHandler {
        if (sheet.isNotEmpty()) closeSheet() else onCancel()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isScrolled) c.bgElevated else c.bg)
                .height(54.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cancel",
                color = c.textSub,
                fontSize = 15.5.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
            Text(
                text = if (isNew) "New alarm" else "Edit alarm",
                color = c.text,
                fontSize = 17.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Save",
                color = c.accent,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onSave)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
        if (isScrolled) HorizontalDivider(thickness = 0.5.dp, color = c.divider)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            Spacer(Modifier.height(6.dp))

            key(draft.id) {
                TimeWheelPicker(
                    hour24 = draft.hour24,
                    minute = draft.minute,
                    onChange = { h, m -> onDraftChange(draft.copy(hour24 = h, minute = m)) }
                )
            }

            val nextMs = TimeUtils.nextTriggerMs(draft.hour24, draft.minute, draft.days)
            Text(
                text = "Rings ${TimeUtils.formatCountdown(nextMs)}",
                color = c.accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                listOf(5 to "+5m", 15 to "+15m", 30 to "+30m", 60 to "+1h").forEach { (mins, lbl) ->
                    SunoSoftButton(
                        text = lbl,
                        compact = true,
                        onClick = {
                            PermUtils.haptic(ctx, "tick")
                            val total = (draft.hour24 * 60 + draft.minute + mins) % 1440
                            onDraftChange(draft.copy(hour24 = total / 60, minute = total % 60))
                        }
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            SunoGroup(elevation = 1.dp) {
                SunoRow(
                    title = "Repeat",
                    trailingText = TimeUtils.repeatLabel(draft.days),
                    showChevron = true,
                    onClick = { sheet = "repeat" }
                )
                SunoDivider()
                Box(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                    SunoTextField(
                        value = draft.title,
                        onValueChange = { onDraftChange(draft.copy(title = it)) },
                        placeholder = "Label",
                        maxChars = 50,
                        containerColor = Color.Transparent
                    )
                }
            }

            SunoSectionHeader("Voice")
            SunoSegmented(
                options = listOf(false to "Voice message", true to "My voice"),
                selected = draft.useVoiceClip,
                onSelect = { useClip ->
                    if (!isRecording && useClip != draft.useVoiceClip) {
                        onStopPreview()
                        onDraftChange(draft.copy(useVoiceClip = useClip))
                    }
                }
            )
            Spacer(Modifier.height(12.dp))

            if (!draft.useVoiceClip) {
                SunoTextField(
                    value = draft.message,
                    onValueChange = { onDraftChange(draft.copy(message = it)) },
                    placeholder = "Type what should be spoken...",
                    singleLine = false,
                    minLines = 3,
                    maxChars = 260,
                    containerColor = c.surface,
                    trailing = {
                        SunoIconCircle(
                            icon = Icons.Rounded.Mic,
                            contentDescription = "Speak",
                            size = 34.dp,
                            iconSize = 18.dp,
                            onClick = onDictateMsg
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
                SunoSoftButton(
                    text = if (playingKey == "ed_tts") "Stop preview" else "Preview voice",
                    icon = if (playingKey == "ed_tts") Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    tinted = true,
                    compact = true,
                    onClick = {
                        val msg = draft.message.trim().ifEmpty { langOf(draft.lang).sample }
                        val spoken = if (draft.speakTime) {
                            val pref = draft.speakPrefix.trim().ifEmpty { langOf(draft.lang).prefix }
                            "$pref. ${TimeUtils.formatShortTime(draft.lang)}. $msg"
                        } else msg
                        onPreviewTts("ed_tts", spoken, draft.lang, draft.rate, draft.pitch)
                    }
                )
                Spacer(Modifier.height(14.dp))

                SunoGroup(elevation = 1.dp) {
                    SunoRow(
                        title = "Language",
                        trailingText = langOf(draft.lang).label,
                        showChevron = true,
                        onClick = { sheet = "lang" }
                    )
                    SunoDivider()
                    SunoRow(
                        title = "Speak current time",
                        subtitle = "Announce time before message",
                        trailingContent = {
                            SunoSwitch(
                                checked = draft.speakTime,
                                onCheckedChange = { on ->
                                    val pref = if (on && draft.speakPrefix.isBlank()) langOf(draft.lang).prefix else draft.speakPrefix
                                    onDraftChange(draft.copy(speakTime = on, speakPrefix = pref))
                                }
                            )
                        }
                    )
                    if (draft.speakTime) {
                        Box(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                            SunoTextField(
                                value = draft.speakPrefix,
                                onValueChange = { onDraftChange(draft.copy(speakPrefix = it)) },
                                placeholder = "Greeting before time",
                                maxChars = 60
                            )
                        }
                    }
                    SunoDivider()
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        SunoSlider(
                            label = "Speed",
                            valueText = String.format(Locale.US, "%.2fx", draft.rate),
                            value = draft.rate,
                            valueRange = 0.6f..1.4f,
                            steps = 15,
                            onValueChange = { onDraftChange(draft.copy(rate = (it * 20).roundToInt() / 20f)) }
                        )
                    }
                    SunoDivider()
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        SunoSlider(
                            label = "Pitch",
                            valueText = String.format(Locale.US, "%.2f", draft.pitch),
                            value = draft.pitch,
                            valueRange = 0.7f..1.35f,
                            steps = 12,
                            onValueChange = { onDraftChange(draft.copy(pitch = (it * 20).roundToInt() / 20f)) }
                        )
                    }
                }

                SunoSectionHeader("Sound")
                SunoGroup(elevation = 1.dp) {
                    SunoRow(
                        title = "Alarm tone",
                        trailingText = ToneRepo.toneLabel(draft.sound, systemTones, customAudios),
                        showChevron = true,
                        onClick = {
                            onRefreshTones()
                            sheet = "tone"
                        }
                    )
                }
            } else {
                VoiceRecorderCard(
                    hasClip = draft.hasVoiceClip,
                    isRecording = isRecording,
                    recSeconds = recSeconds,
                    isPlaying = playingKey == "ed_clip",
                    onToggleRec = onToggleRec,
                    onPlay = { onPreviewTone("ed_clip", "", draft.id) },
                    onDelete = onDeleteRec
                )
            }

            SunoSectionHeader("Options")
            SunoGroup(elevation = 1.dp) {
                SunoRow(title = "Dismiss method", trailingText = labelOfDismiss(draft.dismissMode), showChevron = true, onClick = { sheet = "dismiss" })
                SunoDivider()
                SunoRow(title = "Snooze", trailingText = "${draft.snoozeMin} min", showChevron = true, onClick = { sheet = "snooze" })
                SunoDivider()
                SunoRow(title = "Vibration", trailingText = labelOfVibe(draft.vibratePattern), showChevron = true, onClick = { sheet = "vibe" })
                SunoDivider()
                SunoRow(title = "Fade-in", trailingText = if (draft.fadeInSec == 0) "Off" else "${draft.fadeInSec} sec", showChevron = true, onClick = { sheet = "fade" })
                SunoDivider()
                SunoRow(title = "Alarm mode", trailingText = labelOfMode(draft.alarmMode), showChevron = true, onClick = { sheet = "mode" })
            }

            Spacer(Modifier.height(22.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SunoSoftButton("Preview alarm", onClick = onTest, tinted = true, modifier = Modifier.weight(1f))
                if (!isNew) {
                    SunoSoftButton("Delete", onClick = onDelete, danger = true, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    when (sheet) {
        "repeat" -> RepeatSheet(
            selected = draft.days,
            onApply = { onDraftChange(draft.copy(days = it)) },
            onDismiss = ::closeSheet
        )
        "tone" -> TonePickerSheet(
            selected = ToneRepo.normalizeSoundId(draft.sound),
            systemTones = systemTones,
            customAudios = customAudios,
            playingKey = playingKey,
            onPick = {
                onDraftChange(draft.copy(sound = it))
                closeSheet()
            },
            onPreview = { id -> onPreviewTone("tp_$id", id, "") },
            onImport = onImportAudio,
            onDismiss = ::closeSheet
        )
        "lang" -> SunoOptionSheet(
            title = "Language",
            options = LANG_OPTIONS.map { SheetOption(it.code, it.label) },
            selected = draft.lang,
            onSelect = { code ->
                val oldP = langOf(draft.lang).prefix
                val newP = langOf(code).prefix
                val keep = draft.speakPrefix.isNotBlank() && draft.speakPrefix.trim() != oldP
                onDraftChange(draft.copy(lang = code, speakPrefix = if (keep) draft.speakPrefix else newP))
            },
            onDismiss = ::closeSheet
        )
        "dismiss" -> SunoOptionSheet("Dismiss method", DISMISS_OPTS, draft.dismissMode, { onDraftChange(draft.copy(dismissMode = it)) }, ::closeSheet)
        "snooze" -> SunoOptionSheet("Snooze duration", SNOOZE_OPTS, draft.snoozeMin, { onDraftChange(draft.copy(snoozeMin = it)) }, ::closeSheet)
        "vibe" -> SunoOptionSheet("Vibration", VIBE_OPTS, draft.vibratePattern, { onDraftChange(draft.copy(vibratePattern = it)) }, ::closeSheet)
        "fade" -> SunoOptionSheet("Volume fade-in", FADE_OPTS, draft.fadeInSec, { onDraftChange(draft.copy(fadeInSec = it)) }, ::closeSheet)
        "mode" -> SunoOptionSheet(
            "Alarm mode",
            listOf(SheetOption("default", "Use global default")) + MODE_OPTS.map { SheetOption(it.first, it.second) },
            draft.alarmMode.ifBlank { "default" },
            { onDraftChange(draft.copy(alarmMode = it)) },
            ::closeSheet
        )
    }
}

@Composable
private fun VoiceRecorderCard(
    hasClip: Boolean,
    isRecording: Boolean,
    recSeconds: Int,
    isPlaying: Boolean,
    onToggleRec: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    val c = Suno.colors
    SunoGroup(elevation = 1.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(if (isRecording) c.dangerSoft else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(c.danger)
                        .clickable(onClick = onToggleRec),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Record",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = when {
                    isRecording -> "00:${recSeconds.coerceAtMost(30).toString().padStart(2, '0')}"
                    hasClip -> "Voice clip saved"
                    else -> "00:00"
                },
                color = c.text,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    isRecording -> "Recording... tap to stop"
                    hasClip -> "Plays when this alarm rings. Tap mic to replace."
                    else -> "Tap to record your voice (max 30 sec)"
                },
                color = c.textSub,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            if (hasClip && !isRecording) {
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SunoSoftButton(
                        text = if (isPlaying) "Stop" else "Play clip",
                        icon = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        tinted = true,
                        compact = true,
                        onClick = onPlay
                    )
                    SunoSoftButton("Delete", danger = true, compact = true, onClick = onDelete)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RepeatSheet(
    selected: List<Int>,
    onApply: (List<Int>) -> Unit,
    onDismiss: () -> Unit
) {
    val c = Suno.colors
    val ctx = LocalContext.current
    var days by remember(selected) { mutableStateOf(selected.toSet()) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (c.isLight) Color.White else Color(0xFF1C1C1E),
        contentColor = c.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.textMuted.copy(alpha = 0.45f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text("Repeat", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DAY_SHORT.forEachIndexed { idx, lbl ->
                    val on = days.contains(idx)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(if (on) c.accent else c.well)
                            .clickable(remember { MutableInteractionSource() }, indication = null) {
                                PermUtils.haptic(ctx, "tick")
                                days = if (on) days - idx else days + idx
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            color = if (on) Color.White else c.textSub,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            val presets = listOf(
                "Once" to emptySet(),
                "Mon–Fri" to setOf(1, 2, 3, 4, 5),
                "Weekends" to setOf(0, 6),
                "Every day" to setOf(0, 1, 2, 3, 4, 5, 6)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.forEach { (name, set) ->
                    val sel = days == set
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(if (sel) c.accentSoft else c.well)
                            .clickable(remember { MutableInteractionSource() }, indication = null) {
                                PermUtils.haptic(ctx, "tick")
                                days = set
                            }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name,
                            color = if (sel) c.accent else c.textSub,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            SunoPrimaryButton(
                text = "Done",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onApply(days.sorted())
                    onDismiss()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TonePickerSheet(
    selected: String,
    systemTones: List<SystemTone>,
    customAudios: List<CustomAudio>,
    playingKey: String,
    onPick: (String) -> Unit,
    onPreview: (String) -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = Suno.colors
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = if (c.isLight) Color.White else Color(0xFF1C1C1E),
        contentColor = c.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.textMuted.copy(alpha = 0.45f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Alarm tone", color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                SunoSoftButton("Import", icon = Icons.Rounded.Add, tinted = true, compact = true, onClick = onImport)
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 18.dp)
            ) {
                TonePickRow("Default alarm", "Phone default ringtone", selected == "sys:default", playingKey == "tp_sys:default", true, { onPick("sys:default") }, { onPreview("sys:default") })
                SunoDivider(startIndent = 64.dp)
                TonePickRow("Voice only", "No background ringtone", selected == "none", false, false, { onPick("none") }, {})

                if (BundledTones.list.isNotEmpty()) {
                    SunoSectionHeader("Built-in tones", Modifier.padding(horizontal = 8.dp))
                    BundledTones.list.forEachIndexed { i, t ->
                        TonePickRow(t.name, "Bundled audio", selected == t.id, playingKey == "tp_${t.id}", true, { onPick(t.id) }, { onPreview(t.id) })
                        if (i < BundledTones.list.lastIndex) SunoDivider(startIndent = 64.dp)
                    }
                }

                if (customAudios.isNotEmpty()) {
                    SunoSectionHeader("Custom audio", Modifier.padding(horizontal = 8.dp))
                    customAudios.forEachIndexed { i, ca ->
                        TonePickRow(ca.name, ca.ext.uppercase(Locale.ROOT), selected == ca.id, playingKey == "tp_${ca.id}", true, { onPick(ca.id) }, { onPreview(ca.id) })
                        if (i < customAudios.lastIndex) SunoDivider(startIndent = 64.dp)
                    }
                }

                if (systemTones.isNotEmpty()) {
                    SunoSectionHeader("Phone alarm tones", Modifier.padding(horizontal = 8.dp))
                    systemTones.forEachIndexed { i, st ->
                        TonePickRow(st.title, "System tone", selected == st.id, playingKey == "tp_${st.id}", true, { onPick(st.id) }, { onPreview(st.id) })
                        if (i < systemTones.lastIndex) SunoDivider(startIndent = 64.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TonePickRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    isPlaying: Boolean,
    canPlay: Boolean,
    onPick: () -> Unit,
    onPreview: () -> Unit
) {
    val c = Suno.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(remember { MutableInteractionSource() }, ripple(color = c.text.copy(alpha = 0.12f)), onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (canPlay) {
            SunoIconCircle(
                icon = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = "Preview",
                size = 36.dp,
                iconSize = 18.dp,
                active = isPlaying,
                onClick = onPreview
            )
        } else {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(c.well),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.VolumeOff, null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isSelected) c.accent else c.text,
                fontSize = 15.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = c.textSub,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isSelected) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.size(20.dp))
        }
    }
}
