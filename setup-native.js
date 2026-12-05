const fs = require('fs');
const path = require('path');

// 1. Ensure www/index.html exists and inject Native Capacitor Alarm + Voice + MP3 + Mode Bridge
fs.mkdirSync('www', { recursive: true });
if (fs.existsSync('index.html') && !fs.existsSync('www/index.html')) {
  fs.copyFileSync('index.html', 'www/index.html');
}

if (fs.existsSync('www/index.html')) {
  let html = fs.readFileSync('www/index.html', 'utf8');
  html = html.replace(
    'if (due) {',
    'if (due && !(window.Capacitor && window.Capacitor.isNativePlatform && window.Capacitor.isNativePlatform())) {'
  );
  html = html.replace(
    "setRecStatus('New personal voice clip ready', true);",
    "setRecStatus('Voice clip ready! Tap SAVE ALARM to set as alarm sound.', true);"
  );
  const bridgeHook = `
    function _blobToBase64(blob) {
      return new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.onloadend = () => {
          const res = String(reader.result || '');
          const idx = res.indexOf(',');
          resolve(idx >= 0 ? res.slice(idx + 1) : res);
        };
        reader.onerror = reject;
        reader.readAsDataURL(blob);
      });
    }

    window._syncNativeAlarmMode = function(mode) {
      try {
        const P = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.SunoAlarm;
        if (P && typeof P.setAlarmMode === 'function') {
          P.setAlarmMode({ mode: mode || 'normal' });
        }
      } catch (e) {}
    };

    const _origDbPut = DB.put;
    DB.put = async function(store, val) {
      const res = await _origDbPut(store, val);
      try {
        const P = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.SunoAlarm;
        if (P && val && val.id && val.blob) {
          if (store === 'recordings') {
            const b64 = await _blobToBase64(val.blob);
            await P.saveVoiceClip({ id: val.id, audioBase64: b64 });
          } else if (store === 'customAudio') {
            const b64 = await _blobToBase64(val.blob);
            const ext = String(val.ext || 'mp3').replace(/[^a-z0-9]/gi, '').toLowerCase() || 'mp3';
            await P.saveCustomAudio({ id: val.id, audioBase64: b64, ext });
          }
        }
      } catch (e) {}
      return res;
    };

    const _origDbDel = DB.del;
    DB.del = async function(store, id) {
      const res = await _origDbDel(store, id);
      try {
        const P = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.SunoAlarm;
        if (P && id) {
          if (store === 'recordings') await P.deleteVoiceClip({ id });
          else if (store === 'customAudio') await P.deleteCustomAudio({ id });
        }
      } catch (e) {}
      return res;
    };

    const _origRenderAlarms = renderAlarms;
    renderAlarms = function() {
      _origRenderAlarms();
      try {
        const P = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.SunoAlarm;
        if (P && state && Array.isArray(state.alarms)) {
          P.syncAlarms({ alarmsJson: JSON.stringify(state.alarms) });
        }
      } catch (e) {}
    };

    setTimeout(async () => {
      try {
        const P = window.Capacitor && window.Capacitor.Plugins && window.Capacitor.Plugins.SunoAlarm;
        if (!P) return;
        window._syncNativeAlarmMode(localStorage.getItem('suno_alarm_mode') || 'normal');
        const recs = await DB.getAll('recordings');
        for (const r of recs) {
          if (r && r.id && r.blob) {
            const b64 = await _blobToBase64(r.blob);
            await P.saveVoiceClip({ id: r.id, audioBase64: b64 });
          }
        }
        const mp3s = await DB.getAll('customAudio');
        for (const m of mp3s) {
          if (m && m.id && m.blob) {
            const b64 = await _blobToBase64(m.blob);
            const ext = String(m.ext || 'mp3').replace(/[^a-z0-9]/gi, '').toLowerCase() || 'mp3';
            await P.saveCustomAudio({ id: m.id, audioBase64: b64, ext });
          }
        }
      } catch (e) {}
    }, 1500);

    init();`;
  if (!html.includes('_origRenderAlarms')) {
    html = html.replace(/init\(\);\s*<\/script>/, bridgeHook + '\n  </script>');
  }
  fs.writeFileSync('www/index.html', html);
}

// 2. Write Native Android Java Classes
const javaDir = path.join('android', 'app', 'src', 'main', 'java', 'com', 'sunoalarm', 'app');
fs.mkdirSync(javaDir, { recursive: true });

