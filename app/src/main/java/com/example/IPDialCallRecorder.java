package com.example;

import android.content.Context;
import android.content.Intent;
import android.media.MediaRecorder;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public final class IPDialCallRecorder {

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
        return finished;
    }

    public static synchronized void stop() {
        stop(null);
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
