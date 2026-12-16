package com.nbproject.sunoalarm

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.database.Cursor
import android.media.*
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.MimeTypeMap
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference
import java.util.*
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil

const val APP_PRIVACY_URL = "https://mbarot0000-oss.github.io/suno-alarm/privacy.html"

val DAY_SHORT = listOf("S", "M", "T", "W", "T", "F", "S")
val DAY_NAMES = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

data class LangOption(val code: String, val label: String, val short: String, val prefix: String, val sample: String)

val LANG_OPTIONS = listOf(
    LangOption("hi-IN", "Hindi", "HI", "अभी समय हुआ है", "सुप्रभात! उठने का समय हो गया है।"),
    LangOption("gu-IN", "Gujarati", "GU", "અત્યારે સમય થયો છે", "સુપ્રભાત! ઉઠવાનો સમય થઈ ગયો છે."),
    LangOption("en-IN", "English", "EN", "The time is", "Good morning! Time to wake up.")
)

fun langOf(code: String?): LangOption = LANG_OPTIONS.firstOrNull { it.code == code } ?: LANG_OPTIONS.first()
fun uid(prefix: String): String = "${prefix}_${System.currentTimeMillis()}_${(100..999).random()}"

data class BuiltInPreset(
    val id: String,
    val title: String,
    val hour24: Int,
    val minute: Int,
    val days: List<Int>,
    val messages: Map<String, String>
)

val DEFAULT_PRESETS = listOf(
    BuiltInPreset(
        "p_wake", "Morning Wake-up", 6, 30, listOf(1, 2, 3, 4, 5),
        mapOf(
            "hi-IN" to "सुप्रभात! उठने का समय हो गया है। आज का दिन शुभ हो।",
            "gu-IN" to "સુપ્રભાત! ઉઠવાનો સમય થઈ ગયો છે. તમારો દિવસ શુભ રહે.",
            "en-IN" to "Good morning! Time to wake up and start your day fresh."
        )
    ),
    BuiltInPreset(
        "p_med", "Medicine Reminder", 9, 0, listOf(0, 1, 2, 3, 4, 5, 6),
        mapOf(
            "hi-IN" to "कृपया अपनी दवाई समय पर ले लीजिए।",
            "gu-IN" to "કૃપા કરીને તમારી દવા સમયસર લઈ લો.",
            "en-IN" to "Reminder to take your medicine on time."
        )
    ),
    BuiltInPreset(
        "p_walk", "Morning Walk", 6, 0, listOf(0, 1, 2, 3, 4, 5, 6),
        mapOf(
            "hi-IN" to "सुबह की सैर का समय हो गया है, तैयार हो जाइए।",
            "gu-IN" to "સવારની વોકનો સમય થઈ ગયો છે, તૈયાર થઈ જાઓ.",
            "en-IN" to "Time for your morning walk. Put on your shoes!"
        )
    ),
    BuiltInPreset(
        "p_water", "Drink Water", 11, 0, listOf(0, 1, 2, 3, 4, 5, 6),
        mapOf(
            "hi-IN" to "एक गिलास पानी पी लीजिए, शरीर को हाइड्रेट रखिए।",
            "gu-IN" to "એક ગ્લાસ પાણી પી લો અને તાજગી જાળવી રાખો.",
            "en-IN" to "Take a quick break and drink a glass of water."
        )
    ),
    BuiltInPreset(
        "p_pooja", "Evening Prayer", 19, 0, listOf(0, 1, 2, 3, 4, 5, 6),
        mapOf(
            "hi-IN" to "शाम की पूजा और आरती का समय हो गया है।",
            "gu-IN" to "સાંજની પૂજા અને આરતીનો સમય થઈ ગયો છે.",
            "en-IN" to "It is time for evening prayer."
        )
    ),
    BuiltInPreset(
        "p_nap", "Power Nap", 14, 30, emptyList(),
        mapOf(
            "hi-IN" to "आराम पूरा हुआ, अब फिर से काम पर लग जाइए।",
            "gu-IN" to "નાનો આરામ પૂરો થયો, હવે ફરી કામે લાગી જાઓ.",
            "en-IN" to "Your power nap is over. Time to get back up!"
        )
    )
)

data class AlarmItem(
    val id: String,
    val title: String = "",
    val message: String = "",
    val lang: String = "hi-IN",
    val hour24: Int = 7,
    val minute: Int = 0,
    val days: List<Int> = emptyList(),
    val enabled: Boolean = false,
    val sound: String = "sys:default",
    val useVoiceClip: Boolean = false,
    val hasVoiceClip: Boolean = false,
    val rate: Float = 0.95f,
    val pitch: Float = 1.0f,
    val snoozeMin: Int = 5,
    val dismissMode: String = "slide",
    val vibratePattern: String = "heartbeat",
    val fadeInSec: Int = 6,
    val speakTime: Boolean = true,
    val speakPrefix: String = "",
    val alarmMode: String = "default"
)

data class AppSettings(
    val theme: String = "dark",
    val mode: String = "normal",
    val defaultLang: String = "hi-IN",
    val snoozeMin: Int = 5,
    val fadeInSec: Int = 6,
    val autoStopMin: Int = 10,
    val volumeKeyAction: String = "snooze"
)

data class CustomAudio(val id: String, val name: String, val ext: String)
data class VoicePreset(val id: String, val title: String, val message: String, val hour24: Int = 8, val minute: Int = 0, val days: List<Int> = emptyList())
data class SystemTone(val id: String, val title: String)

data class ParsedVoice(
    val hour24: Int,
    val minute: Int,
    val message: String,
    val title: String = "",
    val lang: String = "hi-IN",
    val hasTime: Boolean = true,
    val rawText: String = "",
    val score: Int = 0
)

data class PermStatus(
    val notifications: Boolean = true,
    val exactAlarm: Boolean = true,
    val fullScreenIntent: Boolean = true,
    val batteryUnrestricted: Boolean = true,
    val microphone: Boolean = true
) {
    val missingCritical: Boolean get() = !notifications || !exactAlarm || !fullScreenIntent
}

data class RingPayload(
    val id: String = "",
    val title: String = "SunoAlarm",
    val message: String = "",
    val lang: String = "hi-IN",
    val sound: String = "sys:default",
    val useVoiceClip: Boolean = false,
    val usingVoiceClip: Boolean = false,
    val rate: Float = 0.95f,
    val pitch: Float = 1.0f,
    val snoozeMin: Int = 5,
    val dismissMode: String = "slide",
    val vibratePattern: String = "heartbeat",
    val fadeInSec: Int = 6,
    val speakTime: Boolean = true,
    val speakPrefix: String = "",
    val autoStopMin: Int = 10,
    val alarmMode: String = "normal",
    val hour24: Int = 7,
    val minute: Int = 0,
    val reqCode: Int = 9001,
    val isSnooze: Boolean = false,
    val isTest: Boolean = false
) {
    fun toBundle(): Bundle = Bundle().apply {
        putString("id", id); putString("title", title); putString("message", message)
        putString("lang", lang); putString("sound", sound)
        putBoolean("useVoiceClip", useVoiceClip); putBoolean("usingVoiceClip", usingVoiceClip)
        putFloat("rate", rate); putFloat("pitch", pitch)
        putInt("snoozeMin", snoozeMin); putString("dismissMode", dismissMode)
        putString("vibratePattern", vibratePattern); putInt("fadeInSec", fadeInSec)
        putBoolean("speakTime", speakTime); putString("speakPrefix", speakPrefix)
        putInt("autoStopMin", autoStopMin); putString("alarmMode", alarmMode)
        putInt("hour24", hour24); putInt("minute", minute); putInt("reqCode", reqCode)
        putBoolean("isSnooze", isSnooze); putBoolean("isTest", isTest)
    }

    companion object {
        fun fromBundle(b: Bundle?): RingPayload = if (b == null) RingPayload() else RingPayload(
            id = b.getString("id", ""), title = b.getString("title", "SunoAlarm"),
            message = b.getString("message", ""), lang = b.getString("lang", "hi-IN"),
            sound = b.getString("sound", "sys:default"),
            useVoiceClip = b.getBoolean("useVoiceClip", false),
            usingVoiceClip = b.getBoolean("usingVoiceClip", false),
            rate = b.getFloat("rate", 0.95f), pitch = b.getFloat("pitch", 1.0f),
            snoozeMin = b.getInt("snoozeMin", 5), dismissMode = b.getString("dismissMode", "slide"),
            vibratePattern = b.getString("vibratePattern", "heartbeat"), fadeInSec = b.getInt("fadeInSec", 6),
            speakTime = b.getBoolean("speakTime", true), speakPrefix = b.getString("speakPrefix", ""),
            autoStopMin = b.getInt("autoStopMin", 10), alarmMode = b.getString("alarmMode", "normal"),
            hour24 = b.getInt("hour24", 7), minute = b.getInt("minute", 0),
            reqCode = b.getInt("reqCode", 9001),
            isSnooze = b.getBoolean("isSnooze", false), isTest = b.getBoolean("isTest", false)
        )

        fun fromAlarm(a: AlarmItem, s: AppSettings, reqCode: Int, isTest: Boolean = false): RingPayload {
            val mode = if (a.alarmMode.isBlank() || a.alarmMode == "default") s.mode else a.alarmMode
            val now = Calendar.getInstance()
            return RingPayload(
                id = a.id,
                title = a.title.ifBlank { if (isTest) "Preview" else "Alarm" },
                message = a.message,
                lang = a.lang.ifBlank { s.defaultLang },
                sound = ToneRepo.normalizeSoundId(a.sound),
                useVoiceClip = a.useVoiceClip && a.hasVoiceClip,
                rate = a.rate.coerceIn(0.6f, 1.5f),
                pitch = a.pitch.coerceIn(0.7f, 1.4f),
                snoozeMin = a.snoozeMin.coerceIn(1, 60),
                dismissMode = a.dismissMode.ifBlank { "slide" },
                vibratePattern = a.vibratePattern.ifBlank { "heartbeat" },
                fadeInSec = if (isTest) a.fadeInSec.coerceIn(0, 4) else a.fadeInSec.coerceIn(0, 30),
                speakTime = a.speakTime,
                speakPrefix = a.speakPrefix,
                autoStopMin = if (isTest) 2 else s.autoStopMin.coerceIn(1, 30),
                alarmMode = mode,
                hour24 = if (isTest) now.get(Calendar.HOUR_OF_DAY) else a.hour24,
                minute = if (isTest) now.get(Calendar.MINUTE) else a.minute,
                reqCode = reqCode,
                isTest = isTest
            )
        }
    }
}

object AlarmActivityRef {
    private var ref: WeakReference<Activity>? = null
    fun attach(activity: Activity) { ref = WeakReference(activity) }
    fun detach(activity: Activity) { if (ref?.get() === activity) ref = null }
    fun closeIfOpen() { ref?.get()?.let { a -> a.runOnUiThread { runCatching { a.finishAndRemoveTask() } } } }
}

object PrefsStore {
    private const val PREFS = "suno_alarm_v3_prefs"
    private const val K_SET = "settings_json"
    private const val K_ALM = "alarms_json"
    private const val K_AUD = "custom_audios_json"
    private const val K_PRE = "custom_presets_json"
    private const val K_COD = "req_codes"
    private const val K_FIR = "fired_once_ids"

    private fun sp(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun JSONArray?.toDays(): List<Int> = if (this == null) emptyList() else
        (0 until length()).map { optInt(it, -1) }.filter { it in 0..6 }

    fun loadSettings(ctx: Context): AppSettings {
        val raw = sp(ctx).getString(K_SET, null) ?: return AppSettings()
        return runCatching {
            val o = JSONObject(raw)
            AppSettings(
                o.optString("theme", "dark"), o.optString("mode", "normal"),
                o.optString("defaultLang", "hi-IN"), o.optInt("snoozeMin", 5),
                o.optInt("fadeInSec", 6), o.optInt("autoStopMin", 10),
                o.optString("volumeKeyAction", "snooze")
            )
        }.getOrElse { AppSettings() }
    }

    fun saveSettings(ctx: Context, s: AppSettings) {
        val o = JSONObject().apply {
            put("theme", s.theme); put("mode", s.mode); put("defaultLang", s.defaultLang)
            put("snoozeMin", s.snoozeMin); put("fadeInSec", s.fadeInSec)
            put("autoStopMin", s.autoStopMin); put("volumeKeyAction", s.volumeKeyAction)
        }
        sp(ctx).edit().putString(K_SET, o.toString()).apply()
    }

    fun loadAlarms(ctx: Context): List<AlarmItem> {
        val p = sp(ctx)
        if (!p.contains(K_ALM)) {
            val hi = LANG_OPTIONS.first()
            return listOf(AlarmItem("alm_welcome", "Morning Wake-up", hi.sample, hi.code, 7, 0, listOf(1, 2, 3, 4, 5), false, "sys:default", speakTime = true, speakPrefix = hi.prefix))
        }
        return runCatching {
            val arr = JSONArray(p.getString(K_ALM, "[]") ?: "[]")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AlarmItem(
                    id = o.optString("id", uid("alm")),
                    title = o.optString("title", ""),
                    message = o.optString("message", ""),
                    lang = o.optString("lang", "hi-IN"),
                    hour24 = o.optInt("hour24", 7).coerceIn(0, 23),
                    minute = o.optInt("minute", 0).coerceIn(0, 59),
                    days = o.optJSONArray("days").toDays(),
                    enabled = o.optBoolean("enabled", false),
                    sound = ToneRepo.normalizeSoundId(o.optString("sound", "sys:default")),
                    useVoiceClip = o.optBoolean("useVoiceClip", false),
                    hasVoiceClip = o.optBoolean("hasVoiceClip", false),
                    rate = o.optDouble("rate", 0.95).toFloat().coerceIn(0.6f, 1.5f),
                    pitch = o.optDouble("pitch", 1.0).toFloat().coerceIn(0.7f, 1.4f),
                    snoozeMin = o.optInt("snoozeMin", 5).coerceIn(1, 60),
                    dismissMode = o.optString("dismissMode", "slide"),
                    vibratePattern = o.optString("vibratePattern", "heartbeat"),
                    fadeInSec = o.optInt("fadeInSec", 6).coerceIn(0, 30),
                    speakTime = o.optBoolean("speakTime", true),
                    speakPrefix = o.optString("speakPrefix", ""),
                    alarmMode = o.optString("alarmMode", "default")
                )
            }
        }.getOrElse { emptyList() }
    }