fs.writeFileSync(path.join(javaDir, 'MainActivity.java'), `package com.sunoalarm.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.BridgeActivity;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SunoAlarmPlugin.class);
        super.onCreate(savedInstanceState);
        requestNeededPermissions();
    }

    private void requestNeededPermissions() {
        List<String> perms = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.RECORD_AUDIO);
        }
        if (!perms.isEmpty()) {
            ActivityCompat.requestPermissions(this, perms.toArray(new String[0]), 101);
        }
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'SunoAlarmPlugin.java'), `package com.sunoalarm.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.speech.RecognizerIntent;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;

@CapacitorPlugin(name = "SunoAlarm")
public class SunoAlarmPlugin extends Plugin {
    @PluginMethod
    public void syncAlarms(PluginCall call) {
        String json = call.getString("alarmsJson", "[]");
        AlarmScheduler.saveAndScheduleAll(getContext(), json);
        call.resolve();
    }

    @PluginMethod
    public void setAlarmMode(PluginCall call) {
        String mode = call.getString("mode", "normal");
        SharedPreferences sp = getContext().getSharedPreferences("suno_alarm_native_prefs", Context.MODE_PRIVATE);
        sp.edit().putString("alarm_mode", mode).apply();
        call.resolve();
    }

    @PluginMethod
    public void saveVoiceClip(PluginCall call) {
        String id = call.getString("id", "");
        String audioBase64 = call.getString("audioBase64", "");
        if (id != null && !id.isEmpty() && audioBase64 != null && !audioBase64.isEmpty()) {
            try {
                String safeId = id.replaceAll("[^a-zA-Z0-9_-]", "_");
                byte[] bytes = Base64.decode(audioBase64, Base64.DEFAULT);
                File outFile = new File(getContext().getFilesDir(), "voice_" + safeId + ".webm");
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                    fos.flush();
                }
            } catch (Exception ignored) {}
        }
        call.resolve();
    }

    @PluginMethod
    public void deleteVoiceClip(PluginCall call) {
        String id = call.getString("id", "");
        if (id != null && !id.isEmpty()) {
            try {
                String safeId = id.replaceAll("[^a-zA-Z0-9_-]", "_");
                File f = new File(getContext().getFilesDir(), "voice_" + safeId + ".webm");
                if (f.exists()) f.delete();
            } catch (Exception ignored) {}
        }
        call.resolve();
    }

    @PluginMethod
    public void saveCustomAudio(PluginCall call) {
        String id = call.getString("id", "");
        String audioBase64 = call.getString("audioBase64", "");
        String ext = call.getString("ext", "mp3");
        if (id != null && !id.isEmpty() && audioBase64 != null && !audioBase64.isEmpty()) {
            try {
                String safeId = id.replaceAll("[^a-zA-Z0-9_-]", "_");
                String safeExt = (ext != null ? ext.replaceAll("[^a-zA-Z0-9]", "").toLowerCase() : "mp3");
                if (safeExt.isEmpty()) safeExt = "mp3";
                File dir = getContext().getFilesDir();
                File[] existing = dir.listFiles();
                if (existing != null) {
                    for (File f : existing) {
                        if (f.getName().startsWith("custom_" + safeId + ".")) f.delete();
                    }
                }
                byte[] bytes = Base64.decode(audioBase64, Base64.DEFAULT);
                File outFile = new File(dir, "custom_" + safeId + "." + safeExt);
                try (FileOutputStream fos = new FileOutputStream(outFile)) {
                    fos.write(bytes);
                    fos.flush();
                }
            } catch (Exception ignored) {}
        }
        call.resolve();
    }

    @PluginMethod
    public void deleteCustomAudio(PluginCall call) {
        String id = call.getString("id", "");
        if (id != null && !id.isEmpty()) {
            try {
                String safeId = id.replaceAll("[^a-zA-Z0-9_-]", "_");
                File[] existing = getContext().getFilesDir().listFiles();
                if (existing != null) {
                    for (File f : existing) {
                        if (f.getName().startsWith("custom_" + safeId + ".")) f.delete();
                    }
                }
            } catch (Exception ignored) {}
        }
        call.resolve();
    }

    @PluginMethod
    public void listenSpeech(PluginCall call) {
        String lang = call.getString("lang", "hi-IN");
        String prompt = call.getString("prompt", "Speak your alarm...");
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        if (lang != null && !lang.isEmpty()) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang);
        }
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, prompt);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        try {
            startActivityForResult(call, intent, "handleSpeechResult");
        } catch (Exception e) {
            call.reject("Speech recognition unavailable");
        }
    }

    @ActivityCallback
    private void handleSpeechResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
            ArrayList<String> matches = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            String text = (matches != null && !matches.isEmpty()) ? matches.get(0) : "";
            JSObject ret = new JSObject();
            ret.put("text", text);
            call.resolve(ret);
        } else {
            call.reject("Cancelled");
        }
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmScheduler.java'), `package com.sunoalarm.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

public class AlarmScheduler {
    private static final String PREFS = "suno_alarm_native_prefs";
    private static final String KEY_ALARMS = "alarms_json";
    private static final String KEY_CODES = "req_codes";

