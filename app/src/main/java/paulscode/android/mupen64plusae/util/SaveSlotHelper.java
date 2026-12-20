/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 *
 * Copyright (C) 2013 Paul Lamb
 *
 * This file is part of Mupen64PlusAE.
 *
 * Mupen64PlusAE is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 */
package paulscode.android.mupen64plusae.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.HandlerThread;
import android.text.TextUtils;
import android.util.Log;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.SurfaceView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import paulscode.android.mupen64plusae.jni.CoreService;
import paulscode.android.mupen64plusae.persistent.GamePrefs;

/**
 * Helper for managing save-slot thumbnails (via non-blocking PixelCopy), slot metadata/notes,
 * and auto-save history discovery.
 */
public final class SaveSlotHelper {

    private static final String TAG = "SaveSlotHelper";
    private static final int THUMB_MAX_WIDTH = 280;
    private static final int THUMB_MAX_HEIGHT = 210;
    private static final Object NOTES_LOCK = new Object();

    private static HandlerThread sCopyThread;
    private static Handler sCopyHandler;

    private SaveSlotHelper() {
    }

    private static synchronized Handler getCopyHandler() {
        if (sCopyThread == null || !sCopyThread.isAlive()) {
            sCopyThread = new HandlerThread("SaveSlotThumbCopy");
            sCopyThread.setDaemon(true);
            sCopyThread.start();
            sCopyHandler = new Handler(sCopyThread.getLooper());
        }
        return sCopyHandler;
    }

    public static File getSlotThumbnailFile(GamePrefs gamePrefs, String romMd5, int slot) {
        if (gamePrefs == null || TextUtils.isEmpty(romMd5)) {
            return null;
        }
        String safeMd5 = romMd5.replaceAll("[^a-zA-Z0-9_-]", "_");
        return new File(gamePrefs.getSlotSaveDir(), safeMd5 + "_slot_" + slot + ".thumb.jpg");
    }

    public static File getAutoSaveThumbnailFile(File autoSaveFile) {
        if (autoSaveFile == null) {
            return null;
        }
        return new File(autoSaveFile.getAbsolutePath() + ".thumb.jpg");
    }

    public static File findSlotStateFile(GamePrefs gamePrefs, String romGoodName, boolean flatMode, int slot) {
        if (gamePrefs == null) {
            return null;
        }
        File dir = new File(gamePrefs.getSlotSaveDir());
        if (!dir.exists() || !dir.isDirectory()) {
            return null;
        }
        String suffix = ".st" + slot;
        if (!TextUtils.isEmpty(romGoodName)) {
            File exact = new File(dir, romGoodName + suffix);
            if (exact.exists() && exact.isFile()) {
                return exact;
            }
        }
        if (!flatMode) {
            File[] files = dir.listFiles();
            if (files != null) {
                for (File f : files) {
                    if (f != null && f.isFile()) {
                        String name = f.getName();
                        if (name.endsWith(suffix) || name.endsWith(".pj" + slot) || name.endsWith(".pj" + slot + ".zip")) {
                            return f;
                        }
                    }
                }
            }
        }
        return null;
    }