    fun saveAlarms(ctx: Context, list: List<AlarmItem>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id); put("title", a.title); put("message", a.message); put("lang", a.lang)
                put("hour24", a.hour24); put("minute", a.minute); put("days", JSONArray(a.days))
                put("enabled", a.enabled); put("sound", a.sound)
                put("useVoiceClip", a.useVoiceClip); put("hasVoiceClip", a.hasVoiceClip)
                put("rate", a.rate.toDouble()); put("pitch", a.pitch.toDouble())
                put("snoozeMin", a.snoozeMin); put("dismissMode", a.dismissMode)
                put("vibratePattern", a.vibratePattern); put("fadeInSec", a.fadeInSec)
                put("speakTime", a.speakTime); put("speakPrefix", a.speakPrefix); put("alarmMode", a.alarmMode)
            })
        }
        sp(ctx).edit().putString(K_ALM, arr.toString()).apply()
    }

    fun loadCustomAudios(ctx: Context): List<CustomAudio> = runCatching {
        val arr = JSONArray(sp(ctx).getString(K_AUD, "[]") ?: "[]")
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val id = o.optString("id", "")
            if (id.isNotEmpty() && ToneRepo.findCustomAudio(ctx, id) != null)
                CustomAudio(id, o.optString("name", "Custom Audio"), o.optString("ext", "mp3"))
            else null
        }
    }.getOrElse { emptyList() }

    fun saveCustomAudios(ctx: Context, list: List<CustomAudio>) {
        val arr = JSONArray()
        list.forEach { c -> arr.put(JSONObject().put("id", c.id).put("name", c.name).put("ext", c.ext)) }
        sp(ctx).edit().putString(K_AUD, arr.toString()).apply()
    }

    fun loadCustomPresets(ctx: Context): List<VoicePreset> = runCatching {
        val arr = JSONArray(sp(ctx).getString(K_PRE, "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            VoicePreset(o.optString("id", uid("pr")), o.optString("title", "Preset"), o.optString("message", ""), o.optInt("hour24", 8), o.optInt("minute", 0), o.optJSONArray("days").toDays())
        }
    }.getOrElse { emptyList() }

    fun saveCustomPresets(ctx: Context, list: List<VoicePreset>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("title", p.title).put("message", p.message).put("hour24", p.hour24).put("minute", p.minute).put("days", JSONArray(p.days)))
        }
        sp(ctx).edit().putString(K_PRE, arr.toString()).apply()
    }

    fun loadReqCodes(ctx: Context): Set<String> = (sp(ctx).getStringSet(K_COD, emptySet()) ?: emptySet()).toSet()
    fun saveReqCodes(ctx: Context, codes: Set<String>) { sp(ctx).edit().putStringSet(K_COD, codes.toMutableSet()).apply() }

    fun markFiredOneTime(ctx: Context, id: String) {
        val cur = (sp(ctx).getStringSet(K_FIR, emptySet()) ?: emptySet()).toMutableSet()
        cur.add(id)
        sp(ctx).edit().putStringSet(K_FIR, cur).apply()
    }

    fun consumeFiredOneTimeIds(ctx: Context): Set<String> {
        val cur = (sp(ctx).getStringSet(K_FIR, emptySet()) ?: emptySet()).toSet()
        if (cur.isNotEmpty()) sp(ctx).edit().remove(K_FIR).apply()
        return cur
    }
}

object ToneRepo {
    private const val MAX_BYTES = 25L * 1024L * 1024L

    fun safeId(id: String?): String = (id ?: "").replace(Regex("[^a-zA-Z0-9_-]"), "_")
    fun findBundled(soundId: String): BundledTone? = BundledTones.list.firstOrNull { it.id == soundId }

    fun normalizeSoundId(soundId: String?): String {
        val s = soundId?.trim().orEmpty()
        return when {
            s.isEmpty() -> "sys:default"
            s == "none" || s.startsWith("sys:") || s.startsWith("mp3_") -> s
            s.startsWith("raw:") -> if (findBundled(s) != null) s else "sys:default"
            else -> "sys:default"
        }
    }

    fun getSystemAlarmTones(ctx: Context): List<SystemTone> {
        val out = mutableListOf<SystemTone>()
        val seen = mutableSetOf<String>()
        var c: Cursor? = null
        try {
            val rm = RingtoneManager(ctx).apply { setType(RingtoneManager.TYPE_ALARM) }
            c = rm.cursor
            while (c != null && c.moveToNext() && out.size < 40) {
                val title = c.getString(RingtoneManager.TITLE_COLUMN_INDEX)?.trim().orEmpty()
                val uri = runCatching { rm.getRingtoneUri(c.position) }.getOrNull()
                if (title.isNotEmpty() && uri != null && seen.add("sys:$uri")) out.add(SystemTone("sys:$uri", title))
            }
        } catch (_: Exception) {
        } finally {
            runCatching { c?.close() }
        }
        return out
    }

    fun resolveDefaultSystemUri(ctx: Context): Uri? =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    fun findVoiceClip(ctx: Context, alarmId: String): File? {
        val s = safeId(alarmId); if (s.isEmpty()) return null
        return listOf("m4a", "mp3", "webm", "ogg", "wav")
            .map { File(ctx.filesDir, "voice_$s.$it") }
            .firstOrNull { it.exists() && it.length() > 250L }
    }

    fun deleteVoiceClips(ctx: Context, alarmId: String) {
        val s = safeId(alarmId); if (s.isEmpty()) return
        ctx.filesDir.listFiles()?.forEach { if (it.name.startsWith("voice_$s.")) it.delete() }
    }

    fun findCustomAudio(ctx: Context, soundId: String): File? {
        if (!soundId.startsWith("mp3_")) return null
        val s = safeId(soundId)
        return ctx.filesDir.listFiles()?.firstOrNull { it.name.startsWith("custom_$s.") && it.length() > 250L }
    }

    fun deleteCustomAudio(ctx: Context, soundId: String) {
        val s = safeId(soundId); if (s.isEmpty()) return
        ctx.filesDir.listFiles()?.forEach { if (it.name.startsWith("custom_$s.")) it.delete() }
    }

    fun importCustomAudio(ctx: Context, uri: Uri): CustomAudio? {
        var displayName = "Custom Tone"
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
            }
        }
        val dot = displayName.lastIndexOf('.')
        val rawExt = if (dot > 0) displayName.substring(dot + 1) else ""
        val mimeExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(ctx.contentResolver.getType(uri)).orEmpty()
        val ext = rawExt.ifBlank { mimeExt }.replace(Regex("[^a-zA-Z0-9]"), "").lowercase(Locale.ROOT).ifBlank { "mp3" }
        val name = (if (dot > 0) displayName.substring(0, dot) else displayName).trim().take(48).ifBlank { "Custom Tone" }
        val id = uid("mp3")
        val dest = File(ctx.filesDir, "custom_${safeId(id)}.$ext")
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf); if (n <= 0) break
                        total += n
                        if (total > MAX_BYTES) { dest.delete(); return null }
                        output.write(buf, 0, n)
                    }
                    output.flush()
                }
            } ?: return null
            if (dest.length() < 250L) { dest.delete(); null } else CustomAudio(id, name, ext)
        } catch (_: Exception) {
            dest.delete(); null
        }
    }

    fun toneLabel(soundId: String?, systemTones: List<SystemTone>, customAudios: List<CustomAudio>): String {
        val s = normalizeSoundId(soundId)
        return when {
            s == "none" -> "Voice Only"
            s == "sys:default" -> "Default Alarm"
            s.startsWith("raw:") -> findBundled(s)?.name ?: "Default Alarm"
            s.startsWith("mp3_") -> customAudios.firstOrNull { it.id == s }?.name ?: "Custom Audio"
            s.startsWith("sys:") -> systemTones.firstOrNull { it.id == s }?.title ?: "Phone Tone"
            else -> "Default Alarm"
        }
    }

    fun alarmAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun speechAudioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun applyTtsLanguage(e: TextToSpeech, lang: String) {
        val code = lang.ifBlank { "hi-IN" }
        val primary = Locale.forLanguageTag(code)
        val r1 = runCatching { e.setLanguage(primary) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (r1 >= TextToSpeech.LANG_AVAILABLE) return
        val base = Locale.forLanguageTag(code.substringBefore('-'))
        val r2 = runCatching { e.setLanguage(base) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (r2 >= TextToSpeech.LANG_AVAILABLE) return
        if (r1 == TextToSpeech.LANG_MISSING_DATA || r2 == TextToSpeech.LANG_MISSING_DATA) {
            runCatching { e.setLanguage(primary) }
            return
        }
        runCatching { e.language = Locale.getDefault() }
    }

    fun configureMediaPlayer(ctx: Context, mp: MediaPlayer, soundId: String, voiceClipId: String = ""): Boolean {
        fun trySet(block: () -> Unit): Boolean {
            mp.setAudioAttributes(alarmAudioAttributes())
            if (runCatching(block).isSuccess) return true
            runCatching { mp.reset() }
            return false
        }
        if (voiceClipId.isNotEmpty()) {
            val vf = findVoiceClip(ctx, voiceClipId) ?: return false
            return trySet { mp.setDataSource(vf.absolutePath) }
        }
        val norm = normalizeSoundId(soundId)
        if (norm == "none") return false
        if (norm.startsWith("raw:")) {
            findBundled(norm)?.let { bt ->
                if (trySet { ctx.resources.openRawResourceFd(bt.resId)!!.use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) } }) return true
            }
        }
        if (norm.startsWith("mp3_")) {
            findCustomAudio(ctx, norm)?.let { cf -> if (trySet { mp.setDataSource(cf.absolutePath) }) return true }
        }
        if (norm.startsWith("sys:") && norm != "sys:default") {
            if (trySet { mp.setDataSource(ctx, Uri.parse(norm.removePrefix("sys:"))) }) return true
        }
        resolveDefaultSystemUri(ctx)?.let { u -> if (trySet { mp.setDataSource(ctx, u) }) return true }
        getSystemAlarmTones(ctx).firstOrNull()?.let { st ->
            if (trySet { mp.setDataSource(ctx, Uri.parse(st.id.removePrefix("sys:"))) }) return true
        }
        return false
    }
}