    public static void saveAndScheduleAll(Context ctx, String alarmsJson) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_ALARMS, alarmsJson).apply();
        rescheduleFromPrefs(ctx, true);
    }

    public static void rescheduleFromPrefs(Context ctx, boolean includeOnce) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Set<String> oldCodes = sp.getStringSet(KEY_CODES, new HashSet<>());
        for (String c : oldCodes) {
            try {
                int code = Integer.parseInt(c);
                Intent i = new Intent(ctx, AlarmReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.cancel(pi);
            } catch (Exception ignored) {}
        }

        Set<String> newCodes = new HashSet<>();
        try {
            JSONArray arr = new JSONArray(sp.getString(KEY_ALARMS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject a = arr.getJSONObject(i);
                if (!a.optBoolean("enabled", false)) continue;
                JSONArray days = a.optJSONArray("days");
                boolean isOnce = (days == null || days.length() == 0);
                if (isOnce && !includeOnce) continue;

                String id = a.optString("id", "alm_" + i);
                int hour24 = a.optInt("hour24", 7);
                int minute = a.optInt("minute", 0);
                String title = a.optString("title", "Voice Alarm");
                String message = a.optString("message", "Alarm time!");
                String lang = a.optString("lang", "hi-IN");
                String sound = a.optString("sound", "marimba");

                long triggerAt = computeNextTrigger(hour24, minute, days);
                if (triggerAt <= 0) continue;

                int reqCode = Math.abs(id.hashCode() % 80000) + 100;
                scheduleExact(ctx, am, reqCode, triggerAt, id, title, message, lang, sound, hour24, minute);
                newCodes.add(String.valueOf(reqCode));
            }
        } catch (Exception ignored) {}

        sp.edit().putStringSet(KEY_CODES, newCodes).apply();
    }

    public static void scheduleSnooze(Context ctx, String id, String title, String message, String lang, String sound) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long triggerAt = System.currentTimeMillis() + (5 * 60 * 1000L);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(triggerAt);
        String useId = (id != null && !id.isEmpty()) ? id : "snooze";
        String cleanTitle = (title != null && title.endsWith("(Snooze)")) ? title : ((title != null ? title : "SunoAlarm") + " (Snooze)");
        scheduleExact(
            ctx, am, 99991, triggerAt, useId,
            cleanTitle,
            message != null ? message : "Alarm time!",
            lang != null ? lang : "hi-IN",
            sound != null ? sound : "marimba",
            cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)
        );
    }

    private static void scheduleExact(Context ctx, AlarmManager am, int reqCode, long triggerAt,
                                      String id, String title, String message, String lang, String sound, int h24, int min) {
        Intent intent = new Intent(ctx, AlarmReceiver.class);
        intent.putExtra("id", id);
        intent.putExtra("title", title);
        intent.putExtra("message", message);
        intent.putExtra("lang", lang);
        intent.putExtra("sound", sound);
        intent.putExtra("hour24", h24);
        intent.putExtra("minute", min);
        intent.putExtra("reqCode", reqCode);

        PendingIntent pi = PendingIntent.getBroadcast(
            ctx, reqCode, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        Intent showIntent = new Intent(ctx, MainActivity.class);
        PendingIntent showPi = PendingIntent.getActivity(
            ctx, reqCode, showIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(triggerAt, showPi), pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        }
    }

    private static long computeNextTrigger(int hour24, int minute, JSONArray days) {
        long now = System.currentTimeMillis() + 5000L;
        Calendar base = Calendar.getInstance();
        base.set(Calendar.HOUR_OF_DAY, hour24);
        base.set(Calendar.MINUTE, minute);
        base.set(Calendar.SECOND, 0);
        base.set(Calendar.MILLISECOND, 0);

        if (days == null || days.length() == 0) {
            if (base.getTimeInMillis() <= now) base.add(Calendar.DAY_OF_YEAR, 1);
            return base.getTimeInMillis();
        }

        Set<Integer> allowed = new HashSet<>();
        for (int i = 0; i < days.length(); i++) {
            allowed.add(days.optInt(i, -1));
        }

        for (int offset = 0; offset <= 7; offset++) {
            Calendar c = (Calendar) base.clone();
            c.add(Calendar.DAY_OF_YEAR, offset);
            int jsDay = c.get(Calendar.DAY_OF_WEEK) - 1;
            if (c.getTimeInMillis() > now && allowed.contains(jsDay)) {
                return c.getTimeInMillis();
            }
        }
        return -1;
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmReceiver.java'), `package com.sunoalarm.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import androidx.core.content.ContextCompat;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            PowerManager.WakeLock wl = pm.newWakeLock(
                PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                "SunoAlarm:WakeLock"
            );
            wl.acquire(10000L);
        }

        Intent serviceIntent = new Intent(context, AlarmService.class);
        serviceIntent.setAction(AlarmService.ACTION_START);
        serviceIntent.putExtra("id", intent.getStringExtra("id"));
        serviceIntent.putExtra("title", intent.getStringExtra("title"));
        serviceIntent.putExtra("message", intent.getStringExtra("message"));
        serviceIntent.putExtra("lang", intent.getStringExtra("lang"));
        serviceIntent.putExtra("sound", intent.getStringExtra("sound"));
        serviceIntent.putExtra("hour24", intent.getIntExtra("hour24", 7));
        serviceIntent.putExtra("minute", intent.getIntExtra("minute", 0));
        serviceIntent.putExtra("reqCode", intent.getIntExtra("reqCode", 9001));

        try {
            ContextCompat.startForegroundService(context, serviceIntent);
        } catch (Exception ignored) {}

        AlarmScheduler.rescheduleFromPrefs(context, false);
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmService.java'), `package com.sunoalarm.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import androidx.core.app.NotificationCompat;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Locale;

