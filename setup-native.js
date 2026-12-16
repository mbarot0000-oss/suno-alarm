const fs = require('fs');
const path = require('path');

// 1. Read appId from capacitor.config.json and prepare www/index.html from app.html
let cfg = { appId: 'com.nbproject.sunoalarm', appName: 'SunoAlarm' };
if (fs.existsSync('capacitor.config.json')) {
  try { cfg = JSON.parse(fs.readFileSync('capacitor.config.json', 'utf8')); } catch (e) {}
}
const pkg = (cfg.appId || 'com.nbproject.sunoalarm').trim();
const pkgParts = pkg.split('.');

fs.mkdirSync('www', { recursive: true });
if (fs.existsSync('app.html')) {
  fs.copyFileSync('app.html', 'www/index.html');
} else if (!fs.existsSync('www/index.html')) {
  throw new Error('app.html not found in repo root. Root index.html is reserved for the download page.');
}

// 2. Write Native Android Java Classes
const javaDir = path.join('android', 'app', 'src', 'main', 'java', ...pkgParts);
fs.mkdirSync(javaDir, { recursive: true });

fs.writeFileSync(path.join(javaDir, 'ToneEngine.java'), `package ${pkg};

import android.content.Context;
import android.database.Cursor;
import android.media.RingtoneManager;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;

public class ToneEngine {
    private static final int SR = 44100;

    public static String safeId(String id) {
        if (id == null) return "";
        return id.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    public static File findVoiceClip(Context ctx, String alarmId) {
        String s = safeId(alarmId);
        if (s.isEmpty()) return null;
        File dir = ctx.getFilesDir();
        String[] exts = {"m4a", "mp3", "webm", "ogg", "wav"};
        for (String ext : exts) {
            File f = new File(dir, "voice_" + s + "." + ext);
            if (f.exists() && f.length() > 100) return f;
        }
        return null;
    }

    public static void deleteVoiceClips(Context ctx, String alarmId) {
        String s = safeId(alarmId);
        if (s.isEmpty()) return;
        File[] files = ctx.getFilesDir().listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.getName().startsWith("voice_" + s + ".")) f.delete();
        }
    }

    public static File findCustomAudio(Context ctx, String soundId) {
        if (soundId == null || !soundId.startsWith("mp3_")) return null;
        String s = safeId(soundId);
        File[] files = ctx.getFilesDir().listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.getName().startsWith("custom_" + s + ".") && f.length() > 100) return f;
        }
        return null;
    }

    public static void deleteCustomAudios(Context ctx, String soundId) {
        String s = safeId(soundId);
        if (s.isEmpty()) return;
        File[] files = ctx.getFilesDir().listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.getName().startsWith("custom_" + s + ".")) f.delete();
        }
    }

    public static JSONArray getSystemAlarmTones(Context ctx) {
        JSONArray arr = new JSONArray();
        Cursor c = null;
        try {
            RingtoneManager rm = new RingtoneManager(ctx);
            rm.setType(RingtoneManager.TYPE_ALARM);
            c = rm.getCursor();
            int count = 0;
            while (c != null && c.moveToNext() && count < 20) {
                String title = c.getString(RingtoneManager.TITLE_COLUMN_INDEX);
                Uri uri = rm.getRingtoneUri(c.getPosition());
                if (title != null && uri != null) {
                    JSONObject o = new JSONObject();
                    o.put("id", "sys:" + uri.toString());
                    o.put("title", title);
                    arr.put(o);
                    count++;
                }
            }
        } catch (Exception ignored) {
        } finally {
            try { if (c != null) c.close(); } catch (Exception ignored) {}
        }
        return arr;
    }

    public static File getBuiltInToneFile(Context ctx, String toneId) {
        String id = (toneId != null && !toneId.isEmpty()) ? toneId : "sunrise";
        if ("marimba".equals(id)) id = "sunrise";
        else if ("reflection".equals(id)) id = "crystal";
        else if ("twinbell".equals(id)) id = "classic";
        else if ("zen".equals(id)) id = "temple";
        else if ("guitar".equals(id)) id = "flute";
        else if ("digital".equals(id)) id = "radar";

        String safe = id.replaceAll("[^a-zA-Z0-9_-]", "");
        if (safe.isEmpty()) safe = "sunrise";

        File wav = new File(ctx.getCacheDir(), "suno_hq_" + safe + "_v2.wav");
        if (wav.exists() && wav.length() > 4000) return wav;

        try {
            double dur = 3.2;
            if ("temple".equals(safe)) dur = 4.2;
            else if ("piano".equals(safe)) dur = 4.0;
            else if ("flute".equals(safe)) dur = 3.8;
            else if ("classic".equals(safe)) dur = 1.6;
            else if ("radar".equals(safe)) dur = 1.8;
            else if ("kalimba".equals(safe)) dur = 3.0;

            int total = (int) (SR * dur);
            double[] buf = new double[total];

            if ("temple".equals(safe)) {
                double[] strikes = {0.06, 2.16};
                for (double st : strikes) {
                    addNote(buf, 220.0, st, 3.8, 0.28, 0.85, 0.012, 0.0, 0.0, 0.8);
                    addNote(buf, 440.0, st, 3.2, 0.20, 1.05, 0.008, 0.0, 0.0, 1.4);
                    addNote(buf, 606.3, st, 2.6, 0.14, 1.35, 0.005, 0.0, 0.0, 2.1);
                    addNote(buf, 1188.9, st, 1.6, 0.08, 2.40, 0.003, 0.0, 0.0, 2.8);
                }
                applyReverb(buf, 0.42);
            } else if ("crystal".equals(safe)) {
                double[] f = {587.33, 739.99, 880.0, 1108.73, 987.77, 880.0, 739.99, 659.25, 880.0, 1174.66};
                double[] t = {0.04, 0.28, 0.52, 0.76, 1.06, 1.36, 1.72, 2.02, 2.32, 2.62};
                for (int k = 0; k < f.length; k++) {
                    addNote(buf, f[k], t[k], 1.25, 0.26, 2.9, 0.006, 0.32, 0.16, 1.2);
                }
                applyReverb(buf, 0.36);
            } else if ("piano".equals(safe)) {
                double[][] chords = {
                    {261.63, 329.63, 392.00, 493.88},
                    {220.00, 329.63, 392.00, 493.88},
                    {174.61, 261.63, 329.63, 440.00},
                    {196.00, 293.66, 392.00, 493.88}
                };
                for (int c = 0; c < chords.length; c++) {
                    double baseT = 0.05 + c * 0.98;
                    for (int k = 0; k < chords[c].length; k++) {
                        addNote(buf, chords[c][k], baseT + k * 0.055, 1.35, 0.14, 1.9, 0.022, 0.26, 0.10, 0.6);
                    }
                }
                applyReverb(buf, 0.32);
            } else if ("flute".equals(safe)) {
                double[] f = {392.0, 440.0, 493.88, 587.33, 659.25, 587.33, 493.88, 440.0};
                double[] t = {0.06, 0.48, 0.90, 1.32, 1.80, 2.34, 2.78, 3.22};
                for (int k = 0; k < f.length; k++) {
                    addFluteNote(buf, f[k], t[k], 0.56, 0.28);
                }
                applyReverb(buf, 0.38);
            } else if ("kalimba".equals(safe)) {
                double[] f = {523.25, 392.0, 659.25, 587.33, 523.25, 440.0, 392.0, 659.25, 587.33, 523.25};
                for (int k = 0; k < f.length; k++) {
                    addNote(buf, f[k], 0.04 + k * 0.29, 0.85, 0.30, 3.8, 0.004, 0.22, 0.12, 0.7);
                }
                applyReverb(buf, 0.28);
            } else if ("classic".equals(safe)) {
                for (int k = 0; k < 14; k++) {
                    double st = 0.04 + k * 0.062;
                    double f0 = (k % 2 == 0) ? 1480.0 : 1620.0;
                    addNote(buf, f0, st, 0.16, 0.22, 14.0, 0.002, 0.45, 0.28, 3.0);
                    addNote(buf, f0 * 1.54, st, 0.14, 0.16, 16.0, 0.002, 0.20, 0.0, 4.0);
                }
                applyReverb(buf, 0.14);
            } else if ("radar".equals(safe)) {
                double[] offs = {0.05, 0.28, 0.51, 0.95, 1.18, 1.41};
                for (double off : offs) {
                    addNote(buf, 880.0, off, 0.20, 0.30, 8.5, 0.006, 0.48, 0.24, 1.5);
                    addNote(buf, 1318.5, off, 0.18, 0.18, 10.0, 0.006, 0.25, 0.0, 1.8);
                }
                applyReverb(buf, 0.16);
            } else {
                // sunrise (default)
                double[] f = {523.25, 659.25, 783.99, 987.77, 880.0, 783.99, 659.25, 587.33, 783.99, 1046.50};
                double[] t = {0.04, 0.28, 0.52, 0.76, 1.08, 1.32, 1.56, 1.96, 2.24, 2.52};
                addNote(buf, 261.63, 0.04, 1.7, 0.16, 1.8, 0.03, 0.18, 0.0, 0.5);
                addNote(buf, 196.00, 1.96, 1.5, 0.16, 1.8, 0.03, 0.18, 0.0, 0.5);
                for (int k = 0; k < f.length; k++) {
                    addNote(buf, f[k], t[k], 0.92, 0.26, 3.6, 0.006, 0.28, 0.12, 0.9);
                }
                applyReverb(buf, 0.30);
            }

            writeWav(wav, buf);
            return wav;
        } catch (Exception e) {
            return null;
        }
    }

    private static void addNote(double[] buf, double freq, double startSec, double durSec,
                                double amp, double decay, double attackSec,
                                double h2, double h3, double detuneHz) {
        int n = buf.length;
        int s0 = (int) (startSec * SR);
        int len = (int) (durSec * SR);
        for (int i = 0; i < len; i++) {
            double t = i / (double) SR;
            double att = (attackSec > 0 && t < attackSec) ? (t / attackSec) : 1.0;
            double env = att * Math.exp(-decay * t);
            double w = Math.sin(2.0 * Math.PI * freq * t);
            if (detuneHz > 0.0) {
                w = 0.65 * w + 0.35 * Math.sin(2.0 * Math.PI * (freq + detuneHz) * t);
            }
            if (h2 > 0.0) w += h2 * Math.sin(2.0 * Math.PI * freq * 2.0 * t) * Math.exp(-decay * 1.4 * t);
            if (h3 > 0.0) w += h3 * Math.sin(2.0 * Math.PI * freq * 3.0 * t) * Math.exp(-decay * 2.0 * t);
            int idx = (s0 + i) % n;
            if (idx < 0) idx += n;
            buf[idx] += w * amp * env;
        }
    }

    private static void addFluteNote(double[] buf, double freq, double startSec, double durSec, double amp) {
        int n = buf.length;
        int s0 = (int) (startSec * SR);
        int len = (int) (durSec * SR);
        for (int i = 0; i < len; i++) {
            double t = i / (double) SR;
            double att = Math.min(1.0, t / 0.085);
            double rel = Math.min(1.0, Math.max(0.0, (durSec - t) / 0.14));
            double env = att * rel;
            double vib = 1.0 + 0.008 * Math.sin(2.0 * Math.PI * 5.2 * t);
            double w = Math.sin(2.0 * Math.PI * freq * vib * t)
                     + 0.22 * Math.sin(2.0 * Math.PI * freq * 2.0 * vib * t)
                     + 0.06 * Math.sin(2.0 * Math.PI * freq * 3.0 * t);
            int idx = (s0 + i) % n;
            if (idx < 0) idx += n;
            buf[idx] += w * amp * env;
        }
    }

    private static void applyReverb(double[] buf, double mix) {
        int n = buf.length;
        double[] wet = new double[n];
        int[] delays = {(int) (SR * 0.097), (int) (SR * 0.191), (int) (SR * 0.313), (int) (SR * 0.449)};
        double[] gains = {0.30, 0.21, 0.14, 0.09};
        for (int i = 0; i < n; i++) {
            double v = buf[i];
            for (int d = 0; d < delays.length; d++) {
                wet[(i + delays[d]) % n] += v * gains[d];
            }
        }
        for (int i = 0; i < n; i++) {
            buf[i] = buf[i] * (1.0 - mix * 0.25) + wet[i] * mix;
        }
    }

    private static void writeWav(File file, double[] buf) throws Exception {
        int dataSize = buf.length * 2;
        byte[] out = new byte[44 + dataSize];
        out[0]='R'; out[1]='I'; out[2]='F'; out[3]='F';
        putIntLE(out, 4, 36 + dataSize);
        out[8]='W'; out[9]='A'; out[10]='V'; out[11]='E';
        out[12]='f'; out[13]='m'; out[14]='t'; out[15]=' ';
        putIntLE(out, 16, 16);
        putShortLE(out, 20, 1);
        putShortLE(out, 22, 1);
        putIntLE(out, 24, SR);
        putIntLE(out, 28, SR * 2);
        putShortLE(out, 32, 2);
        putShortLE(out, 34, 16);
        out[36]='d'; out[37]='a'; out[38]='t'; out[39]='a';
        putIntLE(out, 40, dataSize);
        int idx = 44;
        for (double v : buf) {
            double c = Math.tanh(v * 1.18) * 0.92;
            short s = (short) (c * 32767.0);
            out[idx++] = (byte) (s & 0xff);
            out[idx++] = (byte) ((s >> 8) & 0xff);
        }
        File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(out);
            fos.flush();
        }
        tmp.renameTo(file);
    }

    private static void putIntLE(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xff);
        b[off + 1] = (byte) ((v >> 8) & 0xff);
        b[off + 2] = (byte) ((v >> 16) & 0xff);
        b[off + 3] = (byte) ((v >> 24) & 0xff);
    }

    private static void putShortLE(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xff);
        b[off + 1] = (byte) ((v >> 8) & 0xff);
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'MainActivity.java'), `package ${pkg};

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    private long lastBackPress = 0L;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(SunoAlarmPlugin.class);
        super.onCreate(savedInstanceState);

        SharedPreferences sp = getSharedPreferences("suno_alarm_native_prefs", MODE_PRIVATE);
        boolean isCeramic = "ceramic".equals(sp.getString("theme", "dark"));
        String bg = isCeramic ? "#F2EFE9" : "#0D0F12";
        applySystemBars(bg, isCeramic);

        if (getBridge() != null && getBridge().getWebView() != null) {
            WebView wv = getBridge().getWebView();
            wv.setBackgroundColor(Color.parseColor(bg));
            wv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            wv.setVerticalScrollBarEnabled(false);
            wv.setHorizontalScrollBarEnabled(false);
            WebSettings ws = wv.getSettings();
            ws.setTextZoom(100);
            ws.setBuiltInZoomControls(false);
            ws.setDisplayZoomControls(false);
            ws.setMediaPlaybackRequiresUserGesture(false);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (getBridge() != null && getBridge().getWebView() != null) {
                    getBridge().getWebView().evaluateJavascript(
                        "(function(){return window.__onNativeBack ? !!window.__onNativeBack() : false;})()",
                        value -> {
                            if (!"true".equals(value)) {
                                handleExitBack();
                            }
                        }
                    );
                } else {
                    handleExitBack();
                }
            }
        });
    }

    private void handleExitBack() {
        long now = System.currentTimeMillis();
        if (now - lastBackPress < 1800L) {
            moveTaskToBack(true);
        } else {
            lastBackPress = now;
            Toast.makeText(this, "Press back again to exit", Toast.LENGTH_SHORT).show();
        }
    }

    public void applySystemBars(String hexColor, boolean lightIcons) {
        runOnUiThread(() -> {
            try {
                int color = Color.parseColor(hexColor);
                Window w = getWindow();
                w.getDecorView().setBackgroundColor(color);
                w.setStatusBarColor(color);
                w.setNavigationBarColor(color);
                WindowInsetsControllerCompat ctrl = new WindowInsetsControllerCompat(w, w.getDecorView());
                ctrl.setAppearanceLightStatusBars(lightIcons);
                ctrl.setAppearanceLightNavigationBars(lightIcons);
            } catch (Exception ignored) {}
        });
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'SunoAlarmPlugin.java'), `package ${pkg};

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

@CapacitorPlugin(name = "SunoAlarm")
public class SunoAlarmPlugin extends Plugin {
    private static final String PREFS = "suno_alarm_native_prefs";

    private MediaPlayer previewPlayer;
    private TextToSpeech previewTts;
    private boolean previewTtsReady = false;
    private String pendingTtsText, pendingTtsLang;
    private float pendingTtsRate = 0.95f, pendingTtsPitch = 1.0f;

    private MediaRecorder recorder;
    private String recordingPath;
    private String recordingId;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoStopPreview = this::stopPreviewInternal;

    @PluginMethod
    public void syncAlarms(PluginCall call) {
        String json = call.getString("alarmsJson", "[]");
        long nextMs = AlarmScheduler.saveAndScheduleAll(getContext(), json);
        JSObject ret = new JSObject();
        ret.put("nextTriggerMs", nextMs);
        call.resolve(ret);
    }

    @PluginMethod
    public void consumeFiredOneTimeIds(PluginCall call) {
        JSArray ids = AlarmScheduler.consumeFiredIds(getContext());
        JSObject ret = new JSObject();
        ret.put("ids", ids);
        call.resolve(ret);
    }

    @PluginMethod
    public void setAlarmMode(PluginCall call) {
        String mode = call.getString("mode", "normal");
        getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("alarm_mode", mode).apply();
        call.resolve();
    }

    @PluginMethod
    public void setGlobalSettings(PluginCall call) {
        SharedPreferences.Editor ed = getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        if (call.hasOption("mode")) ed.putString("alarm_mode", call.getString("mode", "normal"));
        if (call.hasOption("theme")) ed.putString("theme", call.getString("theme", "dark"));
        if (call.hasOption("fadeInSec")) ed.putInt("fade_in_sec", call.getInt("fadeInSec", 8));
        if (call.hasOption("autoStopMin")) ed.putInt("auto_stop_min", call.getInt("autoStopMin", 10));
        if (call.hasOption("snoozeMin")) ed.putInt("snooze_min", call.getInt("snoozeMin", 5));
        if (call.hasOption("volumeKeyAction")) ed.putString("vol_key_action", call.getString("volumeKeyAction", "snooze"));
        ed.apply();
        call.resolve();
    }

    @PluginMethod
    public void setSystemBars(PluginCall call) {
        String bg = call.getString("bgColor", "#0D0F12");
        boolean light = Boolean.TRUE.equals(call.getBoolean("lightIcons", false));
        Activity act = getActivity();
        if (act instanceof MainActivity) {
            ((MainActivity) act).applySystemBars(bg, light);
        }
        call.resolve();
    }

    @PluginMethod
    public void haptic(PluginCall call) {
        String style = call.getString("style", "light");
        try {
            Vibrator v = (Vibrator) getContext().getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                int ms = 14;
                int amp = 80;
                if ("medium".equals(style)) { ms = 24; amp = 140; }
                else if ("heavy".equals(style)) { ms = 38; amp = 210; }
                else if ("tick".equals(style)) { ms = 8; amp = 55; }
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createOneShot(ms, amp));
                } else {
                    v.vibrate(ms);
                }
            }
        } catch (Exception ignored) {}
        call.resolve();
    }

    @PluginMethod
    public void getSystemTones(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("tones", ToneEngine.getSystemAlarmTones(getContext()));
        call.resolve(ret);
    }

    @PluginMethod
    public void saveVoiceClip(PluginCall call) {
        String id = call.getString("id", "");
        String b64 = call.getString("audioBase64", "");
        String ext = call.getString("ext", "webm");
        if (id != null && !id.isEmpty() && b64 != null && !b64.isEmpty()) {
            try {
                String safeId = ToneEngine.safeId(id);
                String safeExt = (ext != null ? ext.replaceAll("[^a-zA-Z0-9]", "").toLowerCase() : "webm");
                if (safeExt.isEmpty()) safeExt = "webm";
                ToneEngine.deleteVoiceClips(getContext(), id);
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                File out = new File(getContext().getFilesDir(), "voice_" + safeId + "." + safeExt);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(bytes);
                    fos.flush();
                }
            } catch (Exception ignored) {}
        }
        call.resolve();
    }

    @PluginMethod
    public void deleteVoiceClip(PluginCall call) {
        ToneEngine.deleteVoiceClips(getContext(), call.getString("id", ""));
        call.resolve();
    }

    @PluginMethod
    public void startRecording(PluginCall call) {
        if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            call.reject("MIC_PERMISSION_REQUIRED");
            return;
        }
        stopPreviewInternal();
        stopRecorderInternal(false);
        String id = call.getString("id", "rec_" + System.currentTimeMillis());
        try {
            String safeId = ToneEngine.safeId(id);
            File out = new File(getContext().getFilesDir(), "voice_" + safeId + "_tmp.m4a");
            recorder = (Build.VERSION.SDK_INT >= 31) ? new MediaRecorder(getContext()) : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(128000);
            recorder.setMaxDuration(30000);
            recorder.setOutputFile(out.getAbsolutePath());
            recorder.prepare();
            recorder.start();
            recordingPath = out.getAbsolutePath();
            recordingId = id;
            JSObject ret = new JSObject();
            ret.put("started", true);
            ret.put("id", id);
            call.resolve(ret);
        } catch (Exception e) {
            stopRecorderInternal(false);
            call.reject("REC_FAILED");
        }
    }

    @PluginMethod
    public void stopRecording(PluginCall call) {
        boolean save = Boolean.TRUE.equals(call.getBoolean("save", true));
        boolean ok = stopRecorderInternal(save);
        JSObject ret = new JSObject();
        ret.put("saved", ok);
        call.resolve(ret);
    }

    private boolean stopRecorderInternal(boolean save) {
        boolean ok = false;
        if (recorder != null) {
            try { recorder.stop(); ok = true; } catch (Exception ignored) {}
            try { recorder.release(); } catch (Exception ignored) {}
            recorder = null;
        }
        if (recordingPath != null && recordingId != null) {
            File tmp = new File(recordingPath);
            if (save && ok && tmp.exists() && tmp.length() > 300) {
                ToneEngine.deleteVoiceClips(getContext(), recordingId);
                File dest = new File(getContext().getFilesDir(), "voice_" + ToneEngine.safeId(recordingId) + ".m4a");
                ok = tmp.renameTo(dest);
            } else {
                tmp.delete();
                ok = false;
            }
        }
        recordingPath = null;
        recordingId = null;
        return ok;
    }

    @PluginMethod
    public void saveCustomAudio(PluginCall call) {
        String id = call.getString("id", "");
        String b64 = call.getString("audioBase64", "");
        String ext = call.getString("ext", "mp3");
        if (id != null && !id.isEmpty() && b64 != null && !b64.isEmpty()) {
            try {
                String safeId = ToneEngine.safeId(id);
                String safeExt = (ext != null ? ext.replaceAll("[^a-zA-Z0-9]", "").toLowerCase() : "mp3");
                if (safeExt.isEmpty()) safeExt = "mp3";
                ToneEngine.deleteCustomAudios(getContext(), id);
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                File out = new File(getContext().getFilesDir(), "custom_" + safeId + "." + safeExt);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    fos.write(bytes);
                    fos.flush();
                }
            } catch (Exception ignored) {}
        }
        call.resolve();
    }

    @PluginMethod
    public void deleteCustomAudio(PluginCall call) {
        ToneEngine.deleteCustomAudios(getContext(), call.getString("id", ""));
        call.resolve();
    }

    @PluginMethod
    public void previewTone(PluginCall call) {
        String soundId = call.getString("soundId", "sunrise");
        String voiceClipId = call.getString("voiceClipId", "");
        stopPreviewInternal();
        if ("none".equals(soundId) && (voiceClipId == null || voiceClipId.isEmpty())) {
            call.resolve();
            return;
        }
        new Thread(() -> {
            try {
                File targetFile = null;
                Uri targetUri = null;
                if (voiceClipId != null && !voiceClipId.isEmpty()) {
                    targetFile = ToneEngine.findVoiceClip(getContext(), voiceClipId);
                } else if (soundId != null && soundId.startsWith("sys:")) {
                    targetUri = Uri.parse(soundId.substring(4));
                } else if (soundId != null && soundId.startsWith("mp3_")) {
                    targetFile = ToneEngine.findCustomAudio(getContext(), soundId);
                } else {
                    targetFile = ToneEngine.getBuiltInToneFile(getContext(), soundId);
                }
                final File f = targetFile;
                final Uri u = targetUri;
                handler.post(() -> {
                    try {
                        stopPreviewPlayer();
                        if (f == null && u == null) return;
                        previewPlayer = new MediaPlayer();
                        previewPlayer.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build());
                        if (f != null) previewPlayer.setDataSource(f.getAbsolutePath());
                        else previewPlayer.setDataSource(getContext(), u);
                        previewPlayer.setLooping(voiceClipId == null || voiceClipId.isEmpty());
                        previewPlayer.setVolume(0.92f, 0.92f);
                        previewPlayer.setOnCompletionListener(mp -> stopPreviewPlayer());
                        previewPlayer.prepare();
                        previewPlayer.start();
                        handler.removeCallbacks(autoStopPreview);
                        handler.postDelayed(autoStopPreview, 9000L);
                    } catch (Exception ignored) {}
                });
            } catch (Exception ignored) {}
        }).start();
        call.resolve();
    }

    @PluginMethod
    public void previewTts(PluginCall call) {
        String text = call.getString("text", "Good morning! Time to wake up.");
        String lang = call.getString("lang", "hi-IN");
        float rate = call.getFloat("rate", 0.95f);
        float pitch = call.getFloat("pitch", 1.0f);
        stopPreviewPlayer();
        if (previewTts == null) {
            pendingTtsText = text;
            pendingTtsLang = lang;
            pendingTtsRate = rate;
            pendingTtsPitch = pitch;
            previewTts = new TextToSpeech(getContext().getApplicationContext(), status -> {
                if (status == TextToSpeech.SUCCESS) {
                    previewTtsReady = true;
                    if (pendingTtsText != null) {
                        speakPreview(pendingTtsText, pendingTtsLang, pendingTtsRate, pendingTtsPitch);
                        pendingTtsText = null;
                    }
                }
            });
        } else if (previewTtsReady) {
            speakPreview(text, lang, rate, pitch);
        }
        call.resolve();
    }

    private void speakPreview(String text, String lang, float rate, float pitch) {
        try {
            if (previewTts == null) return;
            previewTts.setLanguage(Locale.forLanguageTag(lang != null ? lang : "hi-IN"));
            previewTts.setSpeechRate(Math.max(0.6f, Math.min(1.5f, rate)));
            previewTts.setPitch(Math.max(0.7f, Math.min(1.4f, pitch)));
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM);
            previewTts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "PREVIEW_UTT");
        } catch (Exception ignored) {}
    }

    @PluginMethod
    public void stopPreview(PluginCall call) {
        stopPreviewInternal();
        call.resolve();
    }

    private void stopPreviewPlayer() {
        handler.removeCallbacks(autoStopPreview);
        if (previewPlayer != null) {
            try { previewPlayer.stop(); } catch (Exception ignored) {}
            try { previewPlayer.release(); } catch (Exception ignored) {}
            previewPlayer = null;
        }
    }

    private void stopPreviewInternal() {
        stopPreviewPlayer();
        if (previewTts != null) {
            try { previewTts.stop(); } catch (Exception ignored) {}
        }
    }

    @PluginMethod
    public void testAlarmNow(PluginCall call) {
        stopPreviewInternal();
        Calendar cal = Calendar.getInstance();
        Intent i = new Intent(getContext(), AlarmService.class);
        i.setAction(AlarmService.ACTION_START);
        i.putExtra("id", call.getString("id", "test_alarm"));
        i.putExtra("title", call.getString("title", "Test Alarm"));
        i.putExtra("message", call.getString("message", "SunoAlarm is working loud and clear!"));
        i.putExtra("lang", call.getString("lang", "hi-IN"));
        i.putExtra("sound", call.getString("sound", "sunrise"));
        i.putExtra("useVoiceClip", Boolean.TRUE.equals(call.getBoolean("useVoiceClip", false)));
        i.putExtra("rate", call.getFloat("rate", 0.95f));
        i.putExtra("pitch", call.getFloat("pitch", 1.0f));
        i.putExtra("snoozeMin", call.getInt("snoozeMin", 5));
        i.putExtra("dismissMode", call.getString("dismissMode", "slide"));
        i.putExtra("vibratePattern", call.getString("vibratePattern", "heartbeat"));
        i.putExtra("fadeInSec", call.getInt("fadeInSec", 6));
        i.putExtra("speakTime", Boolean.TRUE.equals(call.getBoolean("speakTime", true)));
        i.putExtra("speakPrefix", call.getString("speakPrefix", ""));
        i.putExtra("autoStopMin", 2);
        i.putExtra("alarmMode", call.getString("alarmMode", "normal"));
        i.putExtra("hour24", cal.get(Calendar.HOUR_OF_DAY));
        i.putExtra("minute", cal.get(Calendar.MINUTE));
        i.putExtra("reqCode", 98999);
        i.putExtra("isTest", true);
        ContextCompat.startForegroundService(getContext(), i);
        call.resolve();
    }

    @PluginMethod
    public void checkPermissions(PluginCall call) {
        Context ctx = getContext();
        boolean notif = true;
        if (Build.VERSION.SDK_INT >= 33) {
            notif = ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        boolean mic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean exact = true;
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            exact = (am == null) || am.canScheduleExactAlarms();
        }
        boolean fullScreen = true;
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            fullScreen = (nm == null) || nm.canUseFullScreenIntent();
        }
        boolean batteryOk = true;
        if (Build.VERSION.SDK_INT >= 23) {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            batteryOk = (pm == null) || pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
        }
        JSObject ret = new JSObject();
        ret.put("notifications", notif);
        ret.put("microphone", mic);
        ret.put("exactAlarm", exact);
        ret.put("fullScreenIntent", fullScreen);
        ret.put("batteryUnrestricted", batteryOk);
        call.resolve(ret);
    }

    @PluginMethod
    public void requestRuntimePermissions(PluginCall call) {
        List<String> perms = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (ContextCompat.checkSelfPermission(getContext(), Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.RECORD_AUDIO);
        }
        if (!perms.isEmpty() && getActivity() != null) {
            ActivityCompat.requestPermissions(getActivity(), perms.toArray(new String[0]), 201);
        }
        call.resolve();
    }

    @PluginMethod
    public void openPermissionSetting(PluginCall call) {
        String type = call.getString("type", "app");
        Context ctx = getContext();
        Intent i;
        try {
            if ("exactAlarm".equals(type) && Build.VERSION.SDK_INT >= 31) {
                i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.getPackageName()));
            } else if ("fullScreen".equals(type) && Build.VERSION.SDK_INT >= 34) {
                i = new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", Uri.parse("package:" + ctx.getPackageName()));
            } else if ("battery".equals(type) && Build.VERSION.SDK_INT >= 23) {
                i = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            } else if ("notifications".equals(type) && Build.VERSION.SDK_INT >= 26) {
                i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, ctx.getPackageName());
            } else if ("tts".equals(type)) {
                i = new Intent("com.android.settings.TTS_SETTINGS");
            } else {
                i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.getPackageName()));
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            try {
                Intent fb = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.getPackageName()));
                fb.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(fb);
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

    @Override
    protected void handleOnDestroy() {
        stopPreviewPlayer();
        stopRecorderInternal(false);
        if (previewTts != null) {
            try { previewTts.stop(); previewTts.shutdown(); previewTts = null; } catch (Exception ignored) {}
        }
        super.handleOnDestroy();
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmScheduler.java'), `package ${pkg};

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import com.getcapacitor.JSArray;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;

