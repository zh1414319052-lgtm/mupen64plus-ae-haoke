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
import android.content.SharedPreferences;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import paulscode.android.mupen64plusae.persistent.AppData;
import paulscode.android.mupen64plusae.persistent.GlobalPrefs;

/**
 * Exports and restores a complete single-ZIP backup containing saves (GameData), profiles/cheats
 * (Profiles), favorites/playtime metadata, and sanitized non-secret user preferences.
 */
public final class FullBackupManager {

    private static final String TAG = "FullBackupManager";
    private static final int BACKUP_SCHEMA_VERSION = 1;
    private static final int BUFFER_SIZE = 16384;

    // Never export credentials, tokens, or machine-specific SAF tree URIs
    private static final Set<String> EXCLUDED_PREF_KEYS = new HashSet<>(Arrays.asList(
            "retroAchievementsPassword",
            "retroAchievementsToken",
            "retroAchievementsUsername",
            "retroAchievementsHostOverride",
            "gameDataStoragePath",
            "gameDataStorageType",
            "japanIdlPath64dd",
            "pathLastRomDir"
    ));

    public static final class BackupResult {
        public final boolean success;
        public final int fileCount;
        public final int skippedCount;
        public final String errorMessage;

        public BackupResult(boolean success, int fileCount, int skippedCount, String errorMessage) {
            this.success = success;
            this.fileCount = fileCount;
            this.skippedCount = skippedCount;
            this.errorMessage = errorMessage;
        }
    }

    private FullBackupManager() {
    }

    public static BackupResult exportFullBackup(Context context, Uri destUri, AppData appData, GlobalPrefs globalPrefs) {
        if (context == null || destUri == null || appData == null || globalPrefs == null) {
            return new BackupResult(false, 0, 0, "Invalid arguments");
        }
        int[] counter = new int[] { 0 };
        try (OutputStream rawOut = context.getContentResolver().openOutputStream(destUri);
             ZipOutputStream zos = rawOut != null ? new ZipOutputStream(new BufferedOutputStream(rawOut, BUFFER_SIZE)) : null) {
            if (zos == null) {
                return new BackupResult(false, 0, 0, "Unable to open destination file");
            }

            // 1. GameData (SRAM, SlotSaves, AutoSaves, UserSaves, thumbnails, notes)
            File gameDataDir = new File(appData.gameDataDir);
            if (gameDataDir.exists() && gameDataDir.isDirectory()) {
                addDirectoryToZip(zos, gameDataDir, "GameData/", counter);
            }

            // 2. Profiles & custom cheats
            File profilesDir = new File(globalPrefs.profilesDir);
            if (profilesDir.exists() && profilesDir.isDirectory()) {
                addDirectoryToZip(zos, profilesDir, "Profiles/", counter);
            }

            // 3. Favorites & Playtime metadata
            File metaFile = LibraryMetadataStore.getMetaFile(context);
            if (metaFile.exists() && metaFile.isFile()) {
                addFileToZip(zos, metaFile, "Metadata/" + LibraryMetadataStore.FILE_NAME);
                counter[0]++;
            }

            // 4. Sanitized global preferences JSON
            byte[] prefsBytes = exportSanitizedPrefsJson(context);
            if (prefsBytes != null) {
                addBytesToZip(zos, prefsBytes, "Prefs/global_prefs.json");
                counter[0]++;
            }

            // 5. Manifest
            JSONObject manifest = new JSONObject();
            manifest.put("schemaVersion", BACKUP_SCHEMA_VERSION);
            manifest.put("createdAtEpochSec", System.currentTimeMillis() / 1000L);
            manifest.put("fileCount", counter[0]);
            manifest.put("app", "Mupen64PlusAE-Haoke");
            addBytesToZip(zos, manifest.toString(2).getBytes(StandardCharsets.UTF_8), "manifest.json");

            zos.finish();
            return new BackupResult(true, counter[0], 0, null);
        } catch (Exception e) {
            Log.e(TAG, "Full backup export failed", e);
            return new BackupResult(false, counter[0], 0, e.getMessage());
        }
    }