class AudioController(private val appCtx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val tokenGen = AtomicInteger(0)
    private var player: MediaPlayer? = null
    private var autoStopTask: Runnable? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingTts: (() -> Unit)? = null
    private var onTtsDone: (() -> Unit)? = null
    private var recorder: MediaRecorder? = null
    private var recTmpPath: String? = null
    private var recId: String? = null

    private fun releasePlayer() {
        autoStopTask?.let { main.removeCallbacks(it) }; autoStopTask = null
        player?.let { mp ->
            runCatching { mp.setOnPreparedListener(null); mp.setOnCompletionListener(null); mp.setOnErrorListener(null) }
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }

    private fun stopInternal() {
        releasePlayer(); pendingTts = null; onTtsDone = null
        runCatching { tts?.stop() }
    }

    fun stopPreview() { tokenGen.incrementAndGet(); stopInternal() }

    fun previewTone(soundId: String, voiceClipId: String = "", onEnded: () -> Unit = {}) {
        val tok = tokenGen.incrementAndGet()
        stopInternal()
        if (soundId == "none" && voiceClipId.isEmpty()) { onEnded(); return }
        val mp = MediaPlayer()
        if (!ToneRepo.configureMediaPlayer(appCtx, mp, soundId, voiceClipId) || tokenGen.get() != tok) {
            runCatching { mp.release() }; onEnded(); return
        }
        player = mp
        mp.isLooping = voiceClipId.isEmpty()
        fun finish() { if (tokenGen.get() == tok) { stopPreview(); onEnded() } }
        mp.setOnPreparedListener { ready ->
            if (tokenGen.get() != tok || player !== ready) { runCatching { ready.release() }; return@setOnPreparedListener }
            runCatching {
                ready.setVolume(0.95f, 0.95f); ready.start()
                if (voiceClipId.isEmpty()) {
                    val task = Runnable { finish() }
                    autoStopTask = task
                    main.postDelayed(task, 12_000L)
                }
            }.onFailure { finish() }
        }
        mp.setOnCompletionListener { finish() }
        mp.setOnErrorListener { _, _, _ -> finish(); true }
        runCatching { mp.prepareAsync() }.onFailure { finish() }
    }

    fun previewTts(text: String, lang: String, rate: Float, pitch: Float, onEnded: () -> Unit = {}) {
        val clean = text.trim(); if (clean.isEmpty()) { onEnded(); return }
        val tok = tokenGen.incrementAndGet()
        stopInternal(); onTtsDone = onEnded
        val speakNow: () -> Unit = {
            if (tokenGen.get() == tok) {
                val e = tts
                if (e == null) onEnded() else runCatching {
                    e.setAudioAttributes(ToneRepo.speechAudioAttributes())
                    ToneRepo.applyTtsLanguage(e, lang)
                    e.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
                    e.setPitch(pitch.coerceIn(0.7f, 1.4f))
                    val p = Bundle().apply {
                        putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                    }
                    val ok = e.speak(clean, TextToSpeech.QUEUE_FLUSH, p, "PREV_$tok") == TextToSpeech.SUCCESS
                    if (!ok) main.post { if (tokenGen.get() == tok) { val cb = onTtsDone; onTtsDone = null; cb?.invoke() } }
                }.onFailure { main.post { if (tokenGen.get() == tok) { val cb = onTtsDone; onTtsDone = null; cb?.invoke() } } }
            }
        }
        if (tts == null) {
            pendingTts = speakNow
            tts = TextToSpeech(appCtx) { st ->
                main.post {
                    if (st == TextToSpeech.SUCCESS) {
                        ttsReady = true
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) {}
                            override fun onDone(id: String?) { main.post { if (id == "PREV_${tokenGen.get()}") { val cb = onTtsDone; onTtsDone = null; cb?.invoke() } } }
                            @Deprecated("Deprecated in Java") override fun onError(id: String?) { onDone(id) }
                            override fun onError(id: String?, code: Int) { onDone(id) }
                        })
                        val act = pendingTts; pendingTts = null; act?.invoke()
                    } else { val cb = onTtsDone; onTtsDone = null; pendingTts = null; cb?.invoke() }
                }
            }
        } else if (ttsReady) speakNow() else pendingTts = speakNow
    }

    @Suppress("DEPRECATION")
    fun startRecording(alarmId: String): Boolean {
        if (ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return false
        stopPreview(); stopRecording(false)
        return try {
            val tmp = File(appCtx.filesDir, "voice_${ToneRepo.safeId(alarmId)}_tmp.m4a").apply { if (exists()) delete() }
            val mr = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(appCtx) else MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100); setAudioEncodingBitRate(128000)
                setMaxDuration(30_000); setOutputFile(tmp.absolutePath)
                prepare(); start()
            }
            recorder = mr; recTmpPath = tmp.absolutePath; recId = alarmId; true
        } catch (_: Exception) { stopRecording(false); false }
    }

    fun stopRecording(save: Boolean): Boolean {
        val ok = recorder?.let { mr -> runCatching { mr.stop() }.isSuccess.also { runCatching { mr.release() } } } ?: false
        recorder = null
        val path = recTmpPath; val id = recId; recTmpPath = null; recId = null
        if (path != null && id != null) {
            val tmp = File(path)
            if (save && ok && tmp.exists() && tmp.length() > 350L) {
                ToneRepo.deleteVoiceClips(appCtx, id)
                return tmp.renameTo(File(appCtx.filesDir, "voice_${ToneRepo.safeId(id)}.m4a"))
            }
            tmp.delete()
        }
        return false
    }

    fun release() {
        stopPreview(); stopRecording(false)
        runCatching { tts?.setOnUtteranceProgressListener(null); tts?.shutdown() }
        tts = null; ttsReady = false
    }
}

object TimeUtils {
    fun fmt12(h24: Int, m: Int): Triple<String, String, String> =
        Triple((if (h24 % 12 == 0) 12 else h24 % 12).toString().padStart(2, '0'), m.toString().padStart(2, '0'), if (h24 >= 12) "PM" else "AM")

    fun nextTriggerMs(h24: Int, m: Int, days: List<Int>, bufferMs: Long = 1500L): Long {
        val now = System.currentTimeMillis() + bufferMs
        val base = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h24); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (days.isEmpty()) { if (base.timeInMillis <= now) base.add(Calendar.DAY_OF_YEAR, 1); return base.timeInMillis }
        val allowed = days.toSet()
        for (off in 0..7) {
            val c = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, off) }
            if (c.timeInMillis > now && allowed.contains(c.get(Calendar.DAY_OF_WEEK) - 1)) return c.timeInMillis
        }
        return -1L
    }

    fun formatCountdown(targetMs: Long): String {
        val mins = ceil((targetMs - System.currentTimeMillis()) / 60_000.0).toLong()
        if (mins <= 1L) return "in less than 1 min"
        val d = mins / 1440L; val h = (mins % 1440L) / 60L; val m = mins % 60L
        val parts = buildList {
            if (d > 0L) add("$d ${if (d == 1L) "day" else "days"}")
            if (h > 0L) add("$h hr")
            if (m > 0L && d == 0L) add("$m min")
        }
        return "in ${parts.joinToString(" ")}"
    }

    fun repeatLabel(days: List<Int>): String = when (days.distinct().sorted()) {
        emptyList<Int>() -> "Once"
        listOf(0, 1, 2, 3, 4, 5, 6) -> "Every day"
        listOf(1, 2, 3, 4, 5) -> "Mon–Fri"
        listOf(0, 6) -> "Weekends"
        else -> days.distinct().sorted().joinToString(", ") { DAY_NAMES[it] }
    }

    fun formatShortTime(lang: String): String {
        val cal = Calendar.getInstance()
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return when (lang) {
            "hi-IN" -> {
                val part = when (h24) {
                    in 4..11 -> "सुबह के"
                    in 12..15 -> "दोपहर के"
                    in 16..19 -> "शाम के"
                    else -> "रात के"
                }
                if (m == 0) "$part $h12 बजे" else "$part $h12 बजकर $m मिनट"
            }
            "gu-IN" -> {
                val part = when (h24) {
                    in 4..11 -> "સવારના"
                    in 12..15 -> "બપોરના"
                    in 16..19 -> "સાંજના"
                    else -> "રાતના"
                }
                if (m == 0) "$part $h12 વાગ્યા" else "$part $h12 વાગીને $m મિનિટ"
            }
            else -> {
                val ap = if (h24 >= 12) "PM" else "AM"
                if (m == 0) "$h12 o'clock $ap" else "$h12:${m.toString().padStart(2, '0')} $ap"
            }
        }
    }
}

object VoiceParser {
    private val IC = RegexOption.IGNORE_CASE
    private val PUNCT = charArrayOf(',', '.', '?', '!', '।', ';', '"', '\'')

    private data class TimeHit(
        val hour: Int,
        val minute: Int,
        val isRelative: Boolean,
        val range: IntRange,
        val quality: Int,
        val explicitAm: Boolean = false,
        val explicitPm: Boolean = false
    )