public class AlarmService extends Service implements TextToSpeech.OnInitListener {
    public static final String ACTION_START = "com.sunoalarm.app.ACTION_START";
    public static final String ACTION_STOP = "com.sunoalarm.app.ACTION_STOP";
    public static final String ACTION_SNOOZE = "com.sunoalarm.app.ACTION_SNOOZE";
    public static final String CHANNEL_ID = "suno_alarm_fullscreen_v3";
    public static final int NOTIF_ID = 9001;

    private MediaPlayer mediaPlayer;
    private TextToSpeech tts;
    private Vibrator vibrator;
    private PowerManager.WakeLock cpuWakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String alarmId = "";
    private String alarmTitle = "SunoAlarm";
    private String alarmMessage = "Alarm time!";
    private String alarmLang = "hi-IN";
    private String alarmSound = "marimba";
    private boolean isStopping = false;
    private boolean fallbackStarted = false;

    private final Runnable speakLoop = new Runnable() {
        @Override
        public void run() {
            if (isStopping || tts == null) return;
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM);
            tts.speak(alarmMessage, TextToSpeech.QUEUE_FLUSH, params, "SUNO_UTT");
            handler.postDelayed(this, 7500L);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = (intent != null && intent.getAction() != null) ? intent.getAction() : ACTION_START;

        if (ACTION_STOP.equals(action)) {
            cleanup();
            AlarmActivity.closeIfOpen();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_SNOOZE.equals(action)) {
            String useId = (intent != null && intent.getStringExtra("id") != null) ? intent.getStringExtra("id") : alarmId;
            String useTitle = (intent != null && intent.getStringExtra("title") != null) ? intent.getStringExtra("title") : alarmTitle;
            String useMsg = (intent != null && intent.getStringExtra("message") != null) ? intent.getStringExtra("message") : alarmMessage;
            String useLang = (intent != null && intent.getStringExtra("lang") != null) ? intent.getStringExtra("lang") : alarmLang;
            String useSound = (intent != null && intent.getStringExtra("sound") != null) ? intent.getStringExtra("sound") : alarmSound;
            cleanup();
            AlarmActivity.closeIfOpen();
            AlarmScheduler.scheduleSnooze(this, useId, useTitle, useMsg, useLang, useSound);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        cleanup();
        isStopping = false;
        fallbackStarted = false;

        if (intent != null) {
            String id = intent.getStringExtra("id");
            String title = intent.getStringExtra("title");
            String message = intent.getStringExtra("message");
            String lang = intent.getStringExtra("lang");
            String sound = intent.getStringExtra("sound");
            if (id != null) alarmId = id;
            if (title != null) alarmTitle = title;
            if (message != null) alarmMessage = message;
            if (lang != null) alarmLang = lang;
            if (sound != null && !sound.isEmpty()) alarmSound = sound;
        }
        int h24 = intent != null ? intent.getIntExtra("hour24", 7) : 7;
        int min = intent != null ? intent.getIntExtra("minute", 0) : 0;
        int reqCode = intent != null ? intent.getIntExtra("reqCode", 9001) : 9001;

        SharedPreferences sp = getSharedPreferences("suno_alarm_native_prefs", Context.MODE_PRIVATE);
        String mode = sp.getString("alarm_mode", "normal");
        boolean allowSound = "normal".equals(mode) || "sound".equals(mode);
        boolean allowVibrate = "normal".equals(mode) || "vibrate".equals(mode);

        acquireCpuWakeLock();

        File voiceFile = getVoiceClipFile();
        boolean usingVoiceClip = allowSound && (voiceFile != null);

        Notification notif = buildAlarmNotification(h24, min, reqCode, usingVoiceClip, mode);
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, notif);
        }

        if (allowVibrate) {
            startVibration();
        }

        if (allowSound) {
            if (voiceFile != null && startRecordedVoiceLoop(voiceFile)) {
                // Playing personal voice clip
            } else {
                startAlarmToneAndTts();
            }
        }

