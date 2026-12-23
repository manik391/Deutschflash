package com.manik.deutschflash;

import android.Manifest;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.util.Base64;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.FileProvider;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@CapacitorPlugin(name = "NativeBridge")
public class NativeBridge extends Plugin {
    private TextToSpeech tts;
    private boolean ready = false;
    private int seq = 0;
    private final ConcurrentHashMap<String, PluginCall> calls = new ConcurrentHashMap<>();
    private final List<PluginCall> waiting = new ArrayList<>();

    @Override
    public void load() {
        tts = new TextToSpeech(getContext(), status -> {
            ready = status == TextToSpeech.SUCCESS;
            if (ready) {
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) {}
                    @Override public void onDone(String id) { finish(id, null); }
                    @Override public void onError(String id) { finish(id, "synthesis failed"); }
                    @Override public void onStop(String id, boolean interrupted) { finish(id, null); }
                });
            }
            synchronized (waiting) {
                for (PluginCall c : waiting) doSpeak(c);
                waiting.clear();
            }
        });
        Reminders.scheduleAll(getContext());
    }

    private void finish(String id, String error) {
        PluginCall c = calls.remove(id);
        if (c == null) return;
        if (error == null) c.resolve(); else c.reject(error);
    }

    @PluginMethod
    public void speak(PluginCall call) {
        synchronized (waiting) {
            if (!ready) { waiting.add(call); return; }
        }
        doSpeak(call);
    }

    private void doSpeak(PluginCall call) {
        if (!ready) { call.reject("TTS unavailable"); return; }
        String text = call.getString("text", "");
        String lang = call.getString("lang", "de-DE");
        if (lang == null || lang.isEmpty()) lang = "de-DE";
        Locale loc = Locale.forLanguageTag(lang);
        int r = tts.setLanguage(loc);
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            call.reject("language not available");
            return;
        }
        pickMaleVoice(loc);
        tts.setSpeechRate(call.getFloat("rate", 1f));
        tts.setPitch(call.getFloat("pitch", 1f));
        String id = "u" + (++seq);
        calls.put(id, call);
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, new Bundle(), id) != TextToSpeech.SUCCESS) finish(id, "synthesis failed");
    }

    // only switches voice when the engine clearly labels one as male
    private void pickMaleVoice(Locale loc) {
        try {
            for (Voice v : tts.getVoices()) {
                String n = v.getName().toLowerCase(Locale.ROOT);
                if (v.getLocale().getLanguage().equals(loc.getLanguage()) && !v.isNetworkConnectionRequired()
                        && n.contains("male") && !n.contains("female")) {
                    tts.setVoice(v);
                    return;
                }
            }
        } catch (Exception ignored) {}
    }

    @PluginMethod
    public void stopSpeak(PluginCall call) {
        if (tts != null) tts.stop();
        for (String id : new ArrayList<>(calls.keySet())) finish(id, null);
        call.resolve();
    }

    @PluginMethod
    public void print(PluginCall call) {
        String name = call.getString("name", "DeutschFlash");
        getActivity().runOnUiThread(() -> {
            try {
                PrintManager pm = (PrintManager) getActivity().getSystemService(Context.PRINT_SERVICE);
                pm.print(name, getBridge().getWebView().createPrintDocumentAdapter(name), new PrintAttributes.Builder().build());
                call.resolve();
            } catch (Exception e) { call.reject(e.getMessage()); }
        });
    }

    private static String safe(String name) { return name.replaceAll("[\\\\/:*?\"<>|]", "_"); }

    @PluginMethod
    public void saveFile(PluginCall call) {
        try {
            String name = safe(call.getString("name", "DeutschFlash-file"));
            String mime = call.getString("mime", "application/octet-stream");
            byte[] data = Base64.decode(call.getString("data", ""), Base64.DEFAULT);
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                Uri uri = getContext().getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                try (OutputStream os = getContext().getContentResolver().openOutputStream(uri)) { os.write(data); }
            } else {
                File f = new File(getContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name);
                try (OutputStream os = new FileOutputStream(f)) { os.write(data); }
            }
            call.resolve();
        } catch (Exception e) { call.reject(e.getMessage()); }
    }

    @PluginMethod
    public void shareFile(PluginCall call) {
        try {
            String name = safe(call.getString("name", "DeutschFlash-file"));
            File f = new File(getContext().getCacheDir(), name);
            try (OutputStream os = new FileOutputStream(f)) { os.write(Base64.decode(call.getString("data", ""), Base64.DEFAULT)); }
            Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(call.getString("mime", "application/octet-stream"));
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            getActivity().startActivity(Intent.createChooser(i, call.getString("title", "DeutschFlash")));
            call.resolve();
        } catch (Exception e) { call.reject(e.getMessage()); }
    }

    @PluginMethod
    public void notifStatus(PluginCall call) {
        JSObject o = new JSObject();
        o.put("enabled", NotificationManagerCompat.from(getContext()).areNotificationsEnabled());
        call.resolve(o);
    }

    @PluginMethod
    public void requestNotifPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33) {
            ActivityCompat.requestPermissions(getActivity(), new String[]{Manifest.permission.POST_NOTIFICATIONS}, 71);
        }
        call.resolve();
    }

    @PluginMethod
    public void testNotification(PluginCall call) {
        if (Reminders.show(getContext(), 1, "আজকের German practice বাকি! ⚡")) call.resolve(); else call.reject("notifications off");
    }

    @PluginMethod
    public void scheduleReminder(PluginCall call) {
        Reminders.prefs(getContext()).edit()
                .putInt("rem_h", call.getInt("hour", 8)).putInt("rem_m", call.getInt("minute", 0))
                .putInt("rem_mask", call.getInt("mask", 0)).apply();
        Reminders.scheduleAll(getContext());
        call.resolve();
    }

    @PluginMethod
    public void scheduleStreak(PluginCall call) {
        Reminders.prefs(getContext()).edit()
                .putBoolean("str_on", call.getBoolean("on", true))
                .putInt("str_h", call.getInt("hour", 21)).putInt("str_m", call.getInt("minute", 0)).apply();
        Reminders.scheduleAll(getContext());
        call.resolve();
    }

    @PluginMethod
    public void syncState(PluginCall call) {
        Reminders.prefs(getContext()).edit()
                .putString("last", call.getString("last", "")).putInt("streak", call.getInt("streak", 0)).apply();
        call.resolve();
    }

    @Override
    protected void handleOnDestroy() {
        if (tts != null) tts.shutdown();
    }
}