    private val EN_TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50)
    private val EN_ONES = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9
    )

    private val NUM_WORDS = mapOf(
        // Hindi 0-59 + common variants
        "शून्य" to "0", "जीरो" to "0", "एक" to "1", "दो" to "2", "तीन" to "3", "चार" to "4",
        "पांच" to "5", "पाँच" to "5", "छह" to "6", "छ" to "6", "छे" to "6", "सात" to "7", "आठ" to "8", "नौ" to "9",
        "दस" to "10", "ग्यारह" to "11", "बारह" to "12", "तेरह" to "13", "चौदह" to "14", "पंद्रह" to "15", "पन्द्रह" to "15",
        "सोलह" to "16", "सत्रह" to "17", "अठारह" to "18", "अट्ठारह" to "18", "उन्नीस" to "19", "बीस" to "20",
        "इक्कीस" to "21", "बाईस" to "22", "तेईस" to "23", "चौबीस" to "24", "पच्चीस" to "25", "छब्बीस" to "26",
        "सत्ताईस" to "27", "अट्ठाईस" to "28", "उनतीस" to "29", "तीस" to "30", "इकतीस" to "31", "बत्तीस" to "32",
        "तैंतीस" to "33", "चौंतीस" to "34", "पैंतीस" to "35", "छत्तीस" to "36", "सैंतीस" to "37", "अड़तीस" to "38",
        "उनतालीस" to "39", "चालीस" to "40", "इकतालीस" to "41", "बयालीस" to "42", "तैंतालीस" to "43", "तितालीस" to "43",
        "चवालीस" to "44", "पैंतालीस" to "45", "छियालीस" to "46", "सैंतालीस" to "47", "अड़तालीस" to "48", "उनचास" to "49",
        "पचास" to "50", "इक्यावन" to "51", "बावन" to "52", "तिरेपन" to "53", "तिरपन" to "53", "चौवन" to "54",
        "पचपन" to "55", "छप्पन" to "56", "सत्तावन" to "57", "अट्ठावन" to "58", "उनसठ" to "59",
        // Gujarati 0-59 + common variants
        "શૂન્ય" to "0", "ઝીરો" to "0", "એક" to "1", "બે" to "2", "ત્રણ" to "3", "ચાર" to "4",
        "પાંચ" to "5", "છ" to "6", "સાત" to "7", "આઠ" to "8", "નવ" to "9", "દસ" to "10",
        "અગિયાર" to "11", "બાર" to "12", "તેર" to "13", "ચૌદ" to "14", "પંદર" to "15", "સોળ" to "16",
        "સત્તર" to "17", "અઢાર" to "18", "ઓગણીસ" to "19", "વીસ" to "20", "એકવીસ" to "21", "બાવીસ" to "22",
        "તેવીસ" to "23", "ત્રેવીસ" to "23", "ચોવીસ" to "24", "પચ્ચીસ" to "25", "છવ્વીસ" to "26", "સત્તાવીસ" to "27",
        "અઠ્ઠાવીસ" to "28", "ઓગણત્રીસ" to "29", "ત્રીસ" to "30", "એકત્રીસ" to "31", "બત્રીસ" to "32", "તેત્રીસ" to "33",
        "ત્રેત્રીસ" to "33", "ચોત્રીસ" to "34", "પાંત્રીસ" to "35", "છત્રીસ" to "36", "સાડત્રીસ" to "37", "આડત્રીસ" to "38",
        "ઓગણચાલીસ" to "39", "ચાલીસ" to "40", "એકતાલીસ" to "41", "બેતાલીસ" to "42", "તેતાલીસ" to "43", "ત્રેતાલીસ" to "43",
        "ચુંમાલીસ" to "44", "ચુમાળીસ" to "44", "પિસ્તાળીસ" to "45", "પિસ્તાલીસ" to "45", "છેતાલીસ" to "46", "છેતાળીસ" to "46",
        "સુડતાલીસ" to "47", "સુડતાળીસ" to "47", "અડતાલીસ" to "48", "અડતાળીસ" to "48", "ઓગણપચાસ" to "49", "પચાસ" to "50",
        "એકાવન" to "51", "બાવન" to "52", "ત્રેપન" to "53", "ચોપન" to "54", "પંચાવન" to "55", "છપ્પન" to "56",
        "સત્તાવન" to "57", "અઠ્ઠાવન" to "58", "ઓગણસાઠ" to "59",
        // English
        "zero" to "0", "one" to "1", "two" to "2", "three" to "3", "four" to "4", "five" to "5",
        "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9", "ten" to "10", "eleven" to "11",
        "twelve" to "12", "thirteen" to "13", "fourteen" to "14", "fifteen" to "15", "sixteen" to "16",
        "seventeen" to "17", "eighteen" to "18", "nineteen" to "19", "twenty" to "20", "thirty" to "30",
        "forty" to "40", "fifty" to "50",
        // Common Romanized
        "ek" to "1", "do" to "2", "be" to "2", "teen" to "3", "tran" to "3", "char" to "4", "chaar" to "4",
        "paanch" to "5", "panch" to "5", "chhe" to "6", "saat" to "7", "aath" to "8", "nau" to "9", "nav" to "9",
        "das" to "10", "gyarah" to "11", "agiyar" to "11", "barah" to "12", "pandrah" to "15", "pandar" to "15",
        "bees" to "20", "pachis" to "25", "pachhis" to "25", "tees" to "30", "chalis" to "40", "pentalis" to "45",
        "pachas" to "50", "tirepan" to "53", "trepan" to "53"
    )

    private val TIME_UNITS = setOf(
        "baje", "bajkar", "bajke", "bjkr", "baj", "baja", "vage", "vagye", "vagya", "vagine", "vagiye",
        "min", "mins", "minute", "minutes", "minit", "minite", "hr", "hrs", "hour", "hours",
        "ghante", "ghanta", "kalak", "kalake", "am", "pm", "a.m.", "p.m.", "a.m", "p.m", "o'clock", "oclock",
        "बजे", "बजकर", "बजके", "बज", "बजा", "मिनट", "मिनिट", "मिंट", "मिनटों", "घंटे", "घंटा", "घण्टे",
        "વાગ્યે", "વાગે", "વાગ્યા", "વાગીને", "વાગી", "મિનિટ", "મિનિટે", "મિનીટ", "મિનીટે", "મિનિટમાં", "કલાક", "કલાકે", "કલાકમાં", "ને"
    )

    private val PREV_TIME_TRIG = setOf(
        "bajkar", "bajke", "bjkr", "baja", "vagine", "vagiye", "saade", "sade", "sadha", "sava", "paune", "pone",
        "बजकर", "बजके", "कर", "के", "साढ़े", "साडे", "सवा", "पौने",
        "વાગીને", "સાડા", "સવા", "પોણા", "in", "after", "past", "to", "at", "around", "about", "by",
        "सुबह", "सवेरे", "दोपहर", "शाम", "रात", "સવારે", "બપોરે", "સાંજે", "રાત્રે", "subah", "shaam", "raat", "dopahar"
    )

    private val NON_TIME_AFTER = setOf(
        "गिलास", "गोली", "गोलियां", "गोलियाँ", "चम्मच", "बार", "रोटी", "दिन", "रुपये", "रुपए", "लोग", "किलो",
        "ગ્લાસ", "ગોળી", "ગોળીઓ", "ચમચી", "વખત", "વાર", "દિવસ", "રૂપિયા", "કિલો",
        "day", "days", "week", "weeks", "month", "months", "time", "times", "glass", "glasses",
        "pill", "pills", "tablet", "tablets", "cup", "cups", "spoon", "rs", "rupees", "km", "kg", "seconds", "sec"
    )

    private val LEFT_ADJ = setOf(
        "सुबह", "सवेरे", "दोपहर", "शाम", "रात", "आज", "कल", "के", "की", "को", "का", "में", "पर", "तक", "से", "ठीक", "करीब", "लगभग",
        "સવારે", "સવારના", "બપોરે", "બપોરના", "સાંજે", "સાંજના", "રાત્રે", "રાતના", "આજે", "કાલે", "ના", "નો", "ની", "એ", "પર", "માં", "બરાબર", "લગભગ",
        "subah", "savere", "savare", "dopahar", "bapore", "shaam", "sham", "sanje", "raat", "ratre",
        "aaj", "kal", "aaje", "kale", "morning", "afternoon", "evening", "night", "tonight",
        "today", "tomorrow", "at", "for", "on", "by", "around", "about", "in", "the", "sharp", "exact", "par", "pe", "ko", "ke", "ka", "ki"
    )

    private val RIGHT_ADJ = setOf(
        "पर", "पे", "को", "तक", "में", "का", "की", "के", "बजे", "सुबह", "सवेरे", "दोपहर", "शाम", "रात", "आज", "कल",
        "એ", "પર", "માં", "ના", "નો", "ની", "વાગ્યે", "વાગે", "વાગ્યા", "સવારે", "બપોરે", "સાંજે", "રાત્રે", "આજે", "કાલે",
        "par", "pe", "ko", "me", "mein", "ka", "ki", "ke", "a.m.", "p.m.", "a.m", "p.m", "am", "pm",
        "sharp", "today", "tomorrow", "tonight", "morning", "afternoon", "evening", "night", "subah", "shaam", "raat", "dopahar"
    )

    private val EDGE_WORDS = setOf(
        "पर", "पे", "को", "से", "में", "का", "की", "के", "कि", "तो", "और", "लिए", "बजे", "बजकर", "बजके",
        "પર", "એ", "માં", "ને", "નો", "ની", "નું", "ના", "કે", "તો", "અને", "માટે", "થી", "વાગ્યે", "વાગે", "વાગ્યા",
        "par", "pe", "ko", "se", "me", "mein", "ka", "ki", "ke", "ki", "to", "aur", "and",
        "at", "on", "in", "for", "of", "that", "about", "then", "please", "alarm", "a.m.", "p.m.", "am", "pm", "is", "are"
    )

    private val SOLO_STOP = setOf(
        "मेरा", "मेरी", "मेरे", "मुझे", "मुझको", "मैं", "हमारा", "हमारी", "हमारे", "हमें", "है", "हैं",
        "મારો", "મારી", "મારું", "મારુ", "મારા", "મારે", "મને", "હું", "અમારે", "અમને", "છે",
        "mera", "meri", "mere", "mujhe", "main", "maro", "mari", "maru", "mara", "mare", "mane",
        "i", "me", "my", "mine", "it", "it's", "we", "our", "is", "the", "a", "an", "set", "alarm", "reminder"
    )

    private val HI_PRONOUNS = mapOf(
        "मेरा" to "आपका", "मेरी" to "आपकी", "मेरे" to "आपके", "मुझे" to "आपको", "मुझको" to "आपको",
        "मैं" to "आप", "मैंने" to "आपने", "हमारा" to "आपका", "हमारी" to "आपकी", "हमारे" to "आपके", "हमें" to "आपको",
        "हूं" to "हैं", "हूँ" to "हैं", "लूंगा" to "लेंगे", "लूँगा" to "लेंगे", "लूंगी" to "लेंगी", "लूँगी" to "लेंगी",
        "करूंगा" to "करेंगे", "करूँगा" to "करेंगे", "करूंगी" to "करेंगी", "जाऊंगा" to "जाएंगे", "जाऊँगा" to "जाएंगे",
        "जाऊंगी" to "जाएंगी", "जाऊँगी" to "जाएंगी", "खाऊंगा" to "खाएंगे", "खाऊंगी" to "खाएंगी",
        "mera" to "aapka", "meri" to "aapki", "mere" to "aapke", "mujhe" to "aapko", "mujhko" to "aapko",
        "main" to "aap", "maine" to "aapne", "hamara" to "aapka", "hamari" to "aapki", "hame" to "aapko",
        "hun" to "hain", "hoon" to "hain"
    )

    private val GU_PRONOUNS = mapOf(
        "મારો" to "તમારો", "મારી" to "તમારી", "મારું" to "તમારું", "મારુ" to "તમારું",
        "મારા" to "તમારા", "મારે" to "તમારે", "મને" to "તમને", "હું" to "તમે", "મેં" to "તમે",
        "અમારો" to "તમારો", "અમારી" to "તમારી", "અમારું" to "તમારું", "અમારા" to "તમારા", "અમારે" to "તમારે", "અમને" to "તમને",
        "છું" to "છો", "છુ" to "છો", "જઈશ" to "જશો", "કરીશ" to "કરશો", "લઈશ" to "લેશો", "ખાઈશ" to "ખાશો",
        "maro" to "tamaro", "mari" to "tamari", "maru" to "tamaru", "mara" to "tamara",
        "mare" to "tamare", "mane" to "tamne", "hu" to "tame", "chhu" to "chho", "chu" to "chho"
    )

    private val EN_PRONOUNS = mapOf(
        "i" to "you", "me" to "you", "my" to "your", "mine" to "yours", "myself" to "yourself",
        "we" to "you", "our" to "your", "ours" to "yours", "us" to "you"
    )

    private val EN_VERBS = setOf(
        "take", "have", "eat", "drink", "call", "check", "go", "start", "stop", "turn", "switch",
        "wake", "get", "send", "pay", "do", "read", "study", "walk", "sleep", "give", "buy",
        "meet", "leave", "open", "close", "pick", "drop", "join", "attend", "finish", "cook",
        "charge", "water", "feed", "lock", "wash", "clean", "submit", "reply", "pray", "meditate",
        "exercise", "prepare", "pack", "book", "order", "run", "drive", "talk", "make", "put", "bring", "wish"
    )

    private val rDanglingTime = Regex(
        """(?<![\p{L}\p{N}])(?:(?:रात|सुबह|शाम|दोपहर|સવારે|સાંજે|રાત્રે|બપોરે|night|morning|evening)\s+(?:(?:के|को|की|ના)\s+)?\d{1,2}(?!\d)|\d{1,2}\s*(?:बजे|बजकर|बजके|વાગ્યે|વાગે|વાગીને|:\d{2}))""",
        IC
    )

    fun parseBest(candidates: List<String>, defaultLang: String = "hi-IN"): ParsedVoice {
        val clean = candidates.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (clean.isEmpty()) return parse("", defaultLang)
        return clean.mapIndexed { idx, txt ->
            val p = parse(txt, defaultLang)
            p.copy(score = p.score - idx * 3)
        }.maxByOrNull { it.score } ?: parse(clean.first(), defaultLang)
    }

    fun parse(raw: String, defaultLang: String = "hi-IN"): ParsedVoice {
        val cal = Calendar.getInstance()
        val norm = normalize(raw)
        if (norm.isEmpty()) {
            cal.add(Calendar.HOUR_OF_DAY, 1)
            return ParsedVoice(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), "", "Alarm", defaultLang, false, "", 0)
        }

        val work = convertTimeWords(norm)
        val isPm = Regex("""\d\s*p\.?\s*m\.?(?![a-z])|(?<![a-z])p\.\s*m\.?(?![a-z])""", IC).containsMatchIn(work)
        val isAm = Regex("""\d\s*a\.?\s*m\.?(?![a-z])|(?<![a-z])a\.\s*m\.?(?![a-z])|(?<![a-z])(?:subah|savere|savare|morning)(?![a-z])|सुबह|सवेरे|સવારે|સવારના""", IC).containsMatchIn(work)
        val isAft = Regex("""(?<![a-z])(?:dopahar|bapore|afternoon|noon)(?![a-z])|दोपहर|બપોરે|બપોરના""", IC).containsMatchIn(work)
        val isEve = Regex("""(?<![a-z])(?:shaam|sham|sanje|evening)(?![a-z])|शाम|સાંજે|સાંજના""", IC).containsMatchIn(work)
        val isNight = Regex("""(?<![a-z])(?:raat|ratre|night|midnight|tonight)(?![a-z])|रात|રાત્રે|રાતના""", IC).containsMatchIn(work)

        val hits = collectTimeHits(work)
        val best = hits.maxWithOrNull(compareBy<TimeHit> { it.quality }.thenBy { -it.range.first })

        var finalH: Int
        var finalM: Int
        var hasTime = false
        if (best == null) {
            cal.add(Calendar.HOUR_OF_DAY, 1)
            finalH = cal.get(Calendar.HOUR_OF_DAY)
            finalM = cal.get(Calendar.MINUTE)
        } else {
            hasTime = true
            if (best.isRelative) {
                val c2 = (cal.clone() as Calendar).apply { add(Calendar.MINUTE, (best.hour * 60 + best.minute).coerceIn(1, 720)) }
                finalH = c2.get(Calendar.HOUR_OF_DAY)
                finalM = c2.get(Calendar.MINUTE)
            } else {
                var h = best.hour
                finalM = best.minute.coerceIn(0, 59)
                if (h in 1..12) {
                    val pm = best.explicitPm || (!best.explicitAm && (isPm || (isEve && h in 4..11) || (isAft && h in 1..5) || (isAft && h == 12) || (isNight && h in 7..11)))
                    val am = best.explicitAm || (!best.explicitPm && !pm && (isAm || (isNight && (h == 12 || h in 1..4))))
                    h = when {
                        pm -> if (h == 12) 12 else h + 12
                        am -> if (h == 12) 0 else h
                        else -> {
                            val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                            val amH = if (h == 12) 0 else h
                            val pmH = if (h == 12) 12 else h + 12
                            val dAm = (((amH * 60 + finalM - nowMin) % 1440) + 1440) % 1440
                            val dPm = (((pmH * 60 + finalM - nowMin) % 1440) + 1440) % 1440
                            val effAm = if (dAm == 0) 1440 else dAm
                            val effPm = if (dPm == 0) 1440 else dPm
                            if (effPm < effAm) pmH else amH
                        }
                    }
                }
                finalH = h.coerceIn(0, 23)
            }
        }

        val rest = if (best != null) stripWithNeighbors(work, best.range) else work
        val hadDangling = hasTime && rDanglingTime.containsMatchIn(rest)
        val isWake = Regex("""(?<![a-z])wake\s+(?:me\s+)?up(?![a-z])|(?:मुझे\s*)?(?:उठा(?:ओ|ना|दो|\s*दो|\s*देना|\s*दीजिए)|जगा(?:\s*देना|\s*दो|ना))|(?:મને\s*)?(?:ઉઠાડ(?:જો|જે|ો)|જગાડ(?:જો|જે|ો))""", IC)
            .containsMatchIn(work)
        val body = cleanFillers(stripDanglingTime(rest, hasTime))
        val lang = detectLang(body, defaultLang)
        val message = when (lang) {
            "gu-IN" -> formatGujarati(body, isWake)
            "en-IN" -> formatEnglish(body, isWake)
            else -> formatHindi(body, isWake)
        }
        val title = makeTitle(body, lang, isWake)
        var score = (best?.quality ?: 0) + (if (message.isNotEmpty()) 15 else 0)
        if (hadDangling) score -= 45
        if (best != null && !best.isRelative && best.hour == 0 && !best.explicitAm && !isNight && !Regex("""\b00:""").containsMatchIn(work)) {
            score -= 25
        }
        return ParsedVoice(finalH, finalM, message, title, lang, hasTime, norm, score)
    }

    private fun collectTimeHits(work: String): List<TimeHit> {
        val hits = mutableListOf<TimeHit>()
        val strongRanges = mutableListOf<IntRange>()

        fun addAbs(h: Int?, m: Int?, r: IntRange, q: Int, seg: String = work.substring(r)) {
            if (h == null || m == null || h !in 0..23 || m !in 0..59) return
            val lo = seg.lowercase(Locale.ROOT)
            val exAm = Regex("""\ba\.?\s*m\.?$""").containsMatchIn(lo) || Regex("""\da\.?\s*m\.?(?![a-z])""").containsMatchIn(lo)
            val exPm = Regex("""\bp\.?\s*m\.?$""").containsMatchIn(lo) || Regex("""\dp\.?\s*m\.?(?![a-z])""").containsMatchIn(lo)
            hits.add(TimeHit(h, m, false, r, q, exAm, exPm))
            if (q >= 90) strongRanges.add(r)
        }

        fun nextWord(r: IntRange): String = work.substring((r.last + 1).coerceAtMost(work.length))
            .trimStart().substringBefore(' ').trim(*PUNCT).lowercase(Locale.ROOT)

        fun prevWord(r: IntRange): String = work.substring(0, r.first)
            .trimEnd().substringAfterLast(' ').trim(*PUNCT).lowercase(Locale.ROOT)

        fun overlapsStrong(r: IntRange): Boolean = strongRanges.any { r.first <= it.last && r.last >= it.first }

        val minUnit = """(?:मिनट|मिनिट|मिंट|मिनटों|મિનિટે|મિનિટ|મિનીટે|મિનીટ|minutes?|mins?|min|minite?)"""
        val hrUnit = """(?:घंटा|घंटे|घण्टे|घंटों|કલાક|કલાકે|hours?|hrs?|hr|ghanta|ghante|kalak)"""
        val bajeUnit = """(?:बजे|baje|વાગ્યે|વાગે|વાગ્યા|vage|vagye|vagya)"""
        val endB = """(?=$|[\s,?.!।;:])"""
        val period = """(?:सुबह|सवेरे|दोपहर|शाम|रात|સવારે|સવારના|બપોરે|બપોરના|સાંજે|સાંજના|રાત્રે|રાતના|subah|savere|savare|dopahar|bapore|shaam|sham|sanje|raat|ratre|at|for|around|about|by)"""

        // 1. Absolute compound times (highest priority)
        val rBajkar = Regex("""(?<!\d)(\d{1,2})\s*(?:बज\s*कर|बज\s*के|बजे\s*के|बजा|bajkar|bajke|bjkr|baja|વાગી\s*ને|વાગે\s*ને|vagine|vagiye)\s*(\d{1,2})(?:\s*$minUnit)?$endB""", IC)
        rBajkar.findAll(work).forEach { m -> addAbs(m.groupValues[1].toIntOrNull(), m.groupValues[2].toIntOrNull(), m.range, 100, m.value) }

        val rVagyeMin = Regex("""(?<!\d)(\d{1,2})\s*$bajeUnit\s*(\d{1,2})\s*$minUnit$endB""", IC)
        rVagyeMin.findAll(work).forEach { m -> addAbs(m.groupValues[1].toIntOrNull(), m.groupValues[2].toIntOrNull(), m.range, 98, m.value) }

        val rGujNe = Regex("""(?<!\d)(\d{1,2})\s+ને\s+(\d{1,2})(?:\s*(?:$minUnit|એ))?$endB""", IC)
        rGujNe.findAll(work).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            if (h in 1..12) addAbs(h, m.groupValues[2].toIntOrNull(), m.range, 96, m.value)
        }

        val rColon = Regex("""(?<![\d₹$])(\d{1,2})[:.](\d{2})(?!\d)(?:\s*[ap]\.?\s*m\.?)?(?:\s*(?:$minUnit|$bajeUnit))?$endB""", IC)
        rColon.findAll(work).forEach { m -> addAbs(m.groupValues[1].toIntOrNull(), m.groupValues[2].toIntOrNull(), m.range, 95, m.value) }

        val rHalf = Regex("""(?<!\S)(साढ़े|साडे|saade|sade|sadha|સાડા|सवा|sava|સવા|पौने|paune|pone|પોણા)\s*(\d{1,2})(?:\s*$bajeUnit)?$endB""", IC)
        rHalf.findAll(work).forEach { m ->
            val kw = m.groupValues[1].lowercase(Locale.ROOT)
            val n = m.groupValues[2].toIntOrNull() ?: return@forEach
            if (n in 1..12) when (kw) {
                "सवा", "sava", "સવા" -> addAbs(n, 15, m.range, 92, m.value)
                "पौने", "paune", "pone", "પોણા" -> addAbs(if (n == 1) 12 else n - 1, 45, m.range, 92, m.value)
                else -> addAbs(n, 30, m.range, 92, m.value)
            }
        }

        val rFixedHalf = Regex("""(?<!\S)(डेढ़|dedh|દોઢ|dodh|ढाई|dhai|અઢી|adhi)(?:\s*$bajeUnit)?$endB""", IC)
        rFixedHalf.findAll(work).forEach { m ->
            val kw = m.groupValues[1].lowercase(Locale.ROOT)
            addAbs(if (kw in setOf("ढाई", "dhai", "અઢી", "adhi")) 2 else 1, 30, m.range, 92, m.value)
        }

        val rEnFrac = Regex("""(?<![a-z])(quarter\s+past|quarter\s+to|half\s+past)\s*(\d{1,2})(?:\s*[ap]\.?\s*m\.?)?$endB""", IC)
        rEnFrac.findAll(work).forEach { m ->
            val kw = m.groupValues[1].lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
            val n = m.groupValues[2].toIntOrNull() ?: return@forEach
            if (n in 1..12) when (kw) {
                "quarter past" -> addAbs(n, 15, m.range, 92, m.value)
                "quarter to" -> addAbs(if (n == 1) 12 else n - 1, 45, m.range, 92, m.value)
                else -> addAbs(n, 30, m.range, 92, m.value)
            }
        }

        val rNoonMid = Regex("""(?<![a-z])(midnight|noon)(?![a-z])""", IC)
        rNoonMid.findAll(work).forEach { m ->
            val h = if (m.groupValues[1].equals("midnight", true)) 0 else 12
            hits.add(TimeHit(h, 0, false, m.range, 88, explicitAm = h == 0, explicitPm = h == 12))
        }

        // 2. Simple clock times ("8 बजे", "8:00", "8 PM")
        val rSpaceUnit = Regex("""(?<!\d)(\d{1,2})\s+(\d{2})\s*(?:$minUnit|$bajeUnit|[ap]\.?\s*m\.?|पर|पे|को|એ|par|pe|ko)$endB""", IC)
        rSpaceUnit.findAll(work).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            if (h in 1..12 && !overlapsStrong(m.range)) addAbs(h, m.groupValues[2].toIntOrNull(), m.range, 89, m.value)
        }

        val rSimple = Regex("""(?<!\d)(\d{1,2})\s*(?:$bajeUnit|o'?clock|[ap]\.?\s*m\.?)$endB""", IC)
        rSimple.findAll(work).forEach { m ->
            if (!overlapsStrong(m.range)) addAbs(m.groupValues[1].toIntOrNull(), 0, m.range, 86, m.value)
        }

        // 3. Relative times (below explicit clock times so "8 बजकर 53 मिनट में" never triggers relative!)
        val rHalfHr = Regex("""(?:in\s+)?half\s+an\s+hour(?:\s+(?:later|from\s+now))?|आधे\s+घंटे\s*(?:बाद|में)|અડધા\s+કલાક\s*(?:પછી|માં)|aadhe\s+ghante\s*(?:baad|bad|mein|me)""", IC)
        rHalfHr.findAll(work).forEach { m -> hits.add(TimeHit(0, 30, true, m.range, 85)) }

        val rOneHr = Regex("""(?<![a-z])(?:in|after)\s+an?\s+hour$endB""", IC)
        rOneHr.findAll(work).forEach { m -> hits.add(TimeHit(1, 0, true, m.range, 85)) }

        val rRelPre = Regex("""(?<![a-z])(?:in|after)\s+(?:(\d{1,2})\s*$hrUnit(?:\s*(?:and\s+)?(\d{1,3})\s*$minUnit)?|(\d{1,3})\s*$minUnit)$endB""", IC)
        rRelPre.findAll(work).forEach { m ->
            if (overlapsStrong(m.range)) return@forEach
            val t = (m.groupValues[1].toIntOrNull() ?: 0) * 60 + (m.groupValues[2].toIntOrNull() ?: 0) + (m.groupValues[3].toIntOrNull() ?: 0)
            if (t > 0) hits.add(TimeHit(t / 60, t % 60, true, m.range, 85))
        }

        val rRelPost = Regex("""(?<!\d)(?:(\d{1,2})\s*$hrUnit(?:\s*(?:और|અને|and)?\s*(\d{1,3})\s*$minUnit)?|(\d{1,3})\s*$minUnit)\s*(?:बाद|में|પછી|માં|baad|bad|pachi|later|from\s+now|mein|me)$endB""", IC)
        val relBlockPrev = setOf("बजकर", "बजके", "बजे", "कर", "કે", "વાગીને", "વાગ્યે", "વાગે", "ને", "bajkar", "bajke", "baje", "vagine", "vage")
        rRelPost.findAll(work).forEach { m ->
            if (overlapsStrong(m.range) || prevWord(m.range) in relBlockPrev) return@forEach
            val t = (m.groupValues[1].toIntOrNull() ?: 0) * 60 + (m.groupValues[2].toIntOrNull() ?: 0) + (m.groupValues[3].toIntOrNull() ?: 0)
            if (t > 0) hits.add(TimeHit(t / 60, t % 60, true, m.range, 84))
        }

        // 4. Space-separated hours & 2-digit minutes with context ("रात के 8 53 मुझे दवाई...")
        val rSpacePre = Regex("""(?<![\p{L}\p{N}])$period\s+(?:(?:के|को|की|का|ના|the)\s+)?(\d{1,2})\s+(\d{2})(?:\s*$minUnit)?$endB""", IC)
        rSpacePre.findAll(work).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            if (h in 1..12 && !overlapsStrong(m.range) && nextWord(m.range) !in NON_TIME_AFTER) {
                addAbs(h, m.groupValues[2].toIntOrNull(), m.range, 78, m.value)
            }
        }

        val rLeadSpace = Regex("""^(\d{1,2})\s+(\d{2})(?:\s*$minUnit)?$endB""", IC)
        rLeadSpace.findAll(work).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            if (h in 1..12 && !overlapsStrong(m.range) && nextWord(m.range) !in NON_TIME_AFTER) {
                addAbs(h, m.groupValues[2].toIntOrNull(), m.range, 74, m.value)
            }
        }

        // 5. Bare contextual hour ("रात के 8 मुझे दवाई", "at 7 call mom")
        val rBareAfter = Regex("""(?<![\p{L}\p{N}])$period\s+(?:(?:के|को|की|का|ના|the)\s+)?(\d{1,2})$endB""", IC)
        rBareAfter.findAll(work).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            if (h in 1..12 && !overlapsStrong(m.range) && nextWord(m.range) !in NON_TIME_AFTER) {
                addAbs(h, 0, m.range, 62, m.value)
            }
        }

        val rBarePost = Regex("""(?<!\d)(\d{1,2})\s*(?:पर|पे|को|એ|પર|par|pe|ko)$endB""", IC)
        rBarePost.findAll(work).forEach { m ->
            val h = m.groupValues[1].toIntOrNull()
            if (h in 1..12 && !overlapsStrong(m.range)) addAbs(h, 0, m.range, 56, m.value)
        }

        // 6. Single bare hour only if utterance has almost nothing else ("8", "alarm 7")
        if (hits.isEmpty()) {
            val rOnly = Regex("""^(?:alarm\s+|अलार्म\s+|અલાર્મ\s+|એલાર્મ\s+)?(\d{1,2})$""", IC)
            rOnly.find(work)?.let { m -> addAbs(m.groupValues[1].toIntOrNull(), 0, m.range, 40, m.value) }
        }
        return hits
    }

    private fun normalize(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            sb.append(
                when (ch) {
                    in '\u0966'..'\u096F' -> ('0'.code + (ch.code - 0x0966)).toChar()
                    in '\u0AE6'..'\u0AEF' -> ('0'.code + (ch.code - 0x0AE6)).toChar()
                    '\u2018', '\u2019' -> '\''
                    '\u201C', '\u201D' -> '"'
                    '\u00A0' -> ' '
                    else -> ch
                }
            )
        }
        return sb.toString().replace(Regex("""\s+"""), " ").trim()
    }

    private fun convertTimeWords(s: String): String {
        val raw = s.split(" ").filter { it.isNotEmpty() }.toMutableList()
        // Merge English compound numbers like "twenty five" -> "25" or "twenty-five" -> "25"
        val merged = mutableListOf<String>()
        var i = 0
        while (i < raw.size) {
            val tok = raw[i]
            val trail = tok.takeLastWhile { it in PUNCT }
            val core = tok.dropLast(trail.length).lowercase(Locale.ROOT)
            if ('-' in core) {
                val sp = core.split('-')
                if (sp.size == 2 && sp[0] in EN_TENS && sp[1] in EN_ONES) {
                    merged.add("${EN_TENS[sp[0]]!! + EN_ONES[sp[1]]!!}$trail")
                    i++; continue
                }
            }
            if (trail.isEmpty() && core in EN_TENS && i + 1 < raw.size) {
                val nTok = raw[i + 1]
                val nTrail = nTok.takeLastWhile { it in PUNCT }
                val nCore = nTok.dropLast(nTrail.length).lowercase(Locale.ROOT)
                if (nCore in EN_ONES) {
                    merged.add("${EN_TENS[core]!! + EN_ONES[nCore]!!}$nTrail")
                    i += 2; continue
                }
            }
            merged.add(tok); i++
        }

        // Convert "eight oh five" -> "8 05"
        val out = mutableListOf<String>()
        i = 0
        while (i < merged.size) {
            val c0 = merged[i].trim(*PUNCT).lowercase(Locale.ROOT)
            val c1 = merged.getOrNull(i + 1)?.trim(*PUNCT)?.lowercase(Locale.ROOT).orEmpty()
            val c2 = merged.getOrNull(i + 2)?.trim(*PUNCT)?.lowercase(Locale.ROOT).orEmpty()
            val h = (c0.toIntOrNull() ?: NUM_WORDS[c0]?.toIntOrNull())
            val m = (c2.toIntOrNull() ?: NUM_WORDS[c2]?.toIntOrNull())
            if (h in 1..12 && (c1 == "oh" || c1 == "zero" || c1 == "0") && m in 1..9) {
                val t2 = merged[i + 2].takeLastWhile { it in PUNCT }
                out.add("$h"); out.add("0$m$t2")
                i += 3; continue
            }
            out.add(merged[i]); i++
        }

        // Convert number words that appear in a time context
        for (idx in out.indices) {
            val tok = out[idx]
            val lead = tok.takeWhile { it in PUNCT }
            val trail = tok.drop(lead.length).takeLastWhile { it in PUNCT }
            val core = tok.drop(lead.length).dropLast(trail.length).lowercase(Locale.ROOT)
            val digit = NUM_WORDS[core] ?: continue
            val prev = out.getOrNull(idx - 1)?.trim(*PUNCT)?.lowercase(Locale.ROOT).orEmpty()
            val next = out.getOrNull(idx + 1)?.trim(*PUNCT)?.lowercase(Locale.ROOT).orEmpty()
            if (next in NON_TIME_AFTER && next !in TIME_UNITS) continue
            val gujNe = prev == "ને" && out.getOrNull(idx - 2)?.trim(*PUNCT)?.toIntOrNull() in 1..12
            val prevIsHr = prev.toIntOrNull() in 1..12 && digit.toIntOrNull() in 10..59
            val nextIsMin = (NUM_WORDS[next]?.toIntOrNull() in 10..59 || next.toIntOrNull() in 10..59) && digit.toIntOrNull() in 1..12
            if (next in TIME_UNITS || prev in PREV_TIME_TRIG || gujNe || prevIsHr || nextIsMin) {
                out[idx] = "$lead$digit$trail"
            }
        }
        return out.joinToString(" ")
    }

    private fun stripWithNeighbors(text: String, range: IntRange): String {
        val left = text.substring(0, range.first).trim().split(" ").filter { it.isNotEmpty() }.toMutableList()
        val right = text.substring((range.last + 1).coerceAtMost(text.length)).trim().split(" ").filter { it.isNotEmpty() }.toMutableList()
        while (left.isNotEmpty() && left.last().trim(*PUNCT).lowercase(Locale.ROOT) in LEFT_ADJ) left.removeAt(left.lastIndex)
        while (right.isNotEmpty() && right.first().trim(*PUNCT).lowercase(Locale.ROOT) in RIGHT_ADJ) right.removeAt(0)
        if (right.size >= 3 && right[0].equals("in", true) && right[1].equals("the", true) &&
            right[2].trim(*PUNCT).lowercase(Locale.ROOT) in setOf("morning", "afternoon", "evening", "night")
        ) {
            repeat(3) { right.removeAt(0) }
        }
        return (left + right).joinToString(" ").replace(Regex("""\s+"""), " ").trim()
    }

    private fun stripDanglingTime(rest: String, hasTime: Boolean): String {
        if (!hasTime || rest.isBlank()) return rest
        var s = rest
        s = Regex("""^(?:आज|कल|આજે|કાલે)?\s*(?:रात|सुबह|शाम|दोपहर|સવારે|સવારના|સાંજે|સાંજના|રાત્રે|રાતના|બપોરે)\s*(?:के|को|की|ના)?\s*\d{1,2}\s*(?:बजे|बजकर|बजके|વાગ્યે|વાગે|વાગીને)?\s+""").replace(s, "")
        s = Regex("""^\d{1,2}\s*(?:बजे|बजकर|बजके|વાગ્યે|વાગે|વાગીને|baje|vage)\s*(?:पर|पे|को|એ|પર)?\s+""", IC).replace(s, "")
        return s.trim()
    }

    private fun cleanFillers(rest: String): String {
        var b = rest
        val fillers = listOf(
            Regex("""(?<![a-z])(?:please|hey|ok|okay|can you|could you)\s+""", IC),
            Regex("""(?<![a-z])(?:set|add|create|put|make|schedule)\s+(?:an?\s+|me\s+an?\s+)?(?:alarm|reminder)(?:\s+(?:for|at|on|to|that|saying|about))?(?=$|\s)""", IC),
            Regex("""(?<![a-z])remind\s+me(?:\s+(?:to|about|for|that|of))?(?=$|\s)""", IC),
            Regex("""(?<![a-z])wake\s+(?:me\s+)?up(?:\s+(?:for|to|about))?(?=$|\s)""", IC),
            Regex("""(?<![a-z])(?:tell|say|speak)(?:\s+to)?\s+me(?:\s+that)?(?=$|\s)""", IC),
            Regex("""(?:प्लीज|कृपया|जरा)\s*"""),
            Regex("""(?:का|की|के\s+लिए)?\s*अलार्म\s*(?:सेट\s*(?:करो|करना\s*है|करना|कर\s*दो|कर\s*दीजिए|कर\s*देना)|लगाओ|लगा\s*दो|लगा\s*देना|लगाना|रखो|रख\s*दो)?"""),
            Regex("""(?:मुझे|मुझको|हमें)?\s*याद\s*(?:दिलाना|दिला\s*देना|दिला\s*दो|दिलाओ|दिला\s*दीजिए|करवाना|करा\s*देना)"""),
            Regex("""(?:मुझे|मुझको)?\s*(?:उठा(?:ओ|\s*दो|\s*देना|\s*दीजिए)|जगा(?:\s*देना|\s*दो|ओ))"""),
            Regex("""(?:और\s+)?(?:बोलना|बोल\s*देना|बोल\s*दो|कहना|कह\s*देना|बताना|बता\s*देना)(?:\s*(?:कि|की))?"""),
            Regex("""(?:પ્લીઝ|કૃપા\s*કરીને|જરા)\s*"""),
            Regex("""(?:નો|ની|નું|માટે)?\s*(?:અલાર્મ|એલાર્મ)\s*(?:મૂકો|મૂકજો|મૂકજે|મૂકી\s*(?:દેજો|દેજે|દો)|સેટ\s*(?:કરો|કરજો|કરી\s*(?:દેજો|દો))|લગાવો|લગાવજો|લગાવી\s*(?:દેજો|દો)|રાખો|રાખજો)?"""),
            Regex("""(?:મને|અમને)?\s*યાદ\s*(?:અપાવજો|અપાવજે|અપાવી\s*(?:દેજો|દેજે|દો)|અપાવો|કરાવજો|કરાવજે|દેવડાવજો)"""),
            Regex("""(?:મને|અમને)?\s*(?:ઉઠાડ(?:જો|જે|ો)|જગાડ(?:જો|જે|ો))"""),
            Regex("""(?:અને\s+)?(?:બોલજો|બોલજે|કહેજો|કહેજે|કહી\s*(?:દેજો|દેજે)|કેહજો|જણાવજો|જણાવી\s*દેજો)(?:\s*કે)?"""),
            Regex("""(?<![a-z])(?:alarm\s*(?:set\s*karo|set\s*kar\s*do|lagao|laga\s*do|muko|mukjo|muki\s*dejo)|yaad\s*(?:dilana|dila\s*dena|dila\s*do|apavjo|apavje))(?=$|\s)""", IC)
        )
        for (p in fillers) b = p.replace(b, " ")
        val parts = b.replace(Regex("""\s+"""), " ").trim().split(" ")
            .map { it.trim(',', '.', '?', '!', '।', '-', ':', ';') }
            .filter { it.isNotEmpty() }.toMutableList()
        while (parts.isNotEmpty() && parts.first().lowercase(Locale.ROOT) in EDGE_WORDS) parts.removeAt(0)
        while (parts.isNotEmpty() && parts.last().lowercase(Locale.ROOT) in EDGE_WORDS) parts.removeAt(parts.lastIndex)
        val joined = parts.joinToString(" ").trim()
        return if (joined.lowercase(Locale.ROOT) in SOLO_STOP) "" else joined
    }

    private fun hasScript(s: String, range: CharRange): Boolean = s.any { it in range }

    private fun detectLang(body: String, fallback: String): String {
        if (body.isBlank()) return fallback
        val gu = body.count { it in '\u0A80'..'\u0AFF' }
        val hi = body.count { it in '\u0900'..'\u097F' }
        val lat = body.count { it in 'a'..'z' || it in 'A'..'Z' }
        if (gu >= 2 && gu >= hi) return "gu-IN"
        if (hi >= 2 && hi > gu) return "hi-IN"
        if (lat >= 2) {
            val lo = body.lowercase(Locale.ROOT)
            if (Regex("""\b(jamvano|jamvanu|khavano|maro|mari|maru|mare|mane|tamare|chhe|che|dava|uthvanu)\b""").containsMatchIn(lo)) return "gu-IN"
            if (Regex("""\b(khane|khana|dawai|dawa|mera|meri|mere|mujhe|uthna|lena|leni|hai|hain|ka|ki|ke|jana|peena|karna)\b""").containsMatchIn(lo)) return "hi-IN"
            return "en-IN"
        }
        return fallback
    }

    private fun swapPronouns(text: String, map: Map<String, String>, ignoreCase: Boolean = false): String {
        val tokens = text.split(" ")
        val out = ArrayList<String>(tokens.size)
        for (tok in tokens) {
            val lead = tok.takeWhile { it in ",.?!।\"'" }
            val core = tok.drop(lead.length).dropLastWhile { it in ",.?!।\"'" }
            val trail = tok.drop(lead.length + core.length)
            val rep = map[if (ignoreCase) core.lowercase(Locale.ROOT) else core]
            out.add(if (rep != null) "$lead$rep$trail" else tok)
        }
        return out.joinToString(" ")
    }

    private fun formatHindi(rawBody: String, isWake: Boolean): String {
        val b = rawBody.trim().trimEnd('।', '.', ',', '?', '!')
        if (b.isEmpty()) return if (isWake) "उठने का समय हो गया है।" else ""
        if (!hasScript(b, '\u0900'..'\u097F')) {
            var s = swapPronouns(b, HI_PRONOUNS, true)
            s = Regex("""\baapka\s+(.+?)\s+ka(?=$|\s)""", IC).replace(s) { "aapke ${it.groupValues[1]} ka" }
            s = Regex("""\b(time|samay)\s+hai$""", IC).replace(s) { "${it.groupValues[1]} ho gaya hai" }
            val lo = s.lowercase(Locale.ROOT)
            s = when {
                Regex("""(?:na|ni|ne)\s+hai$""").containsMatchIn(lo) -> if (lo.contains("aap")) s else "aapko $s"
                Regex("""(?:na|ni|ne)$""").containsMatchIn(lo) -> if (lo.contains("aap")) "$s hai" else "aapko $s hai"
                Regex("""\b(hai|hain|karo|lo|jao|do)$""").containsMatchIn(lo) -> s
                else -> "$s ka samay ho gaya hai"
            }
            return s.replaceFirstChar { it.uppercase(Locale.ROOT) } + "."
        }
        if (b in setOf("उठना है", "उठना", "उठ जाना है", "उठाना है", "जगना है")) return "उठने का समय हो गया है।"
        var s = swapPronouns(b, HI_PRONOUNS)
        s = when {
            Regex("""(टाइम|समय)\s+हो\s+गया$""").containsMatchIn(s) -> "$s है"
            Regex("""(टाइम|समय)\s+है$""").containsMatchIn(s) ->
                Regex("""(टाइम|समय)\s+है$""").replace(s) { "${it.groupValues[1]} हो गया है" }
            Regex("""(ना|नी|ने)\s+हैं?$""").containsMatchIn(s) -> {
                val fixed = if (s.startsWith("आपका ") && !s.contains(" का ") && !s.contains(" की ")) "आपको " + s.removePrefix("आपका ") else s
                if (fixed.contains("आप")) fixed else "आपको $fixed"
            }
            Regex("""ने$""").containsMatchIn(s) && s.length > 3 ->
                if (s.contains("आप")) "$s का समय हो गया है" else "$s का समय हो गया है"
            Regex("""(ना|नी)$""").containsMatchIn(s) ->
                if (s.contains("आप")) "$s है" else "आपको $s है"
            Regex("""(है|हैं|हो|ओ|ए|दो|लो|करो|जाओ|खाओ|पियो|पीओ|लीजिए|कीजिए|जाइए)$""").containsMatchIn(s) -> s
            else -> "$s का समय हो गया है"
        }
        s = Regex("""आपका\s+(.+?)\s+का(?=$|\s)""").replace(s) { "आपके ${it.groupValues[1]} का" }
            .replace("आपके दवाई का", "आपकी दवाई का")
            .replace("आपका दवाई", "आपकी दवाई")
            .replace("खाना का", "खाने का").replace("सोना का", "सोने का")
            .replace("उठना का", "उठने का").replace("जाना का", "जाने का")
            .replace("पीना का", "पीने का").replace("पढ़ना का", "पढ़ने का")
        return "$s।"
    }

    private fun formatGujarati(rawBody: String, isWake: Boolean): String {
        val b = rawBody.trim().trimEnd('.', ',', '?', '!', '।')
        if (b.isEmpty()) return if (isWake) "ઉઠવાનો સમય થઈ ગયો છે." else ""
        if (!hasScript(b, '\u0A80'..'\u0AFF')) {
            var s = swapPronouns(b, GU_PRONOUNS, true)
            s = Regex("""\b(time|samay)\s+(che|chhe)$""", IC).replace(s) { "${it.groupValues[1]} thai gayo chhe" }
            val lo = s.lowercase(Locale.ROOT)
            s = when {
                Regex("""(?:vanu|vani|vano)\s+(?:che|chhe)$""").containsMatchIn(lo) -> if (lo.contains("tamar")) s else "tamare $s"
                Regex("""(?:vanu|vani|vano)$""").containsMatchIn(lo) -> if (lo.contains("tamar")) "$s chhe" else "tamare $s chhe"
                Regex("""\b(che|chhe|chho|karo|lo|jao|jo)$""").containsMatchIn(lo) -> s
                else -> "$s no samay thai gayo chhe"
            }
            return s.replaceFirstChar { it.uppercase(Locale.ROOT) } + "."
        }
        if (b in setOf("ઉઠવાનું છે", "ઉઠવાનું", "ઉઠવું છે", "જાગવાનું છે", "જાગવું છે")) return "ઉઠવાનો સમય થઈ ગયો છે."
        var s = swapPronouns(b, GU_PRONOUNS)
        s = when {
            Regex("""(ટાઈમ|ટાઇમ|સમય)\s+થઈ\s+ગયો$""").containsMatchIn(s) -> "$s છે"
            Regex("""(ટાઈમ|ટાઇમ|સમય)\s+છે$""").containsMatchIn(s) ->
                Regex("""(ટાઈમ|ટાઇમ|સમય)\s+છે$""").replace(s) { "${it.groupValues[1]} થઈ ગયો છે" }
            Regex("""(વાનું|વાની|વાનો|વાના|વું|વી|વો)\s+છે$""").containsMatchIn(s) -> {
                val fixed = if (s.startsWith("તમને ")) "તમારે " + s.removePrefix("તમને ") else s
                if (fixed.contains("તમાર") || fixed.contains("તમને")) fixed else "તમારે $fixed"
            }
            Regex("""(વાનું|વાની|વાનો|વાના|વું|વી|વો)$""").containsMatchIn(s) -> {
                val fixed = if (s.startsWith("તમને ")) "તમારે " + s.removePrefix("તમને ") else s
                if (fixed.contains("તમાર")) "$fixed છે" else "તમારે $fixed છે"
            }
            Regex("""(છે|છો|જો|જે|કરો|લો|જાઓ|ખાઓ|પીઓ)$""").containsMatchIn(s) -> s
            else -> "$s નો સમય થઈ ગયો છે"
        }
        return "$s."
    }

    private fun formatEnglish(rawBody: String, isWake: Boolean): String {
        var s = rawBody.trim().trimEnd('.', ',', '?', '!', '।')
        if (s.isEmpty()) return if (isWake) "It is time to wake up." else ""
        s = s.replace(Regex("""(?<![a-z])(?:i'm|i am)(?![a-z])""", IC), "you are")
            .replace(Regex("""(?<![a-z])(?:i've|i have)(?![a-z])""", IC), "you have")
            .replace(Regex("""(?<![a-z])(?:i'll|i will)(?![a-z])""", IC), "you will")
            .replace(Regex("""(?<![a-z])i'd(?![a-z])""", IC), "you would")
            .replace(Regex("""(?<![a-z])(?:we're|we are)(?![a-z])""", IC), "you are")
        s = swapPronouns(s, EN_PRONOUNS, true)
            .replace(Regex("""(?<![a-z])you\s+(?:am|is)(?![a-z])""", IC), "you are")
            .replace(Regex("""\s+(?:is|are|at|for)$""", IC), "").trim()
        if (s.isEmpty()) return if (isWake) "It is time to wake up." else ""
        val lo = s.lowercase(Locale.ROOT)
        val first = lo.substringBefore(" ")
        val hasVerb = Regex("""\b(is|are|was|will|have|has|need|needs|want|wants|starts|start|begins|begin|ends|should|must|can|going)\b""").containsMatchIn(lo)
        val out = when {
            lo.startsWith("time to ") || lo.startsWith("time for ") || lo.startsWith("it is ") ||
                lo.startsWith("it's ") || lo.startsWith("you ") || lo.startsWith("don't ") ||
                lo.startsWith("do not ") -> s.replaceFirstChar { it.uppercase(Locale.ROOT) }
            lo.startsWith("your ") -> if (hasVerb) s.replaceFirstChar { it.uppercase(Locale.ROOT) } else if (lo.endsWith(" time")) "It is $s" else "It is time for $s"
            first in EN_VERBS -> "Time to ${s.replaceFirstChar { it.lowercase(Locale.ROOT) }}"
            lo.endsWith(" time") -> "It is ${s.replaceFirstChar { it.lowercase(Locale.ROOT) }}"
            else -> "It is time for ${s.replaceFirstChar { it.lowercase(Locale.ROOT) }}"
        }
        return "$out."
    }

    private fun makeTitle(body: String, lang: String, isWake: Boolean): String {
        if (body.isBlank()) return if (!isWake) "Alarm" else when (lang) {
            "gu-IN" -> "ઉઠવાનો સમય"
            "en-IN" -> "Wake up"
            else -> "उठने का समय"
        }
        val lead = setOf(
            "मेरा", "मेरी", "मेरे", "मुझे", "मुझको", "मैं", "हमारा", "हमारी", "हमें",
            "મારો", "મારી", "મારું", "મારુ", "મારા", "મારે", "મને", "હું", "અમારે",
            "mera", "meri", "mere", "mujhe", "maro", "mari", "maru", "mara", "mare", "mane",
            "my", "i", "i'm", "it", "it's", "is", "to", "a", "an", "the"
        )
        val words = body.split(" ").filter { it.isNotEmpty() }.toMutableList()
        while (words.size > 1 && words.first().lowercase(Locale.ROOT) in lead) words.removeAt(0)
        // Strip trailing "है"/"છે" only after a noun phrase (like "खाने का टाइम"), keep after verb ("दवाई लेनी है")
        val trail = setOf("है", "हैं", "છે", "hai", "hain", "che", "chhe")
        if (words.size > 1 && words.last().lowercase(Locale.ROOT) in trail) {
            val prev = words[words.size - 2].lowercase(Locale.ROOT)
            val isVerb = Regex("""(ना|नी|ने|વાનું|વાની|વાનો|વાના|વું|વી|વો|na|ni|ne|vanu|vani|vano)$""").containsMatchIn(prev)
            if (!isVerb) words.removeAt(words.lastIndex)
        }
        return words.joinToString(" ").trim().replaceFirstChar { it.uppercase(Locale.ROOT) }.take(34).ifBlank { "Alarm" }
    }
}