        return START_NOT_STICKY;
    }

    private Notification buildAlarmNotification(int h24, int min, int reqCode, boolean usingVoiceClip, String mode) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "SunoAlarm Active Alarms", NotificationManager.IMPORTANCE_HIGH
            );
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            ch.setBypassDnd(true);
            ch.enableVibration(false);
            ch.setSound(null, null);
            nm.createNotificationChannel(ch);
        }

        Intent fullIntent = new Intent(this, AlarmActivity.class);
        fullIntent.putExtra("id", alarmId);
        fullIntent.putExtra("title", alarmTitle);
        fullIntent.putExtra("message", alarmMessage);
        fullIntent.putExtra("lang", alarmLang);
        fullIntent.putExtra("sound", alarmSound);
        fullIntent.putExtra("hour24", h24);
        fullIntent.putExtra("minute", min);
        fullIntent.putExtra("usingVoiceClip", usingVoiceClip);
        fullIntent.putExtra("alarmMode", mode);
        fullIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent fullPi = PendingIntent.getActivity(
            this, reqCode, fullIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent stopIntent = new Intent(this, AlarmService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(
            this, 9101, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent snoozeIntent = new Intent(this, AlarmService.class);
        snoozeIntent.setAction(ACTION_SNOOZE);
        snoozeIntent.putExtra("id", alarmId);
        snoozeIntent.putExtra("title", alarmTitle);
        snoozeIntent.putExtra("message", alarmMessage);
        snoozeIntent.putExtra("lang", alarmLang);
        snoozeIntent.putExtra("sound", alarmSound);
        PendingIntent snoozePi = PendingIntent.getService(
            this, 9102, snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(alarmTitle)
            .setContentText(alarmMessage)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(alarmMessage))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullPi, true)
            .setContentIntent(fullPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(0, "STOP ALARM", stopPi)
            .addAction(0, "SNOOZE 5M", snoozePi)
            .build();
    }

    private void acquireCpuWakeLock() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                cpuWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SunoAlarm:ServiceLock");
                cpuWakeLock.acquire(10 * 60 * 1000L);
            }
        } catch (Exception ignored) {}
    }

    private File getVoiceClipFile() {
        if (alarmId == null || alarmId.isEmpty()) return null;
        String safeId = alarmId.replaceAll("[^a-zA-Z0-9_-]", "_");
        File f = new File(getFilesDir(), "voice_" + safeId + ".webm");
        return (f.exists() && f.length() > 0) ? f : null;
    }

    private File getCustomAudioFile(String soundId) {
        if (soundId == null || !soundId.startsWith("mp3_")) return null;
        String safeId = soundId.replaceAll("[^a-zA-Z0-9_-]", "_");
        File[] files = getFilesDir().listFiles();
        if (files != null) {
            for (File f : files) {
                if (f.getName().startsWith("custom_" + safeId + ".") && f.length() > 0) {
                    return f;
                }
            }
        }
        return null;
    }

    private boolean startRecordedVoiceLoop(File voiceFile) {
        try {
            playVoiceFileOnce(voiceFile);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void playVoiceFileOnce(File voiceFile) throws Exception {
        if (isStopping) return;
        releasePlayer();
        mediaPlayer = new MediaPlayer();
        mediaPlayer.setAudioAttributes(alarmAudioAttrs());
        mediaPlayer.setDataSource(voiceFile.getAbsolutePath());
        mediaPlayer.setVolume(1.0f, 1.0f);
        mediaPlayer.setOnCompletionListener(mp -> {
            if (!isStopping) {
                handler.postDelayed(() -> {
                    try { playVoiceFileOnce(voiceFile); } catch (Exception ignored) { startAlarmToneAndTts(); }
                }, 1200L);
            }
        });
        mediaPlayer.setOnErrorListener((mp, what, extra) -> {
            startAlarmToneAndTts();
            return true;
        });
        mediaPlayer.prepare();
        mediaPlayer.start();
    }

    private void startAlarmToneAndTts() {
        if (isStopping || fallbackStarted) return;
        fallbackStarted = true;
        startSelectedAudio();
        if (tts == null) {
            tts = new TextToSpeech(this, this);
        }
    }

    private AudioAttributes alarmAudioAttrs() {
        return new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); } catch (Exception ignored) {}
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void startSelectedAudio() {
        File customMp3 = getCustomAudioFile(alarmSound);
        if (customMp3 != null && playLoopingFile(customMp3, 0.90f)) return;

        File builtInWav = getOrCreateBuiltInTone(alarmSound);
        if (builtInWav != null && playLoopingFile(builtInWav, 0.88f)) return;

        playSystemFallbackRingtone();
    }

    private boolean playLoopingFile(File file, float vol) {
        try {
            releasePlayer();
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(alarmAudioAttrs());
            mediaPlayer.setDataSource(file.getAbsolutePath());
            mediaPlayer.setLooping(true);
            mediaPlayer.setVolume(vol, vol);
            mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                playSystemFallbackRingtone();
                return true;
            });
            mediaPlayer.prepare();
            mediaPlayer.start();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void playSystemFallbackRingtone() {
        try {
            releasePlayer();
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(alarmAudioAttrs());
            mediaPlayer.setDataSource(this, uri);
            mediaPlayer.setLooping(true);
            mediaPlayer.setVolume(0.85f, 0.85f);
            mediaPlayer.prepare();
            mediaPlayer.start();
        } catch (Exception ignored) {}
    }

    private File getOrCreateBuiltInTone(String toneId) {
        String id = (toneId != null && !toneId.isEmpty() && !toneId.startsWith("mp3_")) ? toneId : "marimba";
        String safe = id.replaceAll("[^a-zA-Z0-9_-]", "");
        if (safe.isEmpty()) safe = "marimba";
        File wav = new File(getCacheDir(), "suno_tone_" + safe + "_v1.wav");
        if (wav.exists() && wav.length() > 1000) return wav;
        try {
            int sr = 16000;
            double dur = 3.0;
            if ("twinbell".equals(safe)) dur = 1.6;
            else if ("digital".equals(safe)) dur = 1.2;
            else if ("zen".equals(safe)) dur = 3.8;
            else if ("kalimba".equals(safe) || "guitar".equals(safe)) dur = 2.6;

            int total = (int) (sr * dur);
            double[] buf = new double[total];

            if ("reflection".equals(safe)) {
                double[] f = {523.25, 659.25, 987.77, 783.99, 659.25, 587.33, 783.99, 1046.50, 880.0};
                double[] t = {0.0, 0.25, 0.50, 0.75, 1.0, 1.45, 1.70, 1.95, 2.25};
                for (int k = 0; k < f.length; k++) addNote(buf, sr, f[k], t[k], 0.9, 0.34, 4.2, 0.25);
            } else if ("kalimba".equals(safe)) {
                double[] f = {440.0, 523.25, 659.25, 783.99, 659.25, 587.33, 523.25, 392.0};
                for (int k = 0; k < f.length; k++) addNote(buf, sr, f[k], k * 0.30, 0.55, 0.36, 5.5, 0.20);
            } else if ("twinbell".equals(safe)) {
                for (int k = 0; k < 12; k++) {
                    double st = 0.04 + k * 0.062;
                    addNote(buf, sr, 1640.0, st, 0.14, 0.22, 18.0, 0.0);
                    addNote(buf, sr, 2410.0, st, 0.14, 0.16, 18.0, 0.0);
                    addNote(buf, sr, 3180.0, st, 0.12, 0.10, 20.0, 0.0);
                }
            } else if ("guitar".equals(safe)) {
                double[] f = {196.0, 246.94, 293.66, 392.0, 493.88, 392.0, 293.66, 246.94};
                for (int k = 0; k < f.length; k++) addNote(buf, sr, f[k], k * 0.26, 1.1, 0.28, 3.2, 0.35);
            } else if ("piano".equals(safe)) {
                double[] c1 = {261.63, 329.63, 392.0, 493.88};
                double[] c2 = {196.0, 293.66, 392.0, 493.88};
                for (int k = 0; k < c1.length; k++) addNote(buf, sr, c1[k], 0.05 + k * 0.09, 1.3, 0.20, 2.4, 0.22);
                for (int k = 0; k < c2.length; k++) addNote(buf, sr, c2[k], 1.50 + k * 0.09, 1.3, 0.20, 2.4, 0.22);
            } else if ("zen".equals(safe)) {
                addNote(buf, sr, 261.63, 0.05, 3.4, 0.36, 1.2, 0.28);
                addNote(buf, sr, 392.00, 0.65, 2.8, 0.24, 1.4, 0.20);
                addNote(buf, sr, 523.25, 1.30, 2.2, 0.18, 1.6, 0.15);
            } else if ("digital".equals(safe)) {
                double[] offs = {0.04, 0.17, 0.30, 0.43};
                for (double off : offs) {
                    int s0 = (int) (off * sr);
                    int s1 = Math.min(total, s0 + (int) (0.08 * sr));
                    for (int i = s0; i < s1; i++) {
                        double env = Math.min(1.0, (i - s0) / 80.0) * Math.min(1.0, (s1 - i) / 80.0);
                        double tSec = (i - s0) / (double) sr;
                        double sq = Math.sin(2.0 * Math.PI * 2048.0 * tSec) >= 0 ? 1.0 : -1.0;
                        buf[i] += sq * 0.26 * env;
                    }
                }
            } else {
                // marimba default
                double[] f = {523.25, 659.25, 783.99, 659.25, 880.0, 783.99, 659.25, 523.25, 587.33, 783.99, 880.0, 1046.50};
                double[] t = {0.0, 0.22, 0.44, 0.66, 0.88, 1.10, 1.32, 1.54, 1.92, 2.14, 2.36, 2.58};
                for (int k = 0; k < f.length; k++) addNote(buf, sr, f[k], t[k], 0.48, 0.38, 6.8, 0.14);
            }

            writeWav(wav, buf, sr);
            return wav;
        } catch (Exception e) {
            return null;
        }
    }

    private void addNote(double[] buf, int sr, double freq, double startSec, double durSec, double amp, double decay, double harm) {
        int s0 = Math.max(0, (int) (startSec * sr));
        int s1 = Math.min(buf.length, s0 + (int) (durSec * sr));
        for (int i = s0; i < s1; i++) {
            double t = (i - s0) / (double) sr;
            double attack = t < 0.008 ? (t / 0.008) : 1.0;
            double env = attack * Math.exp(-decay * t);
            double wave = Math.sin(2.0 * Math.PI * freq * t);
            if (harm > 0.0) {
                wave += harm * Math.sin(2.0 * Math.PI * (freq * 2.0) * t) * Math.exp(-decay * 1.5 * t);
            }
            buf[i] += wave * amp * env;
        }
    }

    private void writeWav(File file, double[] buf, int sr) throws Exception {
        int dataSize = buf.length * 2;
        byte[] out = new byte[44 + dataSize];
        out[0]='R'; out[1]='I'; out[2]='F'; out[3]='F';
        putIntLE(out, 4, 36 + dataSize);
        out[8]='W'; out[9]='A'; out[10]='V'; out[11]='E';
        out[12]='f'; out[13]='m'; out[14]='t'; out[15]=' ';
        putIntLE(out, 16, 16);
        putShortLE(out, 20, 1);
        putShortLE(out, 22, 1);
        putIntLE(out, 24, sr);
        putIntLE(out, 28, sr * 2);
        putShortLE(out, 32, 2);
        putShortLE(out, 34, 16);
        out[36]='d'; out[37]='a'; out[38]='t'; out[39]='a';
        putIntLE(out, 40, dataSize);
        int idx = 44;
        for (double v : buf) {
            double c = Math.max(-0.92, Math.min(0.92, v));
            short s = (short) (c * 32767.0);
            out[idx++] = (byte) (s & 0xff);
            out[idx++] = (byte) ((s >> 8) & 0xff);
        }
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(out);
            fos.flush();
        }
    }

    private void putIntLE(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xff);
        b[off + 1] = (byte) ((v >> 8) & 0xff);
        b[off + 2] = (byte) ((v >> 16) & 0xff);
        b[off + 3] = (byte) ((v >> 24) & 0xff);
    }

    private void putShortLE(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xff);
        b[off + 1] = (byte) ((v >> 8) & 0xff);
    }

    private void startVibration() {
        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                long[] pattern = new long[]{0, 500, 400};
                if (Build.VERSION.SDK_INT >= 26) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
                } else {
                    vibrator.vibrate(pattern, 0);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS || isStopping) return;
        try {
            tts.setLanguage(Locale.forLanguageTag(alarmLang));
        } catch (Exception e) {
            tts.setLanguage(Locale.getDefault());
        }
        tts.setSpeechRate(0.95f);
        tts.setPitch(1.06f);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) { setMusicVol(0.18f); }
            @Override public void onDone(String id) { setMusicVol(0.88f); }
            @Override public void onError(String id) { setMusicVol(0.88f); }
        });
        handler.postDelayed(speakLoop, 900L);
    }

    private void setMusicVol(float v) {
        try { if (mediaPlayer != null) mediaPlayer.setVolume(v, v); } catch (Exception ignored) {}
    }

    private void cleanup() {
        isStopping = true;
        handler.removeCallbacksAndMessages(null);
        try { if (tts != null) { tts.stop(); tts.shutdown(); tts = null; } } catch (Exception ignored) {}
        releasePlayer();
        try { if (vibrator != null) vibrator.cancel(); } catch (Exception ignored) {}
        try { if (cpuWakeLock != null && cpuWakeLock.isHeld()) cpuWakeLock.release(); cpuWakeLock = null; } catch (Exception ignored) {}
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTIF_ID);
    }

    @Override
    public void onDestroy() {
        cleanup();
        super.onDestroy();
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'BootReceiver.java'), `package com.sunoalarm.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AlarmScheduler.rescheduleFromPrefs(context, true);
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmActivity.java'), `package com.sunoalarm.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Locale;