public class AlarmScheduler {
    private static final String PREFS = "suno_alarm_native_prefs";
    private static final String KEY_ALARMS = "alarms_json";
    private static final String KEY_CODES = "req_codes";
    private static final String KEY_FIRED = "fired_once_ids";

    public static long saveAndScheduleAll(Context ctx, String alarmsJson) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_ALARMS, alarmsJson).apply();
        return rescheduleFromPrefs(ctx);
    }

    public static void onAlarmFired(Context ctx, String firedId) {
        if (firedId != null && !firedId.isEmpty()) {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            try {
                JSONArray arr = new JSONArray(sp.getString(KEY_ALARMS, "[]"));
                boolean changed = false;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject a = arr.getJSONObject(i);
                    if (firedId.equals(a.optString("id", ""))) {
                        JSONArray days = a.optJSONArray("days");
                        boolean isOnce = (days == null || days.length() == 0);
                        if (isOnce && a.optBoolean("enabled", false)) {
                            a.put("enabled", false);
                            changed = true;
                            Set<String> fired = new HashSet<>(sp.getStringSet(KEY_FIRED, new HashSet<>()));
                            fired.add(firedId);
                            sp.edit().putStringSet(KEY_FIRED, fired).apply();
                        }
                        break;
                    }
                }
                if (changed) {
                    sp.edit().putString(KEY_ALARMS, arr.toString()).apply();
                }
            } catch (Exception ignored) {}
        }
        rescheduleFromPrefs(ctx);
    }

    public static JSArray consumeFiredIds(Context ctx) {
        JSArray out = new JSArray();
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> fired = new HashSet<>(sp.getStringSet(KEY_FIRED, new HashSet<>()));
        for (String id : fired) out.put(id);
        if (!fired.isEmpty()) {
            sp.edit().remove(KEY_FIRED).apply();
        }
        return out;
    }

    public static long rescheduleFromPrefs(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return -1L;

        Set<String> oldCodes = new HashSet<>(sp.getStringSet(KEY_CODES, new HashSet<>()));
        for (String c : oldCodes) {
            try {
                int code = Integer.parseInt(c);
                Intent i = new Intent(ctx, AlarmReceiver.class);
                PendingIntent pi = PendingIntent.getBroadcast(
                    ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );
                am.cancel(pi);
            } catch (Exception ignored) {}
        }

        String defMode = sp.getString("alarm_mode", "normal");
        int defFade = sp.getInt("fade_in_sec", 8);
        int defAutoStop = sp.getInt("auto_stop_min", 10);
        int defSnooze = sp.getInt("snooze_min", 5);

        Set<String> newCodes = new HashSet<>();
        long earliest = Long.MAX_VALUE;
        try {
            JSONArray arr = new JSONArray(sp.getString(KEY_ALARMS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject a = arr.getJSONObject(i);
                if (!a.optBoolean("enabled", false)) continue;

                String id = a.optString("id", "alm_" + i);
                int hour24 = a.optInt("hour24", 7);
                int minute = a.optInt("minute", 0);
                JSONArray days = a.optJSONArray("days");

                long triggerAt = computeNextTrigger(hour24, minute, days);
                if (triggerAt <= 0) continue;
                if (triggerAt < earliest) earliest = triggerAt;

                int reqCode = ((id.hashCode() & 0x7fffffff) % 80000) + 100;
                Bundle b = new Bundle();
                b.putString("id", id);
                b.putString("title", a.optString("title", "SunoAlarm"));
                b.putString("message", a.optString("message", ""));
                b.putString("lang", a.optString("lang", "hi-IN"));
                b.putString("sound", a.optString("sound", "sunrise"));
                b.putBoolean("useVoiceClip", a.optBoolean("useVoiceClip", false));
                b.putFloat("rate", (float) a.optDouble("rate", 0.95));
                b.putFloat("pitch", (float) a.optDouble("pitch", 1.0));
                b.putInt("snoozeMin", a.optInt("snoozeMin", defSnooze));
                b.putString("dismissMode", a.optString("dismissMode", "slide"));
                b.putString("vibratePattern", a.optString("vibratePattern", "heartbeat"));
                b.putInt("fadeInSec", a.optInt("fadeInSec", defFade));
                b.putBoolean("speakTime", a.optBoolean("speakTime", false));
                b.putString("speakPrefix", a.optString("speakPrefix", ""));
                b.putInt("autoStopMin", a.optInt("autoStopMin", defAutoStop));
                b.putString("alarmMode", a.optString("alarmMode", defMode));
                b.putInt("hour24", hour24);
                b.putInt("minute", minute);
                b.putInt("reqCode", reqCode);
                b.putBoolean("isSnooze", false);
                b.putBoolean("isTest", false);

                scheduleExact(ctx, am, reqCode, triggerAt, b);
                newCodes.add(String.valueOf(reqCode));
            }
        } catch (Exception ignored) {}

        sp.edit().putStringSet(KEY_CODES, newCodes).apply();
        return earliest == Long.MAX_VALUE ? -1L : earliest;
    }

    public static void scheduleSnooze(Context ctx, Bundle src, int snoozeMin) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        int mins = Math.max(1, Math.min(60, snoozeMin));
        long triggerAt = System.currentTimeMillis() + (mins * 60L * 1000L);
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(triggerAt);

        Bundle b = (src != null) ? new Bundle(src) : new Bundle();
        String id = b.getString("id", "snooze");
        String title = b.getString("title", "SunoAlarm");
        if (!title.endsWith("(Snooze)")) title = title + " (Snooze)";
        int reqCode = 90000 + ((id.hashCode() & 0x7fffffff) % 8000);

        b.putString("title", title);
        b.putInt("hour24", cal.get(Calendar.HOUR_OF_DAY));
        b.putInt("minute", cal.get(Calendar.MINUTE));
        b.putInt("reqCode", reqCode);
        b.putBoolean("isSnooze", true);
        b.putBoolean("isTest", false);

        scheduleExact(ctx, am, reqCode, triggerAt, b);
    }

    private static void scheduleExact(Context ctx, AlarmManager am, int reqCode, long triggerAt, Bundle extras) {
        Intent intent = new Intent(ctx, AlarmReceiver.class);
        intent.putExtras(extras);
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
        long now = System.currentTimeMillis() + 10000L;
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
        for (int i = 0; i < days.length(); i++) allowed.add(days.optInt(i, -1));

        for (int offset = 0; offset <= 7; offset++) {
            Calendar c = (Calendar) base.clone();
            c.add(Calendar.DAY_OF_YEAR, offset);
            int jsDay = c.get(Calendar.DAY_OF_WEEK) - 1;
            if (c.getTimeInMillis() > now && allowed.contains(jsDay)) {
                return c.getTimeInMillis();
            }
        }
        return -1L;
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmReceiver.java'), `package ${pkg};

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.PowerManager;
import androidx.core.content.ContextCompat;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context context, Intent intent) {
        try {
            PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                PowerManager.WakeLock wl = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                    "SunoAlarm:WakeLock"
                );
                wl.acquire(10000L);
            }
        } catch (Exception ignored) {}

        Bundle extras = (intent != null && intent.getExtras() != null) ? new Bundle(intent.getExtras()) : new Bundle();
        Intent serviceIntent = new Intent(context, AlarmService.class);
        serviceIntent.setAction(AlarmService.ACTION_START);
        serviceIntent.putExtras(extras);

        try {
            ContextCompat.startForegroundService(context, serviceIntent);
        } catch (Exception ignored) {}

        boolean isSnooze = extras.getBoolean("isSnooze", false);
        boolean isTest = extras.getBoolean("isTest", false);
        if (!isSnooze && !isTest) {
            AlarmScheduler.onAlarmFired(context, extras.getString("id", ""));
        }
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmService.java'), `package ${pkg};

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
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
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public class AlarmService extends Service implements TextToSpeech.OnInitListener {
    public static final String ACTION_START = "${pkg}.ACTION_START";
    public static final String ACTION_STOP = "${pkg}.ACTION_STOP";
    public static final String ACTION_SNOOZE = "${pkg}.ACTION_SNOOZE";
    public static final String CHANNEL_ID = "suno_alarm_ring_v4";
    public static final int NOTIF_ID = 9001;

    private MediaPlayer mediaPlayer;
    private TextToSpeech tts;
    private Vibrator vibrator;
    private PowerManager.WakeLock cpuWakeLock;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Bundle activeExtras = new Bundle();
    private String alarmId = "", alarmTitle = "SunoAlarm", alarmMessage = "", alarmLang = "hi-IN";
    private String alarmSound = "sunrise", vibratePattern = "heartbeat", speakPrefix = "";
    private boolean useVoiceClip = false, speakTime = false, isTest = false;
    private float ttsRate = 0.95f, ttsPitch = 1.0f;
    private int snoozeMin = 5, fadeInSec = 8, autoStopMin = 10;

    private boolean isStopping = false;
    private boolean isSpeaking = false;
    private boolean fallbackStarted = false;
    private float fadeProgress = 1.0f;
    private long fadeStartMs = 0L;
    private int uttSeq = 0;

    private final Runnable fadeRunnable = new Runnable() {
        @Override
        public void run() {
            if (isStopping) return;
            long elapsed = System.currentTimeMillis() - fadeStartMs;
            long dur = Math.max(1L, fadeInSec * 1000L);
            fadeProgress = Math.min(1.0f, elapsed / (float) dur);
            updatePlayerVolume();
            if (fadeProgress < 1.0f) {
                handler.postDelayed(this, 250L);
            }
        }
    };

    private final Runnable speakWatchdog = () -> {
        if (isStopping) return;
        isSpeaking = false;
        updatePlayerVolume();
        scheduleNextSpeak(3000L);
    };

    private final Runnable speakRunnable = () -> {
        if (isStopping || tts == null) return;
        String text = buildSpokenText();
        if (text.isEmpty()) return;
        Bundle params = new Bundle();
        params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "SUNO_UTT_" + (uttSeq++));
        handler.removeCallbacks(speakWatchdog);
        handler.postDelayed(speakWatchdog, 28000L);
    };

    private final Runnable autoStopRunnable = () -> {
        cleanup();
        AlarmActivity.closeIfOpen();
        stopForegroundCompat();
        stopSelf();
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
            stopForegroundCompat();
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_SNOOZE.equals(action)) {
            Bundle src = (intent != null && intent.getExtras() != null && !intent.getExtras().isEmpty())
                ? new Bundle(intent.getExtras()) : new Bundle(activeExtras);
            int mins = src.getInt("snoozeMin", snoozeMin);
            boolean test = src.getBoolean("isTest", isTest);
            cleanup();
            AlarmActivity.closeIfOpen();
            if (!test) {
                AlarmScheduler.scheduleSnooze(this, src, mins);
            }
            stopForegroundCompat();
            stopSelf();
            return START_NOT_STICKY;
        }

        cleanup();
        isStopping = false;
        isSpeaking = false;
        fallbackStarted = false;

        activeExtras = (intent != null && intent.getExtras() != null) ? new Bundle(intent.getExtras()) : new Bundle();
        alarmId = activeExtras.getString("id", "");
        alarmTitle = activeExtras.getString("title", "SunoAlarm");
        alarmMessage = activeExtras.getString("message", "");
        alarmLang = activeExtras.getString("lang", "hi-IN");
        alarmSound = activeExtras.getString("sound", "sunrise");
        useVoiceClip = activeExtras.getBoolean("useVoiceClip", false);
        ttsRate = Math.max(0.6f, Math.min(1.5f, activeExtras.getFloat("rate", 0.95f)));
        ttsPitch = Math.max(0.7f, Math.min(1.4f, activeExtras.getFloat("pitch", 1.0f)));
        snoozeMin = Math.max(1, activeExtras.getInt("snoozeMin", 5));
        vibratePattern = activeExtras.getString("vibratePattern", "heartbeat");
        fadeInSec = Math.max(0, Math.min(30, activeExtras.getInt("fadeInSec", 8)));
        speakTime = activeExtras.getBoolean("speakTime", false);
        speakPrefix = activeExtras.getString("speakPrefix", "");
        autoStopMin = Math.max(1, Math.min(30, activeExtras.getInt("autoStopMin", 10)));
        isTest = activeExtras.getBoolean("isTest", false);
        String mode = activeExtras.getString("alarmMode", "normal");

        boolean allowSound = "normal".equals(mode) || "sound".equals(mode);
        boolean allowVibrate = ("normal".equals(mode) || "vibrate".equals(mode)) && !"none".equals(vibratePattern);

        acquireCpuWakeLock();

        File voiceFile = (allowSound && useVoiceClip) ? ToneEngine.findVoiceClip(this, alarmId) : null;
        boolean playingVoice = (voiceFile != null);
        activeExtras.putBoolean("usingVoiceClip", playingVoice);

        Intent fullIntent = new Intent(this, AlarmActivity.class);
        fullIntent.putExtras(activeExtras);
        fullIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        Notification notif = buildAlarmNotification(fullIntent, activeExtras.getInt("reqCode", 9001));
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, notif);
        }

        if (isTest) {
            try { startActivity(fullIntent); } catch (Exception ignored) {}
        }

        if (allowVibrate) startVibration();

        if (allowSound) {
            requestAudioFocus();
            fadeStartMs = System.currentTimeMillis();
            fadeProgress = (fadeInSec > 0) ? 0.0f : 1.0f;
            if (fadeInSec > 0) handler.postDelayed(fadeRunnable, 250L);

            if (voiceFile != null) {
                playVoiceFileOnce(voiceFile);
            } else {
                startAlarmToneAndTts();
            }
        }

        handler.postDelayed(autoStopRunnable, autoStopMin * 60L * 1000L);
        return START_NOT_STICKY;
    }

    private String buildSpokenText() {
        StringBuilder sb = new StringBuilder();
        if (speakTime) {
            if (speakPrefix != null && !speakPrefix.trim().isEmpty()) {
                sb.append(speakPrefix.trim()).append(". ");
            }
            try {
                DateFormat df = DateFormat.getTimeInstance(DateFormat.SHORT, Locale.forLanguageTag(alarmLang));
                sb.append(df.format(new Date())).append(". ");
            } catch (Exception ignored) {}
        }
        String msg = (alarmMessage != null) ? alarmMessage.trim() : "";
        if (!msg.isEmpty()) {
            sb.append(msg);
        } else if (!speakTime && alarmTitle != null && !alarmTitle.trim().isEmpty()) {
            sb.append(alarmTitle.trim());
        }
        return sb.toString().trim();
    }

    private void scheduleNextSpeak(long delayMs) {
        if (isStopping) return;
        handler.removeCallbacks(speakRunnable);
        handler.removeCallbacks(speakWatchdog);
        handler.postDelayed(speakRunnable, delayMs);
    }

    private Notification buildAlarmNotification(Intent fullIntent, int reqCode) {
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
        snoozeIntent.putExtras(activeExtras);
        PendingIntent snoozePi = PendingIntent.getService(
            this, 9102, snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String body = (alarmMessage != null && !alarmMessage.trim().isEmpty()) ? alarmMessage : "Alarm is ringing";
        return new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(alarmTitle)
            .setContentText(body)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullPi, true)
            .setContentIntent(fullPi)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(0, "STOP", stopPi)
            .addAction(0, "SNOOZE " + snoozeMin + "M", snoozePi)
            .build();
    }

    private AudioAttributes alarmAudioAttrs() {
        return new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build();
    }

    private void requestAudioFocus() {
        try {
            audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(alarmAudioAttrs())
                    .setWillPauseWhenDucked(false)
                    .build();
                audioManager.requestAudioFocus(focusRequest);
            } else {
                audioManager.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
            }
        } catch (Exception ignored) {}
    }

    private void abandonAudioFocus() {
        try {
            if (audioManager == null) return;
            if (Build.VERSION.SDK_INT >= 26 && focusRequest != null) {
                audioManager.abandonAudioFocusRequest(focusRequest);
                focusRequest = null;
            } else {
                audioManager.abandonAudioFocus(null);
            }
        } catch (Exception ignored) {}
    }

    private void acquireCpuWakeLock() {
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                cpuWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SunoAlarm:ServiceLock");
                cpuWakeLock.acquire((autoStopMin + 1) * 60L * 1000L);
            }
        } catch (Exception ignored) {}
    }

    private void playVoiceFileOnce(File voiceFile) {
        if (isStopping) return;
        try {
            releasePlayer();
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(alarmAudioAttrs());
            mediaPlayer.setDataSource(voiceFile.getAbsolutePath());
            updatePlayerVolume();
            mediaPlayer.setOnCompletionListener(mp -> {
                if (!isStopping) handler.postDelayed(() -> playVoiceFileOnce(voiceFile), 1400L);
            });
            mediaPlayer.setOnErrorListener((mp, w, e) -> {
                startAlarmToneAndTts();
                return true;
            });
            mediaPlayer.prepare();
            mediaPlayer.start();
        } catch (Exception e) {
            startAlarmToneAndTts();
        }
    }

    private void startAlarmToneAndTts() {
        if (isStopping || fallbackStarted) return;
        fallbackStarted = true;
        if (!"none".equals(alarmSound)) {
            startSelectedAudioAsync();
        }
        if (!buildSpokenText().isEmpty() && tts == null) {
            tts = new TextToSpeech(this, this);
        }
    }

    private void startSelectedAudioAsync() {
        final String snd = alarmSound;
        new Thread(() -> {
            File file = null;
            Uri uri = null;
            if (snd != null && snd.startsWith("sys:")) {
                uri = Uri.parse(snd.substring(4));
            } else if (snd != null && snd.startsWith("mp3_")) {
                file = ToneEngine.findCustomAudio(this, snd);
            } else {
                file = ToneEngine.getBuiltInToneFile(this, snd);
            }
            final File f = file;
            final Uri u = uri;
            handler.post(() -> {
                if (isStopping) return;
                if (f != null && playLooping(f.getAbsolutePath(), null)) return;
                if (u != null && playLooping(null, u)) return;
                playSystemFallbackRingtone();
            });
        }).start();
    }

    private boolean playLooping(String path, Uri uri) {
        try {
            releasePlayer();
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setAudioAttributes(alarmAudioAttrs());
            if (path != null) mediaPlayer.setDataSource(path);
            else mediaPlayer.setDataSource(this, uri);
            mediaPlayer.setLooping(true);
            updatePlayerVolume();
            mediaPlayer.setOnErrorListener((mp, w, e) -> {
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
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            if (uri != null) playLooping(null, uri);
        } catch (Exception ignored) {}
    }

    private void updatePlayerVolume() {
        try {
            if (mediaPlayer == null) return;
            float base = (float) (0.08 + 0.87 * fadeProgress);
            float vol = isSpeaking ? Math.min(base, 0.14f) : base;
            mediaPlayer.setVolume(vol, vol);
        } catch (Exception ignored) {}
    }

    private void releasePlayer() {
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); } catch (Exception ignored) {}
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
    }

    private void startVibration() {
        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator == null || !vibrator.hasVibrator()) return;
            long[] pattern;
            if ("gentle".equals(vibratePattern)) pattern = new long[]{0, 240, 850};
            else if ("strong".equals(vibratePattern)) pattern = new long[]{0, 620, 280};
            else pattern = new long[]{0, 180, 140, 280, 880};
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
            } else {
                vibrator.vibrate(pattern, 0);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS || isStopping || tts == null) return;
        try {
            tts.setLanguage(Locale.forLanguageTag(alarmLang));
        } catch (Exception e) {
            tts.setLanguage(Locale.getDefault());
        }
        tts.setSpeechRate(ttsRate);
        tts.setPitch(ttsPitch);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {
                handler.post(() -> { isSpeaking = true; updatePlayerVolume(); });
            }
            @Override public void onDone(String id) {
                handler.post(() -> {
                    handler.removeCallbacks(speakWatchdog);
                    isSpeaking = false;
                    updatePlayerVolume();
                    scheduleNextSpeak(2600L);
                });
            }
            @Override public void onError(String id) {
                handler.post(() -> {
                    handler.removeCallbacks(speakWatchdog);
                    isSpeaking = false;
                    updatePlayerVolume();
                    scheduleNextSpeak(4200L);
                });
            }
        });
        scheduleNextSpeak("none".equals(alarmSound) ? 400L : 1400L);
    }

    private void stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
    }

    private void cleanup() {
        isStopping = true;
        isSpeaking = false;
        handler.removeCallbacksAndMessages(null);
        try { if (tts != null) { tts.stop(); tts.shutdown(); tts = null; } } catch (Exception ignored) {}
        releasePlayer();
        abandonAudioFocus();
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

fs.writeFileSync(path.join(javaDir, 'BootReceiver.java'), `package ${pkg};

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            AlarmScheduler.rescheduleFromPrefs(context);
        } catch (Exception ignored) {}
    }
}
`);

fs.writeFileSync(path.join(javaDir, 'AlarmActivity.java'), `package ${pkg};

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsControllerCompat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class AlarmActivity extends AppCompatActivity implements SensorEventListener {
    private static AlarmActivity activeInstance;

    private Bundle extras = new Bundle();
    private String dismissMode = "slide";
    private String volKeyAction = "snooze";
    private int snoozeMin = 5;
    private boolean isTest = false;

    private SensorManager sensorManager;
    private Sensor accelerometer;
    private int shakeCount = 0;
    private static final int SHAKE_TARGET = 6;
    private long lastShakeMs = 0L;
    private TextView shakeLabel;
    private ProgressBar shakeBar;
    private ObjectAnimator pulseAnim;

    public static void closeIfOpen() {
        final AlarmActivity inst = activeInstance;
        if (inst != null) {
            inst.runOnUiThread(() -> {
                try { inst.finishAndRemoveTask(); } catch (Exception ignored) {}
            });
        }
    }

    @Override
    @SuppressWarnings("deprecation")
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

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {}
        });

        SharedPreferences sp = getSharedPreferences("suno_alarm_native_prefs", MODE_PRIVATE);
        volKeyAction = sp.getString("vol_key_action", "snooze");

        renderFromIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        renderFromIntent(intent);
    }

    private void renderFromIntent(Intent intent) {
        extras = (intent != null && intent.getExtras() != null) ? new Bundle(intent.getExtras()) : new Bundle();
        dismissMode = extras.getString("dismissMode", "slide");
        snoozeMin = Math.max(1, extras.getInt("snoozeMin", 5));
        isTest = extras.getBoolean("isTest", false);
        shakeCount = 0;

        SharedPreferences sp = getSharedPreferences("suno_alarm_native_prefs", MODE_PRIVATE);
        boolean ceramic = "ceramic".equals(sp.getString("theme", "dark"));

        int cBg = Color.parseColor(ceramic ? "#F2EFE9" : "#0D0F12");
        int cCard = Color.parseColor(ceramic ? "#FFFFFF" : "#161A22");
        int cStroke = Color.parseColor(ceramic ? "#DDD7CC" : "#2A303D");
        int cPrimary = Color.parseColor(ceramic ? "#15181E" : "#F3F5F8");
        int cMuted = Color.parseColor(ceramic ? "#5C6370" : "#9CA3AF");
        int cAccent = Color.parseColor(ceramic ? "#EA580C" : "#FF6B2B");
        int cTime = Color.parseColor(ceramic ? "#111318" : "#FFB84D");
        int cSubBtn = Color.parseColor(ceramic ? "#E4DFD5" : "#222733");

        Window w = getWindow();
        w.setStatusBarColor(cBg);
        w.setNavigationBarColor(cBg);
        WindowInsetsControllerCompat ctrl = new WindowInsetsControllerCompat(w, w.getDecorView());
        ctrl.setAppearanceLightStatusBars(ceramic);
        ctrl.setAppearanceLightNavigationBars(ceramic);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(cBg);
        root.setPadding(dp(24), dp(48), dp(24), dp(36));

        // Pulsing status pill
        String mode = extras.getString("alarmMode", "normal");
        boolean usingVoice = extras.getBoolean("usingVoiceClip", false);
        String tagTxt = "ALARM RINGING";
        if (isTest) tagTxt = "TEST ALARM";
        else if ("silent".equals(mode)) tagTxt = "SILENT ALARM";
        else if ("vibrate".equals(mode)) tagTxt = "VIBRATE ONLY";
        else if (usingVoice) tagTxt = "MY VOICE ALARM";

        TextView pill = new TextView(this);
        pill.setText(tagTxt);
        pill.setTextColor(Color.WHITE);
        pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setLetterSpacing(0.14f);
        pill.setPadding(dp(18), dp(8), dp(18), dp(8));
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(cAccent);
        pillBg.setCornerRadius(dp(99));
        pill.setBackground(pillBg);
        root.addView(pill);

        if (pulseAnim != null) pulseAnim.cancel();
        pulseAnim = ObjectAnimator.ofPropertyValuesHolder(
            pill,
            PropertyValuesHolder.ofFloat("scaleX", 1.0f, 1.08f),
            PropertyValuesHolder.ofFloat("scaleY", 1.0f, 1.08f)
        );
        pulseAnim.setDuration(680);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.setRepeatMode(ValueAnimator.REVERSE);
        pulseAnim.start();

        // Time display
        int h24 = extras.getInt("hour24", 7);
        int min = extras.getInt("minute", 0);
        int h12 = h24 % 12 == 0 ? 12 : h24 % 12;
        String ampm = h24 >= 12 ? "PM" : "AM";

        TextView timeTv = new TextView(this);
        timeTv.setText(String.format(Locale.US, "%02d:%02d", h12, min));
        timeTv.setTextColor(cTime);
        timeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 72);
        timeTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        timeTv.setGravity(Gravity.CENTER);
        timeTv.setPadding(0, dp(20), 0, 0);
        root.addView(timeTv);

        String dateStr = new SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(new Date());
        TextView subTime = new TextView(this);
        subTime.setText(ampm + "  ·  " + dateStr);
        subTime.setTextColor(cMuted);
        subTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        subTime.setGravity(Gravity.CENTER);
        root.addView(subTime);

        String title = extras.getString("title", "SunoAlarm");
        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(cPrimary);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setPadding(0, dp(22), 0, 0);
        root.addView(titleTv);

        String msg = extras.getString("message", "");
        if (msg != null && !msg.trim().isEmpty()) {
            TextView msgTv = new TextView(this);
            msgTv.setText(msg.trim());
            msgTv.setTextColor(cPrimary);
            msgTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            msgTv.setGravity(Gravity.CENTER);
            msgTv.setLineSpacing(dp(3), 1.0f);
            msgTv.setPadding(dp(20), dp(18), dp(20), dp(18));
            GradientDrawable msgBg = new GradientDrawable();
            msgBg.setColor(cCard);
            msgBg.setCornerRadius(dp(20));
            msgBg.setStroke(dp(1), cStroke);
            msgTv.setBackground(msgBg);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            );
            mlp.topMargin = dp(20);
            root.addView(msgTv, mlp);
        }

        root.addView(new View(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Dismiss control by mode
        if ("math".equals(dismissMode)) {
            root.addView(buildMathDismiss(cCard, cStroke, cPrimary, cAccent));
        } else if ("shake".equals(dismissMode)) {
            root.addView(buildShakeDismiss(cCard, cStroke, cPrimary, cAccent));
        } else if ("tap".equals(dismissMode)) {
            Button stopBtn = makeBtn("STOP ALARM", cAccent, Color.WHITE);
            stopBtn.setOnClickListener(v -> dismissAlarm());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64));
            lp.bottomMargin = dp(14);
            root.addView(stopBtn, lp);
        } else {
            root.addView(buildSlideDismiss(cSubBtn, cAccent, cPrimary));
        }

        Button snoozeBtn = makeBtn("SNOOZE " + snoozeMin + " MIN", cSubBtn, cPrimary);
        snoozeBtn.setOnClickListener(v -> snoozeAlarm());
        root.addView(snoozeBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)));

        setContentView(root);
        setupShakeSensor();
    }

    private View buildSlideDismiss(int trackColor, int accent, int textColor) {
        FrameLayout track = new FrameLayout(this);
        GradientDrawable tbg = new GradientDrawable();
        tbg.setColor(trackColor);
        tbg.setCornerRadius(dp(99));
        track.setBackground(tbg);
        track.setPadding(dp(4), dp(4), dp(4), dp(4));

        TextView hint = new TextView(this);
        hint.setText("SLIDE TO STOP   >>>");
        hint.setTextColor(textColor);
        hint.setAlpha(0.75f);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hint.setTypeface(Typeface.DEFAULT_BOLD);
        hint.setLetterSpacing(0.1f);
        hint.setGravity(Gravity.CENTER);
        track.addView(hint, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        TextView thumb = new TextView(this);
        thumb.setText("STOP");
        thumb.setTextColor(Color.WHITE);
        thumb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        thumb.setTypeface(Typeface.DEFAULT_BOLD);
        thumb.setGravity(Gravity.CENTER);
        GradientDrawable kbg = new GradientDrawable();
        kbg.setColor(accent);
        kbg.setCornerRadius(dp(99));
        thumb.setBackground(kbg);
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(dp(64), dp(64));
        klp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        track.addView(thumb, klp);

        final float[] startRawX = {0f};
        thumb.setOnTouchListener((v, ev) -> {
            int max = Math.max(1, track.getWidth() - thumb.getWidth() - dp(8));
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                startRawX[0] = ev.getRawX() - thumb.getTranslationX();
                return true;
            } else if (ev.getAction() == MotionEvent.ACTION_MOVE) {
                float tx = Math.max(0f, Math.min(max, ev.getRawX() - startRawX[0]));
                thumb.setTranslationX(tx);
                hint.setAlpha(Math.max(0.05f, 0.75f * (1f - tx / max)));
                return true;
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                if (thumb.getTranslationX() >= max * 0.78f) {
                    dismissAlarm();
                } else {
                    thumb.animate().translationX(0f).setDuration(200).start();
                    hint.animate().alpha(0.75f).setDuration(200).start();
                }
                return true;
            }
            return false;
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(72));
        lp.bottomMargin = dp(14);
        track.setLayoutParams(lp);
        return track;
    }

    private View buildMathDismiss(int cardColor, int stroke, int textColor, int accent) {
        Random rng = new Random();
        int a = 6 + rng.nextInt(19);
        int b = 4 + rng.nextInt(16);
        int ans = a + b;
        List<Integer> opts = new ArrayList<>();
        opts.add(ans);
        while (opts.size() < 4) {
            int cand = ans + rng.nextInt(13) - 6;
            if (cand > 0 && !opts.contains(cand)) opts.add(cand);
        }
        Collections.shuffle(opts);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cardColor);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), stroke);
        box.setBackground(bg);

        TextView q = new TextView(this);
        q.setText("Solve to stop:  " + a + " + " + b + " = ?");
        q.setTextColor(textColor);
        q.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        q.setTypeface(Typeface.DEFAULT_BOLD);
        q.setGravity(Gravity.CENTER);
        q.setPadding(0, 0, 0, dp(12));
        box.addView(q);

        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2; c++) {
                int val = opts.get(r * 2 + c);
                Button btn = makeBtn(String.valueOf(val), accent, Color.WHITE);
                btn.setOnClickListener(v -> {
                    if (val == ans) {
                        dismissAlarm();
                    } else {
                        q.setText("Try again:  " + a + " + " + b + " = ?");
                        quickBuzz();
                    }
                });
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(52), 1f);
                blp.setMargins(c == 0 ? 0 : dp(6), r == 0 ? 0 : dp(8), c == 1 ? 0 : dp(6), 0);
                row.addView(btn, blp);
            }
            box.addView(row);
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        box.setLayoutParams(lp);
        return box;
    }

    private View buildShakeDismiss(int cardColor, int stroke, int textColor, int accent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(cardColor);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), stroke);
        box.setBackground(bg);

        shakeLabel = new TextView(this);
        shakeLabel.setText("Shake phone to stop  (0 / " + SHAKE_TARGET + ")");
        shakeLabel.setTextColor(textColor);
        shakeLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        shakeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        shakeLabel.setGravity(Gravity.CENTER);
        box.addView(shakeLabel);

        shakeBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        shakeBar.setMax(SHAKE_TARGET);
        shakeBar.setProgress(0);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(16));
        plp.topMargin = dp(12);
        box.addView(shakeBar, plp);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        box.setLayoutParams(lp);
        return box;
    }

    private void setupShakeSensor() {
        if (!"shake".equals(dismissMode)) return;
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (accelerometer != null) {
                sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
            }
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!"shake".equals(dismissMode)) return;
        float x = event.values[0], y = event.values[1], z = event.values[2];
        double g = Math.sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH;
        long now = System.currentTimeMillis();
        if (g > 2.05 && now - lastShakeMs > 360L) {
            lastShakeMs = now;
            shakeCount++;
            quickBuzz();
            if (shakeBar != null) shakeBar.setProgress(Math.min(SHAKE_TARGET, shakeCount));
            if (shakeLabel != null) shakeLabel.setText("Shake phone to stop  (" + shakeCount + " / " + SHAKE_TARGET + ")");
            if (shakeCount >= SHAKE_TARGET) dismissAlarm();
        }
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if ("snooze".equals(volKeyAction)) { snoozeAlarm(); return true; }
            if ("stop".equals(volKeyAction) && !"math".equals(dismissMode) && !"shake".equals(dismissMode)) {
                dismissAlarm(); return true;
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void quickBuzz() {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(45, 180));
                else v.vibrate(45);
            }
        } catch (Exception ignored) {}
    }

    private Button makeBtn(String text, int bgColor, int fgColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(true);
        b.setTextColor(fgColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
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
            snoozeIntent.putExtras(extras);
            startService(snoozeIntent);
        } catch (Exception ignored) {}
        if (isTest) {
            Toast.makeText(this, "Test snooze ok (" + snoozeMin + " min)", Toast.LENGTH_SHORT).show();
        }
        finishAndRemoveTask();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sensorManager != null && accelerometer != null && "shake".equals(dismissMode)) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onPause() {
        if (sensorManager != null) sensorManager.unregisterListener(this);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (pulseAnim != null) pulseAnim.cancel();
        if (sensorManager != null) sensorManager.unregisterListener(this);
        if (activeInstance == this) activeInstance = null;
        super.onDestroy();
    }
}
`);

// 3. Patch AndroidManifest.xml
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
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
                <action android:name="android.intent.action.TIME_SET" />
                <action android:name="android.intent.action.TIMEZONE_CHANGED" />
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

// 4. Patch dark native splash screen (zero white flash on startup)
const resDir = path.join('android', 'app', 'src', 'main', 'res');
for (const entry of fs.readdirSync(resDir)) {
  if (entry.startsWith('drawable')) {
    const dPath = path.join(resDir, entry);
    if (fs.statSync(dPath).isDirectory()) {
      for (const f of fs.readdirSync(dPath)) {
        if (f.startsWith('splash')) fs.unlinkSync(path.join(dPath, f));
      }
    }
  }
}
fs.mkdirSync(path.join(resDir, 'values'), { recursive: true });
fs.writeFileSync(
  path.join(resDir, 'values', 'suno_colors.xml'),
  '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="suno_splash_bg">#0D0F12</color>\n</resources>\n'
);
fs.mkdirSync(path.join(resDir, 'drawable'), { recursive: true });
fs.writeFileSync(
  path.join(resDir, 'drawable', 'splash.xml'),
  '<?xml version="1.0" encoding="utf-8"?>\n<layer-list xmlns:android="http://schemas.android.com/apk/res/android">\n    <item android:drawable="@color/suno_splash_bg"/>\n</layer-list>\n'
);
fs.mkdirSync(path.join(resDir, 'drawable-v23'), { recursive: true });
fs.writeFileSync(
  path.join(resDir, 'drawable-v23', 'splash.xml'),
  '<?xml version="1.0" encoding="utf-8"?>\n<layer-list xmlns:android="http://schemas.android.com/apk/res/android">\n    <item android:drawable="@color/suno_splash_bg"/>\n    <item android:drawable="@mipmap/ic_launcher" android:width="108dp" android:height="108dp" android:gravity="center"/>\n</layer-list>\n'
);
const stylesPath = path.join(resDir, 'values', 'styles.xml');
if (fs.existsSync(stylesPath)) {
  let styles = fs.readFileSync(stylesPath, 'utf8');
  if (!styles.includes('suno_splash_bg')) {
    styles = styles.replace(
      /(<style name="AppTheme\.NoActionBar"[^>]*>)/,
      '$1\n        <item name="android:windowBackground">@color/suno_splash_bg</item>'
    );
    fs.writeFileSync(stylesPath, styles);
  }
}

// 5. Bump versionCode / versionName and enforce UTF-8 in app/build.gradle
const gradlePath = path.join('android', 'app', 'build.gradle');
if (fs.existsSync(gradlePath)) {
  let gradle = fs.readFileSync(gradlePath, 'utf8');
  gradle = gradle.replace(/versionCode\s+\d+/, 'versionCode 2');
  gradle = gradle.replace(/versionName\s+"[^"]*"/, 'versionName "2.0.0"');
  if (!gradle.includes("options.encoding = 'UTF-8'")) {
    gradle += "\ntasks.withType(JavaCompile).configureEach { options.encoding = 'UTF-8' }\n";
  }
  fs.writeFileSync(gradlePath, gradle);
}

console.log('SunoAlarm v2.0 native engine setup complete for', pkg);