    public static List<File> listAutoSavesNewestFirst(GamePrefs gamePrefs) {
        List<File> result = new ArrayList<>();
        if (gamePrefs == null) {
            return result;
        }
        File dir = new File(gamePrefs.getAutoSaveDir());
        if (!dir.exists() || !dir.isDirectory()) {
            return result;
        }
        File[] files = dir.listFiles();
        if (files == null) {
            return result;
        }
        for (File f : files) {
            if (f == null || !f.isFile()) {
                continue;
            }
            String name = f.getName();
            if (!name.endsWith(".sav")) {
                continue;
            }
            if (name.contains(".v2.")) {
                File complete = new File(f.getPath() + "." + CoreService.COMPLETE_EXTENSION);
                if (!complete.exists()) {
                    continue;
                }
            }
            result.add(f);
        }
        Collections.sort(result, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return result;
    }

    /**
     * Captures a downscaled JPEG thumbnail from a live SurfaceView using PixelCopy off the UI thread.
     */
    public static void captureSurfaceThumbnail(SurfaceView surfaceView, File destFile) {
        if (surfaceView == null || destFile == null) {
            return;
        }
        try {
            Surface surface = surfaceView.getHolder() != null ? surfaceView.getHolder().getSurface() : null;
            int vw = surfaceView.getWidth();
            int vh = surfaceView.getHeight();
            if (surface == null || !surface.isValid() || vw <= 0 || vh <= 0) {
                return;
            }

            float scale = Math.min(1.0f, Math.min((float) THUMB_MAX_WIDTH / vw, (float) THUMB_MAX_HEIGHT / vh));
            int tw = Math.max(64, Math.round(vw * scale));
            int th = Math.max(48, Math.round(vh * scale));

            Bitmap bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
            Handler handler = getCopyHandler();
            PixelCopy.request(surfaceView, bmp, copyResult -> {
                try {
                    if (copyResult == PixelCopy.SUCCESS) {
                        File parent = destFile.getParentFile();
                        if (parent != null && !parent.exists()) {
                            //noinspection ResultOfMethodCallIgnored
                            parent.mkdirs();
                        }
                        File tmp = new File(destFile.getAbsolutePath() + ".tmp");
                        try (FileOutputStream fos = new FileOutputStream(tmp)) {
                            bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos);
                            fos.flush();
                        }
                        if (!tmp.renameTo(destFile)) {
                            //noinspection ResultOfMethodCallIgnored
                            tmp.delete();
                        }
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Failed saving slot thumbnail: " + e.getMessage());
                } finally {
                    bmp.recycle();
                }
            }, handler);
        } catch (Throwable t) {
            Log.w(TAG, "PixelCopy thumbnail skipped: " + t.getMessage());
        }
    }

    public static Bitmap decodeSampledThumbnail(File file, int reqWidth, int reqHeight) {
        if (file == null || !file.exists() || !file.isFile()) {
            return null;
        }
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
            int sample = 1;
            if (opts.outHeight > reqHeight || opts.outWidth > reqWidth) {
                int halfH = opts.outHeight / 2;
                int halfW = opts.outWidth / 2;
                while ((halfH / sample) >= reqHeight && (halfW / sample) >= reqWidth) {
                    sample *= 2;
                }
            }
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = Math.max(1, sample);
            return BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Throwable t) {
            return null;
        }
    }

    private static File getNotesFile(GamePrefs gamePrefs, String romMd5) {
        String safeMd5 = romMd5.replaceAll("[^a-zA-Z0-9_-]", "_");
        return new File(gamePrefs.getSlotSaveDir(), safeMd5 + "_slot_notes.json");
    }

    public static Map<Integer, String> loadSlotNotes(GamePrefs gamePrefs, String romMd5) {
        Map<Integer, String> notes = new HashMap<>();
        if (gamePrefs == null || TextUtils.isEmpty(romMd5)) {
            return notes;
        }
        synchronized (NOTES_LOCK) {
            File file = getNotesFile(gamePrefs, romMd5);
            if (!file.exists() || !file.isFile()) {
                return notes;
            }
            try (FileInputStream fis = new FileInputStream(file);
                 ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[2048];
                int n;
                while ((n = fis.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                }
                JSONObject obj = new JSONObject(bos.toString(StandardCharsets.UTF_8.name()));
                Iterator<String> keys = obj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    try {
                        int slot = Integer.parseInt(k);
                        String note = obj.optString(k, "");
                        if (!TextUtils.isEmpty(note)) {
                            notes.put(slot, note);
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed to read slot notes: " + e.getMessage());
            }
        }
        return notes;
    }

    public static void saveSlotNote(GamePrefs gamePrefs, String romMd5, int slot, String note) {
        if (gamePrefs == null || TextUtils.isEmpty(romMd5)) {
            return;
        }
        synchronized (NOTES_LOCK) {
            Map<Integer, String> notes = loadSlotNotes(gamePrefs, romMd5);
            if (TextUtils.isEmpty(note)) {
                notes.remove(slot);
            } else {
                notes.put(slot, note.trim());
            }
            File file = getNotesFile(gamePrefs, romMd5);
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                //noinspection ResultOfMethodCallIgnored
                parent.mkdirs();
            }
            try {
                JSONObject obj = new JSONObject();
                for (Map.Entry<Integer, String> entry : notes.entrySet()) {
                    obj.put(String.valueOf(entry.getKey()), entry.getValue());
                }
                File tmp = new File(file.getAbsolutePath() + ".tmp");
                try (FileOutputStream fos = new FileOutputStream(tmp)) {
                    fos.write(obj.toString().getBytes(StandardCharsets.UTF_8));
                }
                if (!tmp.renameTo(file)) {
                    //noinspection ResultOfMethodCallIgnored
                    tmp.delete();
                }
            } catch (Exception e) {
                Log.w(TAG, "Failed to write slot notes: " + e.getMessage());
            }
        }
    }

    public static String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0));
    }
}