    public static BackupResult importFullBackup(Context context, Uri sourceUri, AppData appData,
                                                GlobalPrefs globalPrefs, boolean overwriteExisting) {
        if (context == null || sourceUri == null || appData == null || globalPrefs == null) {
            return new BackupResult(false, 0, 0, "Invalid arguments");
        }

        File gameDataRoot = new File(appData.gameDataDir);
        File profilesRoot = new File(globalPrefs.profilesDir);
        File metaFile = LibraryMetadataStore.getMetaFile(context);
        //noinspection ResultOfMethodCallIgnored
        gameDataRoot.mkdirs();
        //noinspection ResultOfMethodCallIgnored
        profilesRoot.mkdirs();

        int restored = 0;
        int skipped = 0;
        boolean recognizedArchive = false;

        try (InputStream rawIn = context.getContentResolver().openInputStream(sourceUri);
             ZipInputStream zis = rawIn != null ? new ZipInputStream(new BufferedInputStream(rawIn, BUFFER_SIZE)) : null) {
            if (zis == null) {
                return new BackupResult(false, 0, 0, "Unable to open backup ZIP");
            }

            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    zis.closeEntry();
                    continue;
                }
                String name = entry.getName();
                if (TextUtils.isEmpty(name) || name.contains("..") || name.startsWith("/") || name.contains("\\")) {
                    Log.w(TAG, "Rejected unsafe ZIP entry: " + name);
                    zis.closeEntry();
                    continue;
                }

                if ("manifest.json".equals(name)) {
                    recognizedArchive = true;
                    zis.closeEntry();
                    continue;
                }

                if (name.startsWith("GameData/")) {
                    recognizedArchive = true;
                    String rel = name.substring("GameData/".length());
                    File target = resolveSafeChild(gameDataRoot, rel);
                    if (target != null) {
                        if (!overwriteExisting && target.exists()) {
                            skipped++;
                        } else {
                            writeZipEntryToFile(zis, target);
                            restored++;
                        }
                    }
                } else if (name.startsWith("Profiles/")) {
                    recognizedArchive = true;
                    String rel = name.substring("Profiles/".length());
                    File target = resolveSafeChild(profilesRoot, rel);
                    if (target != null) {
                        if (!overwriteExisting && target.exists()) {
                            skipped++;
                        } else {
                            writeZipEntryToFile(zis, target);
                            restored++;
                        }
                    }
                } else if (("Metadata/" + LibraryMetadataStore.FILE_NAME).equals(name)) {
                    recognizedArchive = true;
                    if (!overwriteExisting && metaFile.exists()) {
                        skipped++;
                    } else {
                        writeZipEntryToFile(zis, metaFile);
                        restored++;
                    }
                } else if ("Prefs/global_prefs.json".equals(name)) {
                    recognizedArchive = true;
                    byte[] data = readZipEntryBytes(zis);
                    if (importSanitizedPrefsJson(context, data, overwriteExisting)) {
                        restored++;
                    }
                }
                zis.closeEntry();
            }

