package com.example;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.MediaRecorder;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import androidx.core.content.FileProvider;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public final class IPDialCallRecorder {

    private static final String RECORDING_CHANNEL_ID = "call_recording_disclosure";
    private static final int RECORDING_NOTIFICATION_ID = 4202;

    private static MediaRecorder recorder;
    private static File currentFile;
    private static boolean isRecording = false;

    public static boolean isEnabled(Context c) {
        return IPDialFeatureStore.isAutoRecord(c);
    }

    public static synchronized boolean isRecordingActive() {
        return isRecording;
    }

    public static synchronized File startRecording(Context c, String callerLabel) throws Exception {
        stop(c);

        if (IPDialFeatureStore.isRecordingToneEnabled(c)) {
            playStartDisclosureTone();
        }

        File dir = new File(c.getExternalFilesDir(null), "SIPRecordings");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new Exception("Unable to create recording directory");
        }

        String safe = callerLabel == null ? "Unknown" : callerLabel.trim();
        safe = safe.replaceAll("[^a-zA-Z0-9+_-]", "_");
        if (safe.isEmpty()) safe = "Unknown";

        currentFile = new File(dir, "REC_" + safe + "_" + System.currentTimeMillis() + ".m4a");

        recorder = new MediaRecorder();
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        recorder.setAudioEncodingBitRate(128000);
        recorder.setAudioSamplingRate(44100);
        recorder.setOutputFile(currentFile.getAbsolutePath());
        recorder.prepare();
        recorder.start();
        isRecording = true;

        showDisclosureNotification(c, callerLabel);
        return currentFile;
    }

    public static synchronized File startMicrophoneFallback(Context c, String callerLabel) throws Exception {
        return startRecording(c, callerLabel);
    }

    public static synchronized File stop(Context c) {
        File finished = currentFile;
        try {
            if (recorder != null) {
                try { recorder.stop(); } catch (Exception ignored) {}
                try { recorder.reset(); } catch (Exception ignored) {}
                try { recorder.release(); } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        recorder = null;
        currentFile = null;
        isRecording = false;
        if (c != null) {
            cancelDisclosureNotification(c);
        }
        return finished;
    }

    public static synchronized void stop() {
        stop(null);
    }

    private static void playStartDisclosureTone() {
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70);
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 220);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override public void run() {
                    try { tg.release(); } catch (Exception ignored) {}
                }
            }, 300);
        } catch (Exception ignored) {}
    }

    private static void showDisclosureNotification(Context c, String callerLabel) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                    c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        RECORDING_CHANNEL_ID,
                        "Call Recording Active",
                        NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("Visible disclosure while call audio is being recorded");
                nm.createNotificationChannel(ch);
            }

            Intent open = new Intent(c, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(c, 4202, open, flags);

            Notification.Builder b = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    ? new Notification.Builder(c, RECORDING_CHANNEL_ID)
                    : new Notification.Builder(c);

            String label = (callerLabel == null || callerLabel.trim().isEmpty()) ? "Active Call" : callerLabel;
            b.setSmallIcon(android.R.drawable.presence_audio_online)
                    .setContentTitle("Recording Call Audio")
                    .setContentText("Recording active for " + label + " (saved locally)")
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setContentIntent(pi);

            nm.notify(RECORDING_NOTIFICATION_ID, b.build());
        } catch (Exception ignored) {}
    }

    public static void cancelDisclosureNotification(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(RECORDING_NOTIFICATION_ID);
        } catch (Exception ignored) {}
    }

    public static synchronized ArrayList<File> list(Context c) {
        ArrayList<File> out = new ArrayList<>();
        String[] dirs = {"SIPRecordings", "SIP_Recordings"};
        for (String dName : dirs) {
            File dir = new File(c.getExternalFilesDir(null), dName);
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f.isFile() && f.getName().toLowerCase().endsWith(".m4a")) {
                        out.add(f);
                    }
                }
            }
        }
        Collections.sort(out, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        return out;
    }

    public static boolean delete(File file) {
        try {
            return file != null && file.exists() && file.delete();
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent createExportShareIntent(Context c, File file) {
        Uri uri = FileProvider.getUriForFile(c, c.getPackageName() + ".fileprovider", file);
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("audio/mp4");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(share, "Export Call Recording");
    }

    private IPDialCallRecorder() {}
}