object PermUtils {
    fun check(ctx: Context): PermStatus = PermStatus(
        notifications = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        exactAlarm = Build.VERSION.SDK_INT < 31 || (ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.canScheduleExactAlarms() != false,
        fullScreenIntent = Build.VERSION.SDK_INT < 34 || (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.canUseFullScreenIntent() != false,
        batteryUnrestricted = (ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isIgnoringBatteryOptimizations(ctx.packageName) != false,
        microphone = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    )

    fun openSetting(ctx: Context, type: String) {
        val pkg = Uri.parse("package:${ctx.packageName}")
        val intent = when {
            type == "exactAlarm" && Build.VERSION.SDK_INT >= 31 -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            type == "fullScreen" && Build.VERSION.SDK_INT >= 34 -> Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", pkg)
            type == "battery" -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            type == "notifications" -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
            type == "tts" -> Intent("com.android.settings.TTS_SETTINGS")
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(intent) }.onFailure {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    @Suppress("DEPRECATION")
    fun getVibrator(ctx: Context): Vibrator? = if (Build.VERSION.SDK_INT >= 31)
        (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    else ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    fun haptic(ctx: Context, style: String = "light") {
        runCatching {
            val v = getVibrator(ctx)?.takeIf { it.hasVibrator() } ?: return
            val (ms, amp) = when (style) { "tick" -> 7L to 50; "medium" -> 22L to 135; "heavy" -> 36L to 210; else -> 13L to 80 }
            v.vibrate(VibrationEffect.createOneShot(ms, amp))
        }
    }

    @Suppress("DEPRECATION")
    fun startAlarmVibration(ctx: Context, pattern: String): Vibrator? {
        if (pattern == "none") return null
        return runCatching {
            val v = getVibrator(ctx)?.takeIf { it.hasVibrator() } ?: return null
            val timings = when (pattern) { "gentle" -> longArrayOf(0, 220, 880); "strong" -> longArrayOf(0, 620, 260); else -> longArrayOf(0, 160, 130, 260, 900) }
            val eff = VibrationEffect.createWaveform(timings, 0)
            if (Build.VERSION.SDK_INT >= 33) v.vibrate(eff, VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_ALARM).build())
            else v.vibrate(eff, ToneRepo.alarmAudioAttributes())
            v
        }.getOrNull()
    }
}

object AlarmScheduler {
    fun rescheduleAll(ctx: Context): Long {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return -1L
        PrefsStore.loadReqCodes(ctx).mapNotNull { it.toIntOrNull() }.forEach { code ->
            val pi = PendingIntent.getBroadcast(ctx, code, Intent(ctx, AlarmReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            runCatching { am.cancel(pi) }
        }
        val settings = PrefsStore.loadSettings(ctx)
        val newCodes = mutableSetOf<String>()
        var earliest = Long.MAX_VALUE
        for (a in PrefsStore.loadAlarms(ctx)) {
            if (!a.enabled) continue
            val at = TimeUtils.nextTriggerMs(a.hour24, a.minute, a.days, 8000L)
            if (at <= 0L) continue
            if (at < earliest) earliest = at
            var code = ((a.id.hashCode() and 0x7fffffff) % 80_000) + 100
            while (!newCodes.add(code.toString())) code++
            scheduleExact(ctx, am, code, at, RingPayload.fromAlarm(a, settings, code).toBundle())
        }
        PrefsStore.saveReqCodes(ctx, newCodes)
        return if (earliest == Long.MAX_VALUE) -1L else earliest
    }

    fun onAlarmFired(ctx: Context, firedId: String) {
        if (firedId.isNotEmpty()) {
            val list = PrefsStore.loadAlarms(ctx).toMutableList()
            val idx = list.indexOfFirst { it.id == firedId }
            if (idx >= 0 && list[idx].days.isEmpty() && list[idx].enabled) {
                list[idx] = list[idx].copy(enabled = false)
                PrefsStore.saveAlarms(ctx, list)
                PrefsStore.markFiredOneTime(ctx, firedId)
            }
        }
        rescheduleAll(ctx)
    }

    fun scheduleSnooze(ctx: Context, src: RingPayload, snoozeMin: Int) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val at = System.currentTimeMillis() + snoozeMin.coerceIn(1, 60) * 60_000L
        val cal = Calendar.getInstance().apply { timeInMillis = at }
        val title = if (src.title.endsWith("(Snooze)")) src.title else "${src.title} (Snooze)"
        val code = 90_000 + ((src.id.hashCode() and 0x7fffffff) % 8_000)
        scheduleExact(ctx, am, code, at, src.copy(title = title, hour24 = cal.get(Calendar.HOUR_OF_DAY), minute = cal.get(Calendar.MINUTE), reqCode = code, isSnooze = true, isTest = false).toBundle())
    }

    fun launchTestAlarm(ctx: Context, payload: RingPayload) {
        val i = Intent(ctx, AlarmService::class.java).setAction(AlarmService.ACTION_START).putExtras(payload.copy(isTest = true, reqCode = 98_999).toBundle())
        runCatching { ContextCompat.startForegroundService(ctx, i) }
    }

    private fun scheduleExact(ctx: Context, am: AlarmManager, code: Int, at: Long, extras: Bundle) {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pi = PendingIntent.getBroadcast(ctx, code, Intent(ctx, AlarmReceiver::class.java).putExtras(extras), flags)
        val showPi = PendingIntent.getActivity(ctx, code, Intent(ctx, MainActivity::class.java), flags)
        try { am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showPi), pi) }
        catch (_: SecurityException) { runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) } }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent?) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
                ?.newWakeLock(PowerManager.FULL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE, "SunoAlarm:WakeLock")
                ?.acquire(10_000L)
        }
        val ex = intent?.extras?.let { Bundle(it) } ?: Bundle()
        runCatching { ContextCompat.startForegroundService(context, Intent(context, AlarmService::class.java).setAction(AlarmService.ACTION_START).putExtras(ex)) }
        if (!ex.getBoolean("isSnooze", false) && !ex.getBoolean("isTest", false)) {
            AlarmScheduler.onAlarmFired(context, ex.getString("id", ""))
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        runCatching {
            if ((context.getSystemService(Context.USER_SERVICE) as? UserManager)?.isUserUnlocked == false) return
            AlarmScheduler.rescheduleAll(context)
        }
    }
}

class AlarmService : Service() {
    companion object {
        const val ACTION_START = "com.nbproject.sunoalarm.ACTION_START"
        const val ACTION_STOP = "com.nbproject.sunoalarm.ACTION_STOP"
        const val ACTION_SNOOZE = "com.nbproject.sunoalarm.ACTION_SNOOZE"
        const val CHANNEL_ID = "suno_alarm_ring_v5"
        const val NOTIF_ID = 9001
    }