            if (!recognizedArchive) {
                return new BackupResult(false, 0, 0, "Unrecognized backup archive format");
            }
            return new BackupResult(true, restored, skipped, null);
        } catch (Exception e) {
            Log.e(TAG, "Full backup import failed", e);
            return new BackupResult(false, restored, skipped, e.getMessage());
        }
    }

    private static File resolveSafeChild(File rootDir, String relativePath) throws IOException {
        if (TextUtils.isEmpty(relativePath)) {
            return null;
        }
        String rootCanonical = rootDir.getCanonicalPath();
        File candidate = new File(rootDir, relativePath);
        String candCanonical = candidate.getCanonicalPath();
        if (!candCanonical.startsWith(rootCanonical + File.separator)) {
            Log.w(TAG, "Zip-slip blocked: " + relativePath);
            return null;
        }
        return candidate;
    }

    private static void addDirectoryToZip(ZipOutputStream zos, File dir, String prefix, int[] counter) throws IOException {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child == null) continue;
            String entryName = prefix + child.getName();
            if (child.isDirectory()) {
                addDirectoryToZip(zos, child, entryName + "/", counter);
            } else if (child.isFile()) {
                addFileToZip(zos, child, entryName);
                counter[0]++;
            }
        }
    }

    private static void addFileToZip(ZipOutputStream zos, File file, String entryName) throws IOException {
        ZipEntry entry = new ZipEntry(entryName);
        entry.setTime(file.lastModified());
        zos.putNextEntry(entry);
        byte[] buf = new byte[BUFFER_SIZE];
        try (FileInputStream fis = new FileInputStream(file)) {
            int n;
            while ((n = fis.read(buf)) > 0) {
                zos.write(buf, 0, n);
            }
        }
        zos.closeEntry();
    }

    private static void addBytesToZip(ZipOutputStream zos, byte[] bytes, String entryName) throws IOException {
        ZipEntry entry = new ZipEntry(entryName);
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }

    private static void writeZipEntryToFile(ZipInputStream zis, File target) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        byte[] buf = new byte[BUFFER_SIZE];
        try (FileOutputStream fos = new FileOutputStream(target)) {
            int n;
            while ((n = zis.read(buf)) > 0) {
                fos.write(buf, 0, n);
            }
        }
    }

    private static byte[] readZipEntryBytes(ZipInputStream zis) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = zis.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private static byte[] exportSanitizedPrefsJson(Context context) {
        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            Map<String, ?> all = prefs.getAll();
            JSONObject root = new JSONObject();
            for (Map.Entry<String, ?> item : all.entrySet()) {
                String k = item.getKey();
                Object v = item.getValue();
                if (TextUtils.isEmpty(k) || v == null || EXCLUDED_PREF_KEYS.contains(k)) {
                    continue;
                }
                JSONObject typed = new JSONObject();
                if (v instanceof Boolean) {
                    typed.put("t", "b");
                    typed.put("v", v);
                } else if (v instanceof Integer) {
                    typed.put("t", "i");
                    typed.put("v", v);
                } else if (v instanceof Long) {
                    typed.put("t", "l");
                    typed.put("v", v);
                } else if (v instanceof Float) {
                    typed.put("t", "f");
                    typed.put("v", ((Float) v).doubleValue());
                } else if (v instanceof String) {
                    typed.put("t", "s");
                    typed.put("v", v);
                } else if (v instanceof Set<?>) {
                    JSONArray arr = new JSONArray();
                    for (Object o : (Set<?>) v) {
                        if (o != null) arr.put(o.toString());
                    }
                    typed.put("t", "ss");
                    typed.put("v", arr);
                } else {
                    continue;
                }
                root.put(k, typed);
            }
            return root.toString().getBytes(StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.w(TAG, "Failed exporting sanitized prefs: " + e.getMessage());
            return null;
        }
    }

    private static boolean importSanitizedPrefsJson(Context context, byte[] bytes, boolean overwriteExisting) {
        if (bytes == null || bytes.length == 0) {
            return false;
        }
        try {
            JSONObject root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            SharedPreferences.Editor editor = prefs.edit();
            Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                if (TextUtils.isEmpty(k) || EXCLUDED_PREF_KEYS.contains(k)) {
                    continue;
                }
                if (!overwriteExisting && prefs.contains(k)) {
                    continue;
                }
                JSONObject typed = root.optJSONObject(k);
                if (typed == null) continue;
                String t = typed.optString("t", "");
                switch (t) {
                    case "b":
                        editor.putBoolean(k, typed.optBoolean("v"));
                        break;
                    case "i":
                        editor.putInt(k, typed.optInt("v"));
                        break;
                    case "l":
                        editor.putLong(k, typed.optLong("v"));
                        break;
                    case "f":
                        editor.putFloat(k, (float) typed.optDouble("v"));
                        break;
                    case "s":
                        editor.putString(k, typed.optString("v"));
                        break;
                    case "ss":
                        JSONArray arr = typed.optJSONArray("v");
                        if (arr != null) {
                            Set<String> set = new HashSet<>();
                            for (int i = 0; i < arr.length(); i++) {
                                set.add(arr.optString(i));
                            }
                            editor.putStringSet(k, set);
                        }
                        break;
                    default:
                        break;
                }
            }
            editor.apply();
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Failed importing sanitized prefs: " + e.getMessage());
            return false;
        }
    }
}