public class AlarmActivity extends AppCompatActivity {
    private static AlarmActivity activeInstance;

    private String alarmId, alarmTitle, alarmMessage, alarmLang, alarmSound, alarmMode;
    private boolean usingVoiceClip = false;

    public static void closeIfOpen() {
        final AlarmActivity inst = activeInstance;
        if (inst != null) {
            inst.runOnUiThread(() -> {
                try { inst.finishAndRemoveTask(); } catch (Exception ignored) {}
            });
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeInstance = this;

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        );

        renderFromIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        renderFromIntent(intent);
    }

    private void renderFromIntent(Intent intent) {
        alarmId = intent.getStringExtra("id");
        alarmTitle = intent.getStringExtra("title");
        alarmMessage = intent.getStringExtra("message");
        alarmLang = intent.getStringExtra("lang");
        alarmSound = intent.getStringExtra("sound");
        alarmMode = intent.getStringExtra("alarmMode");
        usingVoiceClip = intent.getBooleanExtra("usingVoiceClip", false);
        int h24 = intent.getIntExtra("hour24", 7);
        int min = intent.getIntExtra("minute", 0);

        if (alarmId == null) alarmId = "";
        if (alarmTitle == null) alarmTitle = "SunoAlarm";
        if (alarmMessage == null) alarmMessage = "Alarm time!";
        if (alarmLang == null) alarmLang = "hi-IN";
        if (alarmSound == null) alarmSound = "marimba";
        if (alarmMode == null) alarmMode = "normal";

        buildUI(h24, min);
    }