    private val handler = Handler(Looper.getMainLooper())
    private val audioToken = AtomicInteger(0)
    private var serviceGen = 0
    private var mediaPlayer: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioManager: AudioManager? = null
    private var focusReq: AudioFocusRequest? = null

    private var payload = RingPayload()
    private var stopping = false
    private var speaking = false
    private var fallbackStarted = false
    private var fadeProg = 1f
    private var fadeStart = 0L
    private var uttSeq = 0
    private var activeUttId = ""

    private val fadeTask = object : Runnable {
        override fun run() {
            if (stopping) return
            fadeProg = ((System.currentTimeMillis() - fadeStart) / (payload.fadeInSec.coerceAtLeast(1) * 1000f)).coerceIn(0f, 1f)
            updateVol()
            if (fadeProg < 1f) handler.postDelayed(this, 220L)
        }
    }

    private val watchdog = Runnable {
        if (!stopping) {
            speaking = false
            activeUttId = ""
            updateVol()
            queueSpeak(3200L)
        }
    }

    private val speakTask = Runnable {
        val e = tts
        val txt = spokenText()
        if (stopping || e == null || txt.isEmpty()) return@Runnable
        val id = "SUNO_UTT_${serviceGen}_${uttSeq++}"
        activeUttId = id
        speaking = true
        updateVol()
        val p = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val started = runCatching { e.speak(txt, TextToSpeech.QUEUE_FLUSH, p, id) == TextToSpeech.SUCCESS }.getOrDefault(false)
        handler.removeCallbacks(watchdog)
        if (started) {
            handler.postDelayed(watchdog, 25_000L)
        } else {
            speaking = false
            activeUttId = ""
            updateVol()
            queueSpeak(4000L)
        }
    }

