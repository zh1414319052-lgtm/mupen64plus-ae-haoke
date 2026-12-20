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

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import paulscode.android.mupen64plusae.R;
import paulscode.android.mupen64plusae.profile.BuiltinProfileLocalization;
import paulscode.android.mupen64plusae.util.Notifier;

/**
 * Plain-language one-click performance / visual quality preset wizard for a specific N64 ROM.
 */
public final class GamePresetWizardDialog {

    public interface OnPresetAppliedListener {
        void onPresetApplied(String profileName);
    }

    private static final class PresetOption {
        final int titleRes;
        final int descRes;
        final String emulationProfile; // null = clear override (global default)
        final String resolutionValue;  // null = clear override

        PresetOption(int titleRes, int descRes, String emulationProfile, String resolutionValue) {
            this.titleRes = titleRes;
            this.descRes = descRes;
            this.emulationProfile = emulationProfile;
            this.resolutionValue = resolutionValue;
        }
    }

    private static final PresetOption[] PRESETS = new PresetOption[] {
            new PresetOption(
                    R.string.presetWizard_fast_title,
                    R.string.presetWizard_fast_desc,
                    "GlideN64-Fast",
                    "480"
            ),
            new PresetOption(
                    R.string.presetWizard_balanced_title,
                    R.string.presetWizard_balanced_desc,
                    "GlideN64-Medium",
                    "-1"
            ),
            new PresetOption(
                    R.string.presetWizard_accurate_title,
                    R.string.presetWizard_accurate_desc,
                    "GlideN64-Accurate",
                    "-1"
            ),
            new PresetOption(
                    R.string.presetWizard_compat_title,
                    R.string.presetWizard_compat_desc,
                    "Glide64-Accurate",
                    "-1"
            ),
            new PresetOption(
                    R.string.presetWizard_software_title,
                    R.string.presetWizard_software_desc,
                    "Software-Renderer",
                    "480"
            ),
            new PresetOption(
                    R.string.presetWizard_reset_title,
                    R.string.presetWizard_reset_desc,
                    null,
                    null
            )
    };

    private GamePresetWizardDialog() {
    }

    public static void show(Context context, String romMd5, String gameTitle, OnPresetAppliedListener listener) {
        if (context == null || TextUtils.isEmpty(romMd5)) {
            return;
        }
        String prefsName = romMd5.replace(' ', '_') + "_preferences";
        SharedPreferences prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE);
        String currentProfile = prefs.getString("emulationProfile", "");

        float dp = context.getResources().getDisplayMetrics().density;
        int pad = (int) (14 * dp);
        int gap = (int) (10 * dp);

        ScrollView scrollView = new ScrollView(context);
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, (int) (8 * dp), pad, pad);
        scrollView.addView(container);

        String currentLabel = TextUtils.isEmpty(currentProfile)
                ? context.getString(R.string.presetWizard_currentDefault)
                : BuiltinProfileLocalization.getDisplayName(context, currentProfile, true);

        TextView header = new TextView(context);
        header.setText(context.getString(R.string.presetWizard_currentHeader,
                TextUtils.isEmpty(gameTitle) ? romMd5 : gameTitle, currentLabel));
        header.setTextColor(context.getColor(R.color.haoke_text_secondary));
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        header.setPadding(0, 0, 0, gap);
        container.addView(header);

        AlertDialog[] dialogRef = new AlertDialog[1];

        for (PresetOption option : PRESETS) {
            boolean isSelected = (option.emulationProfile == null && TextUtils.isEmpty(currentProfile))
                    || (option.emulationProfile != null && option.emulationProfile.equals(currentProfile));

            LinearLayout card = new LinearLayout(context);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(isSelected ? R.drawable.bg_card_selected_dark : R.drawable.bg_btn_secondary);
            card.setPadding(pad, (int) (12 * dp), pad, (int) (12 * dp));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = gap;
            card.setLayoutParams(lp);
            card.setClickable(true);
            card.setFocusable(true);

            TextView titleTv = new TextView(context);
            titleTv.setText(option.titleRes);
            titleTv.setTextColor(context.getColor(isSelected ? R.color.haoke_text_on_dark : R.color.haoke_text_primary));
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(titleTv);

            TextView descTv = new TextView(context);
            descTv.setText(option.descRes);
            descTv.setTextColor(context.getColor(isSelected ? R.color.haoke_text_on_dark_muted : R.color.haoke_text_secondary));
            descTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            descTv.setPadding(0, (int) (4 * dp), 0, 0);
            card.addView(descTv);

            card.setOnClickListener(v -> {
                SharedPreferences.Editor editor = prefs.edit();
                if (option.emulationProfile == null) {
                    editor.remove("emulationProfile");
                    editor.remove("displayResolutionGame");
                } else {
                    editor.putString("emulationProfile", option.emulationProfile);
                    if (option.resolutionValue != null) {
                        editor.putString("displayResolutionGame", option.resolutionValue);
                    }
                }
                editor.apply();

                Notifier.showToast(context, context.getString(R.string.presetWizard_appliedToast,
                        context.getString(option.titleRes)));
                if (listener != null) {
                    listener.onPresetApplied(option.emulationProfile);
                }
                if (dialogRef[0] != null) {
                    dialogRef[0].dismiss();
                }
            });

            container.addView(card);
        }

        dialogRef[0] = new AlertDialog.Builder(context)
                .setTitle(R.string.presetWizard_dialogTitle)
                .setView(scrollView)
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
