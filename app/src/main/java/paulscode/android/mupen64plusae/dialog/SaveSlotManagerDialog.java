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
package paulscode.android.mupen64plusae.dialog;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import paulscode.android.mupen64plusae.R;
import paulscode.android.mupen64plusae.persistent.GamePrefs;
import paulscode.android.mupen64plusae.util.Notifier;
import paulscode.android.mupen64plusae.util.SaveSlotHelper;

/**
 * Visual save-slot manager showing Slots 0-9 with screenshot thumbnails, timestamps, user notes,
 * overwrite confirmation, and an Auto-Saves history tab.
 */
public final class SaveSlotManagerDialog {

    public interface SlotActionCallback {
        void onSaveToSlot(int slot);
        void onLoadFromSlot(int slot);
        void onLoadAutoSave(File autoSaveFile);
        void onDialogClosed();
    }

    private static final int NUM_SLOTS = 10;

    private SaveSlotManagerDialog() {
    }

    public static void show(Activity activity, GamePrefs gamePrefs, String romMd5, String romGoodName,
                            boolean flatMode, int activeSlot, SlotActionCallback callback) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || gamePrefs == null) {
            return;
        }

        final float dp = activity.getResources().getDisplayMetrics().density;
        final int pad = (int) (12 * dp);
        final int gap = (int) (8 * dp);
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
        final SimpleDateFormat dateFmt = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, gap, pad, pad);

        // Tab bar: Slots (0-9) | Auto-Saves
        LinearLayout tabRow = new LinearLayout(activity);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tabRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabRowLp.bottomMargin = (int) (10 * dp);
        tabRow.setLayoutParams(tabRowLp);

        TextView tabSlots = makeTabChip(activity, activity.getString(R.string.saveManager_tabSlots), dp, true);
        TextView tabAuto = makeTabChip(activity, activity.getString(R.string.saveManager_tabAutoSaves), dp, false);
        LinearLayout.LayoutParams tabLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tabLp1.rightMargin = gap;
        tabSlots.setLayoutParams(tabLp1);
        LinearLayout.LayoutParams tabLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tabAuto.setLayoutParams(tabLp2);
        tabRow.addView(tabSlots);
        tabRow.addView(tabAuto);
        root.addView(tabRow);

        ScrollView scrollView = new ScrollView(activity);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (380 * dp));
        scrollView.setLayoutParams(scrollLp);

        LinearLayout contentHost = new LinearLayout(activity);
        contentHost.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(contentHost);
        root.addView(scrollView);

        final AlertDialog[] dialogRef = new AlertDialog[1];
        final boolean[] isAutoTab = new boolean[] { false };
        final boolean[] actionTaken = new boolean[] { false };

        Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            contentHost.removeAllViews();
            TextView loading = new TextView(activity);
            loading.setText(R.string.toast_pleaseWait);
            loading.setTextColor(activity.getColor(isDarkSurface(activity) ? R.color.haoke_hud_text_secondary : R.color.haoke_text_secondary));
            loading.setGravity(Gravity.CENTER);
            loading.setPadding(0, (int) (32 * dp), 0, (int) (32 * dp));
            contentHost.addView(loading);

            final boolean showAuto = isAutoTab[0];
            ioExecutor.execute(() -> {
                if (showAuto) {
                    List<File> autoFiles = SaveSlotHelper.listAutoSavesNewestFirst(gamePrefs);
                    mainHandler.post(() -> {
                        if (activity.isFinishing() || activity.isDestroyed() || isAutoTab[0] != showAuto) {
                            return;
                        }
                        contentHost.removeAllViews();
                        if (autoFiles.isEmpty()) {
                            TextView empty = new TextView(activity);
                            empty.setText(R.string.saveManager_noAutoSaves);
                            empty.setTextColor(activity.getColor(isDarkSurface(activity) ? R.color.haoke_hud_text_secondary : R.color.haoke_text_secondary));
                            empty.setGravity(Gravity.CENTER);
                            empty.setPadding(0, (int) (32 * dp), 0, (int) (32 * dp));
                            contentHost.addView(empty);
                            return;
                        }
                        for (File autoFile : autoFiles) {
                            View row = buildAutoSaveRow(activity, autoFile, dateFmt, dp, ioExecutor, mainHandler, () -> {
                                actionTaken[0] = true;
                                if (dialogRef[0] != null) dialogRef[0].dismiss();
                                if (callback != null) callback.onLoadAutoSave(autoFile);
                            });
                            contentHost.addView(row);
                        }
                    });
                } else {
                    File[] slotFiles = new File[NUM_SLOTS];
                    File[] thumbFiles = new File[NUM_SLOTS];
                    for (int i = 0; i < NUM_SLOTS; i++) {
                        slotFiles[i] = SaveSlotHelper.findSlotStateFile(gamePrefs, romGoodName, flatMode, i);
                        thumbFiles[i] = SaveSlotHelper.getSlotThumbnailFile(gamePrefs, romMd5, i);
                    }
                    Map<Integer, String> notes = SaveSlotHelper.loadSlotNotes(gamePrefs, romMd5);

                    mainHandler.post(() -> {
                        if (activity.isFinishing() || activity.isDestroyed() || isAutoTab[0] != showAuto) {
                            return;
                        }
                        contentHost.removeAllViews();
                        GridLayout grid = new GridLayout(activity);
                        grid.setColumnCount(2);
                        grid.setLayoutParams(new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                        contentHost.addView(grid);

                        for (int i = 0; i < NUM_SLOTS; i++) {
                            final int slotIndex = i;
                            final File stateFile = slotFiles[i];
                            final File thumbFile = thumbFiles[i];
                            final String note = notes.get(i);
                            final boolean occupied = stateFile != null && stateFile.exists();

                            View card = buildSlotCard(activity, slotIndex, occupied, slotIndex == activeSlot,
                                    stateFile, thumbFile, note, dateFmt, dp, ioExecutor, mainHandler);

                            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
                            glp.width = 0;
                            glp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                            glp.columnSpec = GridLayout.spec(i % 2, 1f);
                            glp.setMargins(i % 2 == 0 ? 0 : gap / 2, 0, i % 2 == 0 ? gap / 2 : 0, gap);
                            card.setLayoutParams(glp);

                            card.setOnClickListener(v -> {
                                if (!occupied) {
                                    actionTaken[0] = true;
                                    if (dialogRef[0] != null) dialogRef[0].dismiss();
                                    if (callback != null) callback.onSaveToSlot(slotIndex);
                                } else {
                                    showOccupiedSlotActions(activity, gamePrefs, romMd5, slotIndex, stateFile, thumbFile,
                                            note, callback, dialogRef, actionTaken, ioExecutor, mainHandler, renderRef[0]);
                                }
                            });

                            grid.addView(card);
                        }
                    });
                }
            });
        };

        tabSlots.setOnClickListener(v -> {
            if (!isAutoTab[0]) return;
            isAutoTab[0] = false;
            styleTabChip(activity, tabSlots, true);
            styleTabChip(activity, tabAuto, false);
            renderRef[0].run();
        });
        tabAuto.setOnClickListener(v -> {
            if (isAutoTab[0]) return;
            isAutoTab[0] = true;
            styleTabChip(activity, tabSlots, false);
            styleTabChip(activity, tabAuto, true);
            renderRef[0].run();
        });

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.saveManager_title)
                .setView(root)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.setOnDismissListener(d -> {
            ioExecutor.shutdownNow();
            if (!actionTaken[0] && callback != null) {
                callback.onDialogClosed();
            }
        });
        dialogRef[0] = dialog;
        dialog.show();
        renderRef[0].run();
    }

    private static void showOccupiedSlotActions(Activity activity, GamePrefs gamePrefs, String romMd5,
                                                int slotIndex, File stateFile, File thumbFile, String currentNote,
                                                SlotActionCallback callback, AlertDialog[] parentDialogRef,
                                                boolean[] actionTaken, ExecutorService ioExecutor,
                                                Handler mainHandler, Runnable refreshAction) {
        String[] actions = new String[] {
                activity.getString(R.string.saveManager_actionLoad),
                activity.getString(R.string.saveManager_actionOverwriteSave),
                activity.getString(R.string.saveManager_actionEditNote),
                activity.getString(R.string.saveManager_actionDelete)
        };
        new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.saveManager_slotTitle, slotIndex))
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        actionTaken[0] = true;
                        if (parentDialogRef[0] != null) parentDialogRef[0].dismiss();
                        if (callback != null) callback.onLoadFromSlot(slotIndex);
                    } else if (which == 1) {
                        new AlertDialog.Builder(activity)
                                .setTitle(R.string.confirm_title)
                                .setMessage(activity.getString(R.string.saveManager_confirmOverwrite, slotIndex))
                                .setPositiveButton(android.R.string.ok, (cd, w) -> {
                                    actionTaken[0] = true;
                                    if (parentDialogRef[0] != null) parentDialogRef[0].dismiss();
                                    if (callback != null) callback.onSaveToSlot(slotIndex);
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    } else if (which == 2) {
                        EditText editText = new EditText(activity);
                        editText.setHint(R.string.saveManager_noteHint);
                        if (!TextUtils.isEmpty(currentNote)) {
                            editText.setText(currentNote);
                            editText.setSelection(currentNote.length());
                        }
                        new AlertDialog.Builder(activity)
                                .setTitle(R.string.saveManager_actionEditNote)
                                .setView(editText)
                                .setPositiveButton(android.R.string.ok, (nd, w) -> {
                                    String newNote = editText.getText() != null ? editText.getText().toString() : "";
                                    ioExecutor.execute(() -> {
                                        SaveSlotHelper.saveSlotNote(gamePrefs, romMd5, slotIndex, newNote);
                                        mainHandler.post(refreshAction);
                                    });
                                })
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    } else if (which == 3) {
                        new AlertDialog.Builder(activity)
                                .setTitle(R.string.confirm_title)
                                .setMessage(activity.getString(R.string.saveManager_confirmDelete, slotIndex))
                                .setPositiveButton(android.R.string.ok, (dd, w) -> ioExecutor.execute(() -> {
                                    if (stateFile != null && stateFile.exists()) {
                                        //noinspection ResultOfMethodCallIgnored
                                        stateFile.delete();
                                    }
                                    if (thumbFile != null && thumbFile.exists()) {
                                        //noinspection ResultOfMethodCallIgnored
                                        thumbFile.delete();
                                    }
                                    SaveSlotHelper.saveSlotNote(gamePrefs, romMd5, slotIndex, "");
                                    mainHandler.post(() -> {
                                        Notifier.showToast(activity, R.string.saveManager_deletedToast);
                                        refreshAction.run();
                                    });
                                }))
                                .setNegativeButton(android.R.string.cancel, null)
                                .show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private static View buildSlotCard(Activity activity, int slotIndex, boolean occupied, boolean isActive,
                                      File stateFile, File thumbFile, String note, SimpleDateFormat dateFmt,
                                      float dp, ExecutorService ioExecutor, Handler mainHandler) {
        boolean darkSurface = isDarkSurface(activity);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(isActive
                ? (darkSurface ? R.drawable.bg_btn_primary : R.drawable.bg_card_selected_dark)
                : (darkSurface ? R.drawable.bg_game_card_dark : R.drawable.bg_btn_secondary));
        int innerPad = (int) (8 * dp);
        card.setPadding(innerPad, innerPad, innerPad, innerPad);
        card.setClickable(true);
        card.setFocusable(true);

        ImageView thumb = new ImageView(activity);
        LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (78 * dp));
        thumb.setLayoutParams(imgLp);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.setBackgroundColor(activity.getColor(darkSurface ? R.color.haoke_canvas_dark : R.color.haoke_surface_elevated));
        if (occupied && thumbFile != null && thumbFile.exists()) {
            final int reqW = (int) (180 * dp);
            final int reqH = (int) (110 * dp);
            ioExecutor.execute(() -> {
                Bitmap bmp = SaveSlotHelper.decodeSampledThumbnail(thumbFile, reqW, reqH);
                if (bmp != null) {
                    mainHandler.post(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            thumb.setImageBitmap(bmp);
                        }
                    });
                }
            });
        } else {
            thumb.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            thumb.setImageResource(R.drawable.ic_save);
            thumb.setAlpha(occupied ? 0.65f : 0.25f);
        }
        card.addView(thumb);

        TextView titleTv = new TextView(activity);
        String slotLabel = activity.getString(R.string.saveManager_slotTitle, slotIndex);
        if (isActive) {
            slotLabel = slotLabel + " • " + activity.getString(R.string.saveManager_activeTag);
        }
        titleTv.setText(slotLabel);
        int primaryCol = isActive
                ? activity.getColor(R.color.haoke_text_on_dark)
                : activity.getColor(darkSurface ? R.color.haoke_hud_text_primary : R.color.haoke_text_primary);
        int secondaryCol = isActive
                ? activity.getColor(R.color.haoke_text_on_dark_muted)
                : activity.getColor(darkSurface ? R.color.haoke_hud_text_secondary : R.color.haoke_text_secondary);
        int noteCol = isActive
                ? activity.getColor(R.color.haoke_text_on_dark_accent)
                : activity.getColor(darkSurface ? R.color.haoke_hud_accent : R.color.haoke_accent);
        titleTv.setTextColor(primaryCol);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        titleTv.setTypeface(null, Typeface.BOLD);
        titleTv.setPadding(0, (int) (6 * dp), 0, 0);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(titleTv);

        TextView metaTv = new TextView(activity);
        if (occupied && stateFile != null) {
            String timeStr = dateFmt.format(new Date(stateFile.lastModified()));
            metaTv.setText(timeStr + " · " + SaveSlotHelper.formatFileSize(stateFile.length()));
            metaTv.setTextColor(secondaryCol);
        } else {
            metaTv.setText(R.string.saveManager_emptySlot);
            metaTv.setTextColor(secondaryCol);
        }
        metaTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        metaTv.setSingleLine(true);
        metaTv.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(metaTv);

        if (!TextUtils.isEmpty(note)) {
            TextView noteTv = new TextView(activity);
            noteTv.setText(note);
            noteTv.setTextColor(noteCol);
            noteTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            noteTv.setSingleLine(true);
            noteTv.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(noteTv);
        }

        return card;
    }

    private static View buildAutoSaveRow(Activity activity, File autoFile, SimpleDateFormat dateFmt,
                                         float dp, ExecutorService ioExecutor, Handler mainHandler,
                                         Runnable onClick) {
        boolean darkSurface = isDarkSurface(activity);
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(darkSurface ? R.drawable.bg_game_card_dark : R.drawable.bg_btn_secondary);
        int pad = (int) (10 * dp);
        row.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) (8 * dp);
        row.setLayoutParams(lp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> onClick.run());

        ImageView thumb = new ImageView(activity);
        LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams((int) (72 * dp), (int) (54 * dp));
        imgLp.rightMargin = pad;
        thumb.setLayoutParams(imgLp);
        thumb.setBackgroundColor(activity.getColor(darkSurface ? R.color.haoke_canvas_dark : R.color.haoke_surface_elevated));
        File thumbFile = SaveSlotHelper.getAutoSaveThumbnailFile(autoFile);
        if (thumbFile != null && thumbFile.exists()) {
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ioExecutor.execute(() -> {
                Bitmap bmp = SaveSlotHelper.decodeSampledThumbnail(thumbFile, (int) (140 * dp), (int) (105 * dp));
                if (bmp != null) {
                    mainHandler.post(() -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) {
                            thumb.setImageBitmap(bmp);
                        }
                    });
                }
            });
        } else {
            thumb.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            thumb.setImageResource(R.drawable.ic_clock);
            thumb.setAlpha(0.55f);
        }
        row.addView(thumb);

        LinearLayout textCol = new LinearLayout(activity);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(activity);
        title.setText(dateFmt.format(new Date(autoFile.lastModified())));
        title.setTextColor(activity.getColor(darkSurface ? R.color.haoke_hud_text_primary : R.color.haoke_text_primary));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        title.setTypeface(null, Typeface.BOLD);
        textCol.addView(title);

        TextView sub = new TextView(activity);
        sub.setText(autoFile.getName() + " · " + SaveSlotHelper.formatFileSize(autoFile.length()));
        sub.setTextColor(activity.getColor(darkSurface ? R.color.haoke_hud_text_secondary : R.color.haoke_text_secondary));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        sub.setSingleLine(true);
        sub.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        textCol.addView(sub);

        row.addView(textCol);
        return row;
    }

    private static TextView makeTabChip(Activity activity, String label, float dp, boolean selected) {
        TextView tv = new TextView(activity);
        tv.setText(label);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding((int) (12 * dp), (int) (8 * dp), (int) (12 * dp), (int) (8 * dp));
        tv.setClickable(true);
        tv.setFocusable(true);
        styleTabChip(activity, tv, selected);
        return tv;
    }

    private static void styleTabChip(Activity activity, TextView tv, boolean selected) {
        boolean darkSurface = isDarkSurface(activity);
        if (darkSurface) {
            tv.setBackgroundResource(selected ? R.drawable.bg_btn_primary : R.drawable.bg_game_card_dark);
            tv.setTextColor(activity.getColor(selected ? R.color.haoke_text_on_dark : R.color.haoke_hud_text_secondary));
        } else {
            tv.setBackgroundResource(selected ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected);
            tv.setTextColor(activity.getColor(selected ? R.color.haoke_text_on_dark : R.color.haoke_text_secondary));
        }
    }

    private static boolean isDarkSurface(Activity activity) {
        TypedValue tv = new TypedValue();
        return activity.getTheme().resolveAttribute(R.attr.haokeIsDarkSurface, tv, true) && tv.data != 0;
    }
}
