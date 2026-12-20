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
package paulscode.android.mupen64plusae.util;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;
import android.text.TextUtils;

import androidx.preference.PreferenceManager;

import java.util.Locale;

import paulscode.android.mupen64plusae.dialog.LocaleDialog;

public class LocaleContextWrapper extends ContextWrapper {

    private static volatile String mLocaleCode = null;

    public LocaleContextWrapper(Context base) {
        super(base);
    }

    /**
     * Wraps the given context using either the explicit user language override or
     * the strict system primary language rule (index 0 only: zh* -> zh-CN, else -> en).
     */
    public static ContextWrapper wrap(Context context) {
        if (context == null) {
            return new LocaleContextWrapper(null);
        }
        String override = readLocaleOverride(context);
        return wrap(context, override);
    }

    public static ContextWrapper wrap(Context context, String language) {
        if (context == null) {
            return new LocaleContextWrapper(null);
        }

        Locale targetLocale = resolveEffectiveLocale(language, getSystemPrimaryLanguageTag());
        Locale.setDefault(targetLocale);

        Configuration config = new Configuration(context.getResources().getConfiguration());
        setSystemLocale(config, targetLocale);

        Context wrapped = context.createConfigurationContext(config);
        return new LocaleContextWrapper(wrapped);
    }

    /**
     * Pure primary-language resolver for both runtime and unit testing.
     *
     * Rules:
     * - If an explicit non-empty override is set, honor it (mapping any zh* tag to zh-CN).
     * - Otherwise inspect ONLY the first item of the system preferred language list:
     *   - Primary language subtag "zh" (any region/script variant: zh-CN, zh-TW, zh-HK, zh-Hant, etc.) -> zh-CN
     *   - Primary language subtag "en" or any other language / unknown -> en
     */
    public static Locale resolveEffectiveLocale(String explicitOverride, String primarySystemLanguageTag) {
        if (explicitOverride != null && !explicitOverride.trim().isEmpty()) {
            String normalizedOverride = normalizeTag(explicitOverride);
            if ("zh".equals(extractPrimaryLanguageSubtag(normalizedOverride))) {
                return Locale.SIMPLIFIED_CHINESE;
            }
            Locale parsed = Locale.forLanguageTag(normalizedOverride);
            if (!parsed.getLanguage().isEmpty() && !"und".equalsIgnoreCase(parsed.getLanguage())) {
                return parsed;
            }
        }

        return resolveLocaleForPrimaryTag(primarySystemLanguageTag);
    }

    /**
     * Resolves a single primary system language tag (index 0 only) to either Simplified Chinese or English.
     */
    public static Locale resolveLocaleForPrimaryTag(String primarySystemLanguageTag) {
        String subtag = extractPrimaryLanguageSubtag(primarySystemLanguageTag);
        if ("zh".equals(subtag)) {
            return Locale.SIMPLIFIED_CHINESE;
        }
        return Locale.ENGLISH;
    }

    /**
     * Resolves an ordered array of system language tags using ONLY index 0.
     * Secondary candidate languages never override the primary language decision.
     */
    public static Locale resolveLocaleForPreferredList(String... preferredLanguageTags) {
        if (preferredLanguageTags == null || preferredLanguageTags.length == 0) {
            return Locale.ENGLISH;
        }
        return resolveLocaleForPrimaryTag(preferredLanguageTags[0]);
    }

    public static String extractPrimaryLanguageSubtag(String languageTag) {
        if (languageTag == null) {
            return "";
        }
        String normalized = normalizeTag(languageTag);
        if (normalized.isEmpty()) {
            return "";
        }
        int sep = normalized.indexOf('-');
        return (sep >= 0 ? normalized.substring(0, sep) : normalized).toLowerCase(Locale.ROOT);
    }

    private static String normalizeTag(String raw) {
        return raw.trim().replace('_', '-');
    }

    public static String getSystemPrimaryLanguageTag() {
        try {
            LocaleList systemLocales = Resources.getSystem().getConfiguration().getLocales();
            if (!systemLocales.isEmpty()) {
                Locale primary = systemLocales.get(0);
                if (primary != null) {
                    return primary.toLanguageTag();
                }
            }
        } catch (Exception ignored) {
            // Fall through to JVM default
        }
        Locale fallback = Locale.getDefault();
        return fallback != null ? fallback.toLanguageTag() : "";
    }

    public static boolean isSimplifiedChinese(Context context) {
        if (context != null) {
            try {
                LocaleList locales = context.getResources().getConfiguration().getLocales();
                if (!locales.isEmpty() && locales.get(0) != null) {
                    return "zh".equalsIgnoreCase(locales.get(0).getLanguage());
                }
            } catch (Exception ignored) {
                // Fall back to resolved system/override locale
            }
        }
        Locale resolved = resolveEffectiveLocale(mLocaleCode, getSystemPrimaryLanguageTag());
        return "zh".equalsIgnoreCase(resolved.getLanguage());
    }

    private static String readLocaleOverride(Context context) {
        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            String stored = prefs.getString(LocaleDialog.KEY_LOCALE_OVERRIDE, LocaleDialog.DEFAULT_LOCALE_OVERRIDE);
            mLocaleCode = stored != null ? stored : "";
            return mLocaleCode;
        } catch (Exception ignored) {
            return mLocaleCode != null ? mLocaleCode : "";
        }
    }

    public static Locale getSystemLocale(Configuration config) {
        return config.getLocales().get(0);
    }

    public static void setSystemLocale(Configuration config, Locale locale) {
        config.setLocale(locale);
        config.setLocales(new LocaleList(locale));
    }

    public static void setLocaleCode(String localeCode) {
        mLocaleCode = localeCode;
    }

    public static String getLocalCode() {
        return mLocaleCode;
    }
}
