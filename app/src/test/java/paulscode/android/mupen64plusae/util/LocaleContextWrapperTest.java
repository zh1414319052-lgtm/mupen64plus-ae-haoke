package paulscode.android.mupen64plusae.util;

import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.assertEquals;

public class LocaleContextWrapperTest {

    @Test
    public void chineseVariantsMapToSimplifiedChinese() {
        String[] chineseTags = {
                "zh", "zh-CN", "zh_CN", "zh-SG", "zh-Hans", "zh-Hans-CN",
                "zh-Hant", "zh-Hant-TW", "zh-TW", "zh_TW", "zh-HK", "zh-MO", "ZH-tw"
        };
        for (String tag : chineseTags) {
            assertEquals("Failed for " + tag, Locale.SIMPLIFIED_CHINESE,
                    LocaleContextWrapper.resolveLocaleForPrimaryTag(tag));
        }
    }

    @Test
    public void englishAndNonChineseMapToEnglish() {
        String[] nonChineseTags = {
                "en", "en-US", "en-GB", "ja", "ja-JP", "ko-KR", "fr-FR", "de-DE", "es-ES", "", null
        };
        for (String tag : nonChineseTags) {
            assertEquals("Failed for " + tag, Locale.ENGLISH,
                    LocaleContextWrapper.resolveLocaleForPrimaryTag(tag));
        }
    }

    @Test
    public void preferredListUsesOnlyFirstEntry() {
        assertEquals(Locale.ENGLISH,
                LocaleContextWrapper.resolveLocaleForPreferredList("en-US", "zh-CN"));
        assertEquals(Locale.ENGLISH,
                LocaleContextWrapper.resolveLocaleForPreferredList("ja-JP", "zh-TW"));
        assertEquals(Locale.SIMPLIFIED_CHINESE,
                LocaleContextWrapper.resolveLocaleForPreferredList("zh-TW", "en-US"));
        assertEquals(Locale.SIMPLIFIED_CHINESE,
                LocaleContextWrapper.resolveLocaleForPreferredList("zh-HK", "ja-JP"));
    }

    @Test
    public void explicitOverrideAndSystemDefaultFallback() {
        assertEquals(Locale.SIMPLIFIED_CHINESE,
                LocaleContextWrapper.resolveEffectiveLocale("zh_CN", "en-US"));
        assertEquals(Locale.ENGLISH,
                LocaleContextWrapper.resolveEffectiveLocale("en", "zh-CN"));
        assertEquals(Locale.SIMPLIFIED_CHINESE,
                LocaleContextWrapper.resolveEffectiveLocale("", "zh-Hant-HK"));
        assertEquals(Locale.ENGLISH,
                LocaleContextWrapper.resolveEffectiveLocale("", "ja-JP"));
    }
}