    private val autoStop = Runnable { stopAll() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action ?: ACTION_START) {
            ACTION_STOP -> { stopAll(); return START_NOT_STICKY }
            ACTION_SNOOZE -> {
                val ex = intent?.extras
                val src = if (ex != null && !ex.isEmpty) RingPayload.fromBundle(ex) else payload
                cleanup(); AlarmActivityRef.closeIfOpen()
                if (!src.isTest) AlarmScheduler.scheduleSnooze(this, src, src.snoozeMin)
                stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY
            }
        }
        cleanup()
        serviceGen++
        stopping = false; speaking = false; fallbackStarted = false; activeUttId = ""
        val inc = RingPayload.fromBundle(intent?.extras)
        val allowSound = inc.alarmMode != "vibrate" && inc.alarmMode != "silent"
        val allowVib = (inc.alarmMode == "normal" || inc.alarmMode == "default" || inc.alarmMode == "vibrate") && inc.vibratePattern != "none"
        val voice = if (allowSound && inc.useVoiceClip) ToneRepo.findVoiceClip(this, inc.id) else null
        payload = inc.copy(usingVoiceClip = voice != null)

        runCatching {
            wakeLock = (getSystemService(Context.POWER_SERVICE) as? PowerManager)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SunoAlarm:ServiceLock")
                ?.apply { acquire((payload.autoStopMin + 1) * 60_000L) }
        }

