package com.example;

import android.content.Context;
import android.content.Intent;
import android.media.MediaRecorder;
import android.net.Uri;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public final class IPDialCallRecorder {

    private static MediaRecorder recorder;
    private static File currentFile;
    private static boolean isRecording = false;

    // Lock-free / conflict-free dual-channel SIP PCM -> WAV recording
    private static boolean sipSessionActive = false;
    private static FileOutputStream wavOut;
    private static long wavDataBytes = 0L;
    private static final ArrayDeque<byte[]> rxPcmQueue = new ArrayDeque<>();

    public static boolean isEnabled(Context c) {
        return IPDialFeatureStore.isAutoRecord(c);
    }

    public static synchronized boolean isRecordingActive() {
        return isRecording || sipSessionActive;
    }

    public static synchronized File startSipPcmSession(Context c, String callerLabel) throws Exception {
        stop(c);

        File dir = new File(c.getExternalFilesDir(null), "SIPRecordings");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new Exception("Unable to create recording directory");
        }

        String safe = callerLabel == null ? "Unknown" : callerLabel.trim();
        safe = safe.replaceAll("[^a-zA-Z0-9+_-]", "_");
        if (safe.isEmpty()) safe = "Unknown";

        currentFile = new File(dir, "REC_" + safe + "_" + System.currentTimeMillis() + ".wav");
        wavOut = new FileOutputStream(currentFile);
        wavOut.write(new byte[44]); // Placeholder WAV header updated in stop()
        wavDataBytes = 0L;
        rxPcmQueue.clear();
        sipSessionActive = true;
        isRecording = true;

        return currentFile;
    }

    public static synchronized void feedSipRxPcm(byte[] pcm, int len) {
        if (!sipSessionActive || pcm == null || len <= 0) return;
        byte[] copy = new byte[len];
        System.arraycopy(pcm, 0, copy, 0, len);
        if (rxPcmQueue.size() > 32) {
            rxPcmQueue.pollFirst();
        }
        rxPcmQueue.offerLast(copy);
    }

    public static synchronized void feedSipTxPcm(byte[] txPcm, int len) {
        if (!sipSessionActive || wavOut == null || txPcm == null || len <= 0) return;
        try {
            byte[] rx = rxPcmQueue.pollFirst();
            byte[] mixed = new byte[len];
            int samples = len / 2;
            for (int i = 0; i < samples; i++) {
                int lo = txPcm[i * 2] & 0xff;
                int hi = txPcm[i * 2 + 1];
                int txSample = (short) ((hi << 8) | lo);

                int rxSample = 0;
                if (rx != null && (i * 2 + 1) < rx.length) {
                    int rlo = rx[i * 2] & 0xff;
                    int rhi = rx[i * 2 + 1];
                    rxSample = (short) ((rhi << 8) | rlo);
                }

                int sum = txSample + rxSample;
                if (sum > 32767) sum = 32767;
                else if (sum < -32768) sum = -32768;

                mixed[i * 2] = (byte) (sum & 0xff);
                mixed[i * 2 + 1] = (byte) ((sum >> 8) & 0xff);
            }
            wavOut.write(mixed, 0, samples * 2);
            wavDataBytes += (samples * 2L);
        } catch (Exception ignored) {}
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
        try {
            recorder.setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION);
        } catch (Exception e) {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        }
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
        if (sipSessionActive) {
            try {
                if (wavOut != null) {
                    wavOut.flush();
                    wavOut.close();
                }
            } catch (Exception ignored) {}
            wavOut = null;
            if (finished != null && finished.exists()) {
                if (wavDataBytes > 0L) {
                    writeWavHeader(finished, 8000, 1, 16, wavDataBytes);
                } else {
                    try { finished.delete(); } catch (Exception ignored) {}
                    finished = null;
                }
            }
            sipSessionActive = false;
            wavDataBytes = 0L;
            rxPcmQueue.clear();
        }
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

    private static void writeWavHeader(File wavFile, int sampleRate, int channels, int bitsPerSample, long dataLen) {
        try (RandomAccessFile raf = new RandomAccessFile(wavFile, "rw")) {
            long byteRate = (long) sampleRate * channels * bitsPerSample / 8L;
            long totalDataLen = dataLen + 36L;
            byte[] header = new byte[44];
            header[0] = 'R'; header[1] = 'I'; header[2] = 'F'; header[3] = 'F';
            header[4] = (byte) (totalDataLen & 0xff);
            header[5] = (byte) ((totalDataLen >> 8) & 0xff);
            header[6] = (byte) ((totalDataLen >> 16) & 0xff);
            header[7] = (byte) ((totalDataLen >> 24) & 0xff);
            header[8] = 'W'; header[9] = 'A'; header[10] = 'V'; header[11] = 'E';
            header[12] = 'f'; header[13] = 'm'; header[14] = 't'; header[15] = ' ';
            header[16] = 16; header[17] = 0; header[18] = 0; header[19] = 0;
            header[20] = 1; header[21] = 0;
            header[22] = (byte) channels; header[23] = 0;
            header[24] = (byte) (sampleRate & 0xff);
            header[25] = (byte) ((sampleRate >> 8) & 0xff);
            header[26] = (byte) ((sampleRate >> 16) & 0xff);
            header[27] = (byte) ((sampleRate >> 24) & 0xff);
            header[28] = (byte) (byteRate & 0xff);
            header[29] = (byte) ((byteRate >> 8) & 0xff);
            header[30] = (byte) ((byteRate >> 16) & 0xff);
            header[31] = (byte) ((byteRate >> 24) & 0xff);
            header[32] = (byte) (channels * bitsPerSample / 8); header[33] = 0;
            header[34] = (byte) bitsPerSample; header[35] = 0;
            header[36] = 'd'; header[37] = 'a'; header[38] = 't'; header[39] = 'a';
            header[40] = (byte) (dataLen & 0xff);
            header[41] = (byte) ((dataLen >> 8) & 0xff);
            header[42] = (byte) ((dataLen >> 16) & 0xff);
            header[43] = (byte) ((dataLen >> 24) & 0xff);
            raf.seek(0);
            raf.write(header);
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
                    String lower = f.getName().toLowerCase();
                    if (f.isFile() && (lower.endsWith(".m4a") || lower.endsWith(".wav"))) {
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
        String name = file.getName().toLowerCase();
        share.setType(name.endsWith(".wav") ? "audio/wav" : "audio/mp4");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(share, "Export Call Recording");
    }

    private IPDialCallRecorder() {}
}