    private void buildUI(int h24, int min) {
        int pad = dp(24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Color.parseColor("#0D0F12"));
        root.setPadding(pad, dp(64), pad, dp(42));

        String tagTxt = "SUNOALARM · ACTIVE";
        if ("silent".equals(alarmMode)) tagTxt = "SUNOALARM · SILENT";
        else if ("vibrate".equals(alarmMode)) tagTxt = "SUNOALARM · VIBRATE ONLY";
        else if (usingVoiceClip) tagTxt = "SUNOALARM · MY VOICE ACTIVE";

        TextView tag = new TextView(this);
        tag.setText(tagTxt);
        tag.setTextColor(Color.parseColor("#FF6B2B"));
        tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tag.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tag.setGravity(Gravity.CENTER);
        root.addView(tag);

        int h12 = h24 % 12 == 0 ? 12 : h24 % 12;
        String ampm = h24 >= 12 ? "PM" : "AM";
        TextView timeTv = new TextView(this);
        timeTv.setText(String.format(Locale.US, "%02d:%02d %s", h12, min, ampm));
        timeTv.setTextColor(Color.parseColor("#FFB84D"));
        timeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 54);
        timeTv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        timeTv.setGravity(Gravity.CENTER);
        timeTv.setPadding(0, dp(16), 0, dp(8));
        root.addView(timeTv);

