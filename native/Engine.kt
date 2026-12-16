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
import java.text.DateFormat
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
data class ParsedVoice(val hour24: Int, val minute: Int, val message: String)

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
                title = a.title.ifBlank { if (isTest) "Test Alarm" else "SunoAlarm" },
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
                    if (e.setLanguage(Locale.forLanguageTag(lang.ifBlank { "hi-IN" })) == TextToSpeech.LANG_NOT_SUPPORTED) e.language = Locale.getDefault()
                    e.setSpeechRate(rate.coerceIn(0.6f, 1.5f))
                    e.setPitch(pitch.coerceIn(0.7f, 1.4f))
                    val p = Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM) }
                    e.speak(clean, TextToSpeech.QUEUE_FLUSH, p, "PREV_$tok")
                }.onFailure { main.post { if (tokenGen.get() == tok) onEnded() } }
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
        runCatching { tts?.shutdown() }; tts = null; ttsReady = false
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

    fun formatShortTime(lang: String): String = runCatching {
        DateFormat.getTimeInstance(DateFormat.SHORT, Locale.forLanguageTag(lang)).format(Date())
    }.getOrElse { DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()).format(Date()) }
}

object VoiceParser {
    private fun toAscii(s: String): String = buildString(s.length) {
        for (ch in s) append(when (ch) {
            in '\u0966'..'\u096F' -> ('0'.code + (ch.code - 0x0966)).toChar()
            in '\u0AE6'..'\u0AEF' -> ('0'.code + (ch.code - 0x0AE6)).toChar()
            else -> ch
        })
    }

    fun parse(raw: String): ParsedVoice {
        val clean = toAscii(raw.trim()); val lo = clean.lowercase(Locale.ROOT)
        val cal = Calendar.getInstance()
        val rel = Regex("""(\d{1,3})\s*(?:min(?:ute)?s?|मिनट|મિનિટ)""").find(lo)
        if (rel != null && Regex("""(^in\s|baad|bad|pachi|later|mein|me|बाद|પછી)""").containsMatchIn(lo)) {
            cal.add(Calendar.MINUTE, (rel.groupValues[1].toIntOrNull() ?: 15).coerceIn(1, 720))
            return ParsedVoice(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), clean)
        }
        val isAm = Regex("""(subah|savere|savare|morning|am\b|a\.m\.|सुबह|સવારે)""").containsMatchIn(lo)
        val isAft = Regex("""(dopahar|bapore|afternoon|दोपहर|બપોરે)""").containsMatchIn(lo)
        val isEve = Regex("""(shaam|sham|sanje|evening|शाम|સાંજે)""").containsMatchIn(lo)
        val isNight = Regex("""(raat|ratre|night|रात|રાત્રે)""").containsMatchIn(lo)
        val isPm = Regex("""(pm\b|p\.m\.)""").containsMatchIn(lo)
        var h24: Int? = null; var min = 0
        val hm = Regex("""\b(\d{1,2})[:.](\d{1,2})\b""").find(lo)
        val half = Regex("""(?:saade|sade|sadha|साढ़े|સાડા)\s*(\d{1,2})""").find(lo)
        val past = Regex("""(?:sava|सवा|સવા)\s*(\d{1,2})""").find(lo)
        val to = Regex("""(?:paune|pone|पौने|પોણા)\s*(\d{1,2})""").find(lo)
        val baje = Regex("""\b(\d{1,2})\s*(?:baje|bajkar|vage|vagye|o'?clock|am|pm|बजे|વાગ્યે)""").find(lo)
        when {
            hm != null -> { h24 = hm.groupValues[1].toIntOrNull(); min = hm.groupValues[2].toIntOrNull() ?: 0 }
            half != null -> { h24 = half.groupValues[1].toIntOrNull(); min = 30 }
            past != null -> { h24 = past.groupValues[1].toIntOrNull(); min = 15 }
            to != null -> { val b = (to.groupValues[1].toIntOrNull() ?: 1) - 1; h24 = if (b <= 0) 12 else b; min = 45 }
            baje != null -> { h24 = baje.groupValues[1].toIntOrNull(); min = Regex("""bajkar\s*(\d{1,2})""").find(lo)?.groupValues?.get(1)?.toIntOrNull() ?: 0 }
            else -> h24 = Regex("""\b(\d{1,2})\b""").find(lo)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..23 }
        }
        if (h24 == null || h24 > 23 || min > 59) {
            cal.add(Calendar.HOUR_OF_DAY, 1)
            return ParsedVoice(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), clean)
        }
        if (h24 <= 12) {
            if (isPm || isEve || (isAft && h24 < 12) || (isNight && h24 in 7..11)) { if (h24 < 12) h24 += 12 }
            else if (isAm || (isNight && h24 == 12)) { if (h24 == 12) h24 = 0 }
        }
        return ParsedVoice(h24, min, clean)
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

