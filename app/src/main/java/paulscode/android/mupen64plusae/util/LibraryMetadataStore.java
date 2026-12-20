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

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import paulscode.android.mupen64plusae.R;

/**
 * Cross-process-safe persistent JSON metadata store for ROM favorites and cumulative playtime.
 * Stored in {@code filesDir/haoke_library_meta.json} and written atomically via temp file + rename
 * so both the main process (GalleryActivity) and {@code :EmulationProcess} (GameActivity) stay in sync.
 */
public final class LibraryMetadataStore {

    private static final String TAG = "LibraryMetadataStore";
    public static final String FILE_NAME = "haoke_library_meta.json";
    private static final Object LOCK = new Object();

    public static final class Entry {
        public boolean favorite;
        public long playSeconds;
        public long lastPlayedEpochSec;

        public Entry() {
        }

        public Entry(boolean favorite, long playSeconds, long lastPlayedEpochSec) {
            this.favorite = favorite;
            this.playSeconds = Math.max(0L, playSeconds);
            this.lastPlayedEpochSec = Math.max(0L, lastPlayedEpochSec);
        }
    }

    private LibraryMetadataStore() {
    }

    public static File getMetaFile(Context context) {
        return new File(context.getApplicationContext().getFilesDir(), FILE_NAME);
    }

    public static Map<String, Entry> loadAll(Context context) {
        synchronized (LOCK) {
            return readLocked(getMetaFile(context));
        }
    }

    public static Entry getEntry(Context context, String md5) {
        if (TextUtils.isEmpty(md5)) {
            return new Entry();
        }
        synchronized (LOCK) {
            Map<String, Entry> map = readLocked(getMetaFile(context));
            Entry entry = map.get(md5);
            return entry != null ? entry : new Entry();
        }
    }

    public static boolean isFavorite(Context context, String md5) {
        return getEntry(context, md5).favorite;
    }

    public static boolean toggleFavorite(Context context, String md5) {
        if (TextUtils.isEmpty(md5)) {
            return false;
        }
        synchronized (LOCK) {
            File file = getMetaFile(context);
            Map<String, Entry> map = readLocked(file);
            Entry entry = map.get(md5);
            if (entry == null) {
                entry = new Entry();
                map.put(md5, entry);
            }
            entry.favorite = !entry.favorite;
            writeLocked(file, map);
            return entry.favorite;
        }
    }

    public static void addPlayTime(Context context, String md5, long deltaSeconds) {
        if (context == null || TextUtils.isEmpty(md5) || deltaSeconds <= 0L) {
            return;
        }
        synchronized (LOCK) {
            File file = getMetaFile(context);
            Map<String, Entry> map = readLocked(file);
            Entry entry = map.get(md5);
            if (entry == null) {
                entry = new Entry();
                map.put(md5, entry);
            }
            entry.playSeconds += deltaSeconds;
            entry.lastPlayedEpochSec = System.currentTimeMillis() / 1000L;
            writeLocked(file, map);
        }
    }

    public static String formatPlayTime(Context context, long totalSeconds) {
        if (context == null || totalSeconds <= 0L) {
            return "";
        }
        if (totalSeconds < 60L) {
            return context.getString(R.string.playtime_lessThanMinute);
        }
        long totalMinutes = totalSeconds / 60L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours > 0L) {
            return context.getString(R.string.playtime_hoursMinutes, hours, minutes);
        }
        return context.getString(R.string.playtime_minutesOnly, minutes);
    }

    private static Map<String, Entry> readLocked(File file) {
        Map<String, Entry> result = new HashMap<>();
        if (file == null || !file.exists() || !file.isFile()) {
            return result;
        }
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            String jsonStr = bos.toString(StandardCharsets.UTF_8.name());
            if (TextUtils.isEmpty(jsonStr)) {
                return result;
            }
            JSONObject root = new JSONObject(jsonStr);
            Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String md5 = keys.next();
                JSONObject obj = root.optJSONObject(md5);
                if (obj != null) {
                    result.put(md5, new Entry(
                            obj.optBoolean("favorite", false),
                            obj.optLong("playSeconds", 0L),
                            obj.optLong("lastPlayedEpochSec", 0L)
                    ));
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to read library metadata: " + e.getMessage());
        }
        return result;
    }

    private static void writeLocked(File file, Map<String, Entry> map) {
        if (file == null) {
            return;
        }
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        File tmp = new File(file.getAbsolutePath() + ".tmp");
        try {
            JSONObject root = new JSONObject();
            for (Map.Entry<String, Entry> pair : map.entrySet()) {
                Entry e = pair.getValue();
                if (!e.favorite && e.playSeconds <= 0L && e.lastPlayedEpochSec <= 0L) {
                    continue;
                }
                JSONObject obj = new JSONObject();
                obj.put("favorite", e.favorite);
                obj.put("playSeconds", e.playSeconds);
                obj.put("lastPlayedEpochSec", e.lastPlayedEpochSec);
                root.put(pair.getKey(), obj);
            }
            byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(bytes);
                fos.getFD().sync();
            }
            if (!tmp.renameTo(file)) {
                // Fallback copy if rename failed across mount boundaries
                try (FileOutputStream fos = new FileOutputStream(file)) {
                    fos.write(bytes);
                }
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to write library metadata: " + e.getMessage());
            if (tmp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
            }
        }
    }
}
