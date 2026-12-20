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
 *
 * Mupen64PlusAE is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with Mupen64PlusAE. If
 * not, see <http://www.gnu.org/licenses/>.
 */
package paulscode.android.mupen64plusae.profile;

import android.content.Context;
import android.text.TextUtils;

import java.util.HashMap;
import java.util.Map;

import paulscode.android.mupen64plusae.R;
import paulscode.android.mupen64plusae.util.LocaleContextWrapper;

/**
 * Provides localized display labels and descriptions for built-in profiles
 * without altering their underlying on-disk profile keys.
 */
public final class BuiltinProfileLocalization {

    private static final Map<String, Integer> BUILTIN_NAME_MAP = new HashMap<>();
    private static final Map<String, Integer> BUILTIN_COMMENT_MAP = new HashMap<>();

    static {
        // Touchscreen built-in profiles
        BUILTIN_NAME_MAP.put("Analog", R.string.builtinProfile_touch_analog_name);
        BUILTIN_COMMENT_MAP.put("Analog", R.string.builtinProfile_touch_analog_comment);
        BUILTIN_NAME_MAP.put("Digital", R.string.builtinProfile_touch_digital_name);
        BUILTIN_COMMENT_MAP.put("Digital", R.string.builtinProfile_touch_digital_comment);
        BUILTIN_NAME_MAP.put("Everything", R.string.builtinProfile_touch_everything_name);
        BUILTIN_COMMENT_MAP.put("Everything", R.string.builtinProfile_touch_everything_comment);

        // Emulation built-in profiles
        BUILTIN_NAME_MAP.put("Glide64-Accurate", R.string.builtinProfile_emu_glide64_accurate_name);
        BUILTIN_COMMENT_MAP.put("Glide64-Accurate", R.string.builtinProfile_emu_glide64_accurate_comment);
        BUILTIN_NAME_MAP.put("Glide64-Fast", R.string.builtinProfile_emu_glide64_fast_name);
        BUILTIN_COMMENT_MAP.put("Glide64-Fast", R.string.builtinProfile_emu_glide64_fast_comment);
        BUILTIN_NAME_MAP.put("GlideN64-Fast", R.string.builtinProfile_emu_gliden64_fast_name);
        BUILTIN_COMMENT_MAP.put("GlideN64-Fast", R.string.builtinProfile_emu_gliden64_fast_comment);
        BUILTIN_NAME_MAP.put("GlideN64-Medium", R.string.builtinProfile_emu_gliden64_medium_name);
        BUILTIN_COMMENT_MAP.put("GlideN64-Medium", R.string.builtinProfile_emu_gliden64_medium_comment);
        BUILTIN_NAME_MAP.put("GlideN64-Accurate", R.string.builtinProfile_emu_gliden64_accurate_name);
        BUILTIN_COMMENT_MAP.put("GlideN64-Accurate", R.string.builtinProfile_emu_gliden64_accurate_comment);
        BUILTIN_NAME_MAP.put("GlideN64-Very-Accurate", R.string.builtinProfile_emu_gliden64_very_accurate_name);
        BUILTIN_COMMENT_MAP.put("GlideN64-Very-Accurate", R.string.builtinProfile_emu_gliden64_very_accurate_comment);
        BUILTIN_NAME_MAP.put("Gln64-Accurate", R.string.builtinProfile_emu_gln64_accurate_name);
        BUILTIN_COMMENT_MAP.put("Gln64-Accurate", R.string.builtinProfile_emu_gln64_accurate_comment);
        BUILTIN_NAME_MAP.put("Gln64-Fast", R.string.builtinProfile_emu_gln64_fast_name);
        BUILTIN_COMMENT_MAP.put("Gln64-Fast", R.string.builtinProfile_emu_gln64_fast_comment);
        BUILTIN_NAME_MAP.put("Rice-Accurate", R.string.builtinProfile_emu_rice_accurate_name);
        BUILTIN_COMMENT_MAP.put("Rice-Accurate", R.string.builtinProfile_emu_rice_accurate_comment);
        BUILTIN_NAME_MAP.put("Rice-Fast", R.string.builtinProfile_emu_rice_fast_name);
        BUILTIN_COMMENT_MAP.put("Rice-Fast", R.string.builtinProfile_emu_rice_fast_comment);
        BUILTIN_NAME_MAP.put("Software-Renderer", R.string.builtinProfile_emu_software_name);
        BUILTIN_COMMENT_MAP.put("Software-Renderer", R.string.builtinProfile_emu_software_comment);
        BUILTIN_NAME_MAP.put("Parallel", R.string.builtinProfile_emu_parallel_name);
        BUILTIN_COMMENT_MAP.put("Parallel", R.string.builtinProfile_emu_parallel_comment);

        // Controller built-in profiles
        BUILTIN_NAME_MAP.put("Android Gamepad", R.string.builtinProfile_ctrl_android_gamepad_name);
        BUILTIN_COMMENT_MAP.put("Android Gamepad", R.string.builtinProfile_ctrl_android_gamepad_comment);
        BUILTIN_NAME_MAP.put("N64 Retrobit", R.string.builtinProfile_ctrl_n64_retrobit_name);
        BUILTIN_COMMENT_MAP.put("N64 Retrobit", R.string.builtinProfile_ctrl_n64_retrobit_comment);
        BUILTIN_NAME_MAP.put("Nintendo 64 (Switch)", R.string.builtinProfile_ctrl_n64_switch_name);
        BUILTIN_COMMENT_MAP.put("Nintendo 64 (Switch)", R.string.builtinProfile_ctrl_n64_switch_comment);
        BUILTIN_NAME_MAP.put("SN30 Pro/SN30 Pro+", R.string.builtinProfile_ctrl_sn30_pro_name);
        BUILTIN_COMMENT_MAP.put("SN30 Pro/SN30 Pro+", R.string.builtinProfile_ctrl_sn30_pro_comment);
        BUILTIN_NAME_MAP.put("USB N64 Adapter", R.string.builtinProfile_ctrl_usb_n64_name);
        BUILTIN_COMMENT_MAP.put("USB N64 Adapter", R.string.builtinProfile_ctrl_usb_n64_comment);
        BUILTIN_NAME_MAP.put("USB N64 Adapter (raphnet V3)", R.string.builtinProfile_ctrl_usb_raphnet_v3_name);
        BUILTIN_COMMENT_MAP.put("USB N64 Adapter (raphnet V3)", R.string.builtinProfile_ctrl_usb_raphnet_v3_comment);
        BUILTIN_NAME_MAP.put("Xbox", R.string.builtinProfile_ctrl_xbox_name);
        BUILTIN_COMMENT_MAP.put("Xbox", R.string.builtinProfile_ctrl_xbox_comment);
    }

    private BuiltinProfileLocalization() {
    }

    public static String getDisplayName(Context context, Profile profile) {
        if (profile == null) {
            return "";
        }
        return getDisplayName(context, profile.name, profile.isBuiltin);
    }

    public static String getDisplayName(Context context, String rawName, boolean isBuiltin) {
        if (TextUtils.isEmpty(rawName) || context == null || !isBuiltin) {
            return rawName == null ? "" : rawName;
        }
        if (!LocaleContextWrapper.isSimplifiedChinese(context)) {
            return rawName;
        }
        Integer resId = BUILTIN_NAME_MAP.get(rawName);
        return resId != null ? context.getString(resId) : rawName;
    }

    public static String getDisplayComment(Context context, Profile profile) {
        if (profile == null) {
            return "";
        }
        if (context == null || !profile.isBuiltin) {
            return profile.comment == null ? "" : profile.comment;
        }
        if (!LocaleContextWrapper.isSimplifiedChinese(context)) {
            return profile.comment == null ? "" : profile.comment;
        }
        Integer resId = BUILTIN_COMMENT_MAP.get(profile.name);
        if (resId != null) {
            return context.getString(resId);
        }
        return profile.comment == null ? "" : profile.comment;
    }
}