        val full = Intent(this, AlarmActivity::class.java).putExtras(payload.toBundle())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val notif = buildNotification(full)
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(NOTIF_ID, notif)

        if (payload.isTest) runCatching { startActivity(full) }
        if (allowVib) vibrator = PermUtils.startAlarmVibration(this, payload.vibratePattern)
        if (allowSound) {
            runCatching {
                val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching
                audioManager = am
                focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(ToneRepo.alarmAudioAttributes()).setWillPauseWhenDucked(false).build()
                    .also { am.requestAudioFocus(it) }
            }
            fadeStart = System.currentTimeMillis()
            fadeProg = if (payload.fadeInSec > 0) 0f else 1f
            if (payload.fadeInSec > 0) handler.postDelayed(fadeTask, 220L)
            if (voice != null) playVoiceOnce(voice) else startToneAndTts()
        }
        handler.postDelayed(autoStop, payload.autoStopMin.coerceIn(1, 30) * 60_000L)
        return START_NOT_STICKY
    }

    private fun stopAll() { cleanup(); AlarmActivityRef.closeIfOpen(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }

    private fun buildNotification(full: Intent): Notification {
        (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Active Alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC; setBypassDnd(true); enableVibration(false); setSound(null, null)
            }
        )
        val f = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val fullPi = PendingIntent.getActivity(this, payload.reqCode, full, f)
        val stopPi = PendingIntent.getService(this, 9101, Intent(this, AlarmService::class.java).setAction(ACTION_STOP), f)
        val snzPi = PendingIntent.getService(this, 9102, Intent(this, AlarmService::class.java).setAction(ACTION_SNOOZE).putExtras(payload.toBundle()), f)
        val body = payload.message.trim().ifEmpty { "Alarm is ringing" }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_alarm).setContentTitle(payload.title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setFullScreenIntent(fullPi, true).setContentIntent(fullPi)
            .setOngoing(true).setAutoCancel(false)
            .addAction(0, "Stop", stopPi).addAction(0, "Snooze ${payload.snoozeMin}m", snzPi).build()
    }

    private fun spokenText(): String = buildString {
        if (payload.speakTime) {
            val pref = payload.speakPrefix.trim()
            if (pref.isNotEmpty()) append(pref).append(if (payload.lang == "en-IN") " " else ", ")
            append(TimeUtils.formatShortTime(payload.lang))
            append(if (payload.lang == "hi-IN") "। " else ". ")
        }
        val m = payload.message.trim()
        if (m.isNotEmpty()) append(m) else if (!payload.speakTime && payload.title.isNotBlank()) append(payload.title.trim())
    }.trim()

    private fun queueSpeak(ms: Long) {
        if (stopping) return
        handler.removeCallbacks(speakTask); handler.removeCallbacks(watchdog); handler.postDelayed(speakTask, ms)
    }

    private fun playVoiceOnce(file: File) {
        if (stopping) return
        val tok = audioToken.incrementAndGet(); releasePlayer()
        val mp = MediaPlayer().also { mediaPlayer = it }
        mp.setAudioAttributes(ToneRepo.alarmAudioAttributes())
        mp.setOnPreparedListener { r ->
            if (stopping || audioToken.get() != tok || mediaPlayer !== r) { runCatching { r.release() }; return@setOnPreparedListener }
            updateVol(); runCatching { r.start() }.onFailure { startToneAndTts() }
        }
        mp.setOnCompletionListener { if (!stopping && audioToken.get() == tok) handler.postDelayed({ playVoiceOnce(file) }, 1600L) }
        mp.setOnErrorListener { _, _, _ -> if (audioToken.get() == tok) startToneAndTts(); true }
        runCatching { mp.setDataSource(file.absolutePath); mp.prepareAsync() }.onFailure { startToneAndTts() }
    }

    private fun startToneAndTts() {
        if (stopping || fallbackStarted) return
        fallbackStarted = true
        if (payload.sound != "none") startToneAsync(payload.sound, false)
        if (spokenText().isNotEmpty() && tts == null) {
            val gen = serviceGen
            tts = TextToSpeech(this) { status -> onTtsInit(gen, status) }
        }
    }

    private fun startToneAsync(soundId: String, fb: Boolean) {
        if (stopping) return
        val tok = audioToken.incrementAndGet(); releasePlayer()
        val mp = MediaPlayer()
        if (!ToneRepo.configureMediaPlayer(this, mp, soundId)) {
            runCatching { mp.release() }
            if (!fb && soundId != "sys:default") startToneAsync("sys:default", true)
            return
        }
        mediaPlayer = mp; mp.isLooping = true
        mp.setOnPreparedListener { r ->
            if (stopping || audioToken.get() != tok || mediaPlayer !== r) { runCatching { r.release() }; return@setOnPreparedListener }
            updateVol(); runCatching { r.start() }.onFailure { if (!fb) startToneAsync("sys:default", true) }
        }
        mp.setOnErrorListener { _, _, _ -> if (!fb && audioToken.get() == tok) startToneAsync("sys:default", true); true }
        runCatching { mp.prepareAsync() }.onFailure { if (!fb) startToneAsync("sys:default", true) }
    }

    private fun updateVol() {
        runCatching {
            val mp = mediaPlayer ?: return
            val base = if (payload.usingVoiceClip) (0.55f + 0.45f * fadeProg) else (0.28f + 0.72f * fadeProg)
            val v = if (speaking) minOf(base, 0.12f) else base
            mp.setVolume(v, v)
        }
    }

    private fun releasePlayer() {
        mediaPlayer?.let { mp ->
            runCatching { mp.setOnPreparedListener(null); mp.setOnCompletionListener(null); mp.setOnErrorListener(null) }
            runCatching { if (mp.isPlaying) mp.stop() }; runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    private fun onTtsInit(gen: Int, status: Int) {
        handler.post {
            val e = tts
            if (status != TextToSpeech.SUCCESS || stopping || gen != serviceGen || e == null) return@post
            runCatching {
                e.setAudioAttributes(ToneRepo.speechAudioAttributes())
                ToneRepo.applyTtsLanguage(e, payload.lang)
                e.setSpeechRate(payload.rate.coerceIn(0.6f, 1.5f))
                e.setPitch(payload.pitch.coerceIn(0.7f, 1.4f))
                e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {
                        handler.post { if (!stopping && gen == serviceGen && id == activeUttId) { speaking = true; updateVol() } }
                    }
                    override fun onDone(id: String?) {
                        handler.post {
                            if (!stopping && gen == serviceGen && id == activeUttId) {
                                handler.removeCallbacks(watchdog); speaking = false; activeUttId = ""; updateVol(); queueSpeak(3200L)
                            }
                        }
                    }
                    override fun onStop(id: String?, interrupted: Boolean) {
                        handler.post {
                            if (!stopping && gen == serviceGen && id == activeUttId) {
                                handler.removeCallbacks(watchdog); speaking = false; activeUttId = ""; updateVol()
                            }
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { onError(id, -1) }
                    override fun onError(id: String?, code: Int) {
                        handler.post {
                            if (!stopping && gen == serviceGen && id == activeUttId) {
                                handler.removeCallbacks(watchdog); speaking = false; activeUttId = ""; updateVol(); queueSpeak(4500L)
                            }
                        }
                    }
                })
                queueSpeak(if (payload.sound == "none") 350L else 1200L)
            }
        }
    }

    private fun cleanup() {
        stopping = true; speaking = false; activeUttId = ""; audioToken.incrementAndGet()
        handler.removeCallbacksAndMessages(null)
        runCatching { tts?.setOnUtteranceProgressListener(null); tts?.stop(); tts?.shutdown() }; tts = null
        releasePlayer()
        runCatching { focusReq?.let { audioManager?.abandonAudioFocusRequest(it) } }; focusReq = null
        runCatching { vibrator?.cancel() }; vibrator = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }; wakeLock = null
        (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTIF_ID)
    }

    override fun onDestroy() { cleanup(); super.onDestroy() }
}