class AlarmService : Service(), TextToSpeech.OnInitListener {
    companion object {
        const val ACTION_START = "com.nbproject.sunoalarm.ACTION_START"
        const val ACTION_STOP = "com.nbproject.sunoalarm.ACTION_STOP"
        const val ACTION_SNOOZE = "com.nbproject.sunoalarm.ACTION_SNOOZE"
        const val CHANNEL_ID = "suno_alarm_ring_v5"
        const val NOTIF_ID = 9001
    }

    private val handler = Handler(Looper.getMainLooper())
    private val audioToken = AtomicInteger(0)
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

    private val fadeTask = object : Runnable {
        override fun run() {
            if (stopping) return
            fadeProg = ((System.currentTimeMillis() - fadeStart) / (payload.fadeInSec.coerceAtLeast(1) * 1000f)).coerceIn(0f, 1f)
            updateVol()
            if (fadeProg < 1f) handler.postDelayed(this, 220L)
        }
    }
    private val watchdog = Runnable { if (!stopping) { speaking = false; updateVol(); queueSpeak(2800L) } }
    private val speakTask = Runnable {
        val e = tts; val txt = spokenText()
        if (stopping || e == null || txt.isEmpty()) return@Runnable
        val p = Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM) }
        runCatching { e.speak(txt, TextToSpeech.QUEUE_FLUSH, p, "SUNO_UTT_${uttSeq++}") }
        handler.removeCallbacks(watchdog); handler.postDelayed(watchdog, 30_000L)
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
        cleanup(); stopping = false; speaking = false; fallbackStarted = false
        val inc = RingPayload.fromBundle(intent?.extras)
        val allowSound = inc.alarmMode == "normal" || inc.alarmMode == "sound"
        val allowVib = (inc.alarmMode == "normal" || inc.alarmMode == "vibrate") && inc.vibratePattern != "none"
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
            payload.speakPrefix.trim().takeIf { it.isNotEmpty() }?.let { append(it).append(". ") }
            append(TimeUtils.formatShortTime(payload.lang)).append(". ")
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
        mp.setOnCompletionListener { if (!stopping && audioToken.get() == tok) handler.postDelayed({ playVoiceOnce(file) }, 1400L) }
        mp.setOnErrorListener { _, _, _ -> if (audioToken.get() == tok) startToneAndTts(); true }
        runCatching { mp.setDataSource(file.absolutePath); mp.prepareAsync() }.onFailure { startToneAndTts() }
    }

    private fun startToneAndTts() {
        if (stopping || fallbackStarted) return
        fallbackStarted = true
        if (payload.sound != "none") startToneAsync(payload.sound, false)
        if (spokenText().isNotEmpty() && tts == null) tts = TextToSpeech(this, this)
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
            val base = 0.28f + 0.72f * fadeProg
            val v = if (speaking) minOf(base, 0.18f) else base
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

    override fun onInit(status: Int) {
        handler.post {
            val e = tts
            if (status != TextToSpeech.SUCCESS || stopping || e == null) return@post
            runCatching {
                e.setAudioAttributes(ToneRepo.speechAudioAttributes())
                if (e.setLanguage(Locale.forLanguageTag(payload.lang.ifBlank { "hi-IN" })) == TextToSpeech.LANG_NOT_SUPPORTED) e.language = Locale.getDefault()
                e.setSpeechRate(payload.rate.coerceIn(0.6f, 1.5f))
                e.setPitch(payload.pitch.coerceIn(0.7f, 1.4f))
                e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { handler.post { if (!stopping) { speaking = true; updateVol() } } }
                    override fun onDone(id: String?) { handler.post { handler.removeCallbacks(watchdog); speaking = false; updateVol(); queueSpeak(2400L) } }
                    @Deprecated("Deprecated in Java") override fun onError(id: String?) { onError(id, -1) }
                    override fun onError(id: String?, code: Int) { handler.post { handler.removeCallbacks(watchdog); speaking = false; updateVol(); queueSpeak(4000L) } }
                })
                queueSpeak(if (payload.sound == "none") 350L else 1200L)
            }
        }
    }

    private fun cleanup() {
        stopping = true; speaking = false; audioToken.incrementAndGet()
        handler.removeCallbacksAndMessages(null)
        runCatching { tts?.stop(); tts?.shutdown() }; tts = null
        releasePlayer()
        runCatching { focusReq?.let { audioManager?.abandonAudioFocusRequest(it) } }; focusReq = null
        runCatching { vibrator?.cancel() }; vibrator = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }; wakeLock = null
        (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTIF_ID)
    }

    override fun onDestroy() { cleanup(); super.onDestroy() }
}