        TextView titleTv = new TextView(this);
        titleTv.setText(alarmTitle);
        titleTv.setTextColor(Color.parseColor("#F2F4F7"));
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setGravity(Gravity.CENTER);
        root.addView(titleTv);

        TextView msgTv = new TextView(this);
        msgTv.setText(alarmMessage);
        msgTv.setTextColor(Color.parseColor("#E5E7EB"));
        msgTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        msgTv.setGravity(Gravity.CENTER);
        msgTv.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable msgBg = new GradientDrawable();
        msgBg.setColor(Color.parseColor("#181C22"));
        msgBg.setCornerRadius(dp(18));
        msgBg.setStroke(dp(1), Color.parseColor("#2E3440"));
        msgTv.setBackground(msgBg);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        );
        msgLp.topMargin = dp(28);
        root.addView(msgTv, msgLp);

        LinearLayout spacer = new LinearLayout(this);
        root.addView(spacer, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        Button stopBtn = makeButton("STOP ALARM", "#FF6B2B", "#FFFFFF");
        stopBtn.setOnClickListener(v -> dismissAlarm());
        LinearLayout.LayoutParams stopLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(64)
        );
        stopLp.bottomMargin = dp(14);
        root.addView(stopBtn, stopLp);

        Button snoozeBtn = makeButton("SNOOZE 5 MIN", "#262B34", "#F2F4F7");
        snoozeBtn.setOnClickListener(v -> snoozeAlarm());
        LinearLayout.LayoutParams snzLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(56)
        );
        root.addView(snoozeBtn, snzLp);

        setContentView(root);
    }

    private Button makeButton(String text, String bgHex, String fgHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.parseColor(fgHex));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setCornerRadius(dp(16));
        b.setBackground(gd);
        return b;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private void dismissAlarm() {
        try {
            Intent stopIntent = new Intent(this, AlarmService.class);
            stopIntent.setAction(AlarmService.ACTION_STOP);
            startService(stopIntent);
        } catch (Exception ignored) {}
        finishAndRemoveTask();
    }

    private void snoozeAlarm() {
        try {
            Intent snoozeIntent = new Intent(this, AlarmService.class);
            snoozeIntent.setAction(AlarmService.ACTION_SNOOZE);
            snoozeIntent.putExtra("id", alarmId);
            snoozeIntent.putExtra("title", alarmTitle);
            snoozeIntent.putExtra("message", alarmMessage);
            snoozeIntent.putExtra("lang", alarmLang);
            snoozeIntent.putExtra("sound", alarmSound);
            startService(snoozeIntent);
        } catch (Exception ignored) {}
        finishAndRemoveTask();
    }

    @Override
    protected void onDestroy() {
        if (activeInstance == this) activeInstance = null;
        super.onDestroy();
    }
}
`);

// 3. Patch AndroidManifest.xml with Foreground Service + Full-Screen Alarm + Mic + Speech Permissions
const manifestPath = path.join('android', 'app', 'src', 'main', 'AndroidManifest.xml');
let manifest = fs.readFileSync(manifestPath, 'utf8');

const permissions = `
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />
    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />
    <uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

    <queries>
        <intent>
            <action android:name="android.speech.action.RECOGNIZE_SPEECH" />
        </intent>
    </queries>
`;

const components = `
        <service
            android:name=".AlarmService"
            android:exported="false"
            android:foregroundServiceType="mediaPlayback" />

        <activity
            android:name=".AlarmActivity"
            android:exported="false"
            android:showWhenLocked="true"
            android:turnScreenOn="true"
            android:launchMode="singleTop"
            android:excludeFromRecents="true"
            android:theme="@style/Theme.AppCompat.NoActionBar" />

        <receiver
            android:name=".AlarmReceiver"
            android:exported="false" />

        <receiver
            android:name=".BootReceiver"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.LOCKED_BOOT_COMPLETED" />
            </intent-filter>
        </receiver>
`;

if (!manifest.includes('USE_FULL_SCREEN_INTENT')) {
  manifest = manifest.replace('<application', permissions + '\n    <application');
}
if (!manifest.includes('AlarmService')) {
  manifest = manifest.replace('</application>', components + '\n    </application>');
}
fs.writeFileSync(manifestPath, manifest);
console.log('Native SunoAlarm setup complete!');
