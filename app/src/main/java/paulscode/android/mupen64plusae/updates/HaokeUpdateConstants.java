package paulscode.android.mupen64plusae.updates;

/**
 * Constants and pinned public verification identity for Haoke Android v1 signed update notifications.
 * Contains only public verification material; never stores private keys or operator tokens.
 */
public final class HaokeUpdateConstants {

    public static final String SOFTWARE_ID = "17206ee05ed71169";
    public static final String DETAIL_PAGE_URL = "https://www.haoke.org/software/17206ee05ed71169";
    public static final String FEED_HOST = "www.haoke.org";
    public static final String PINNED_KEY_ID = "haoke-updates-000ef7a45a5a58d5";
    public static final String PINNED_PUBLIC_KEY_BASE64 = "+8cSV1C+t+6GipgPi3a2zjZ4T3W/Z+tZDKzzO4tQXOY=";

    public static final int MAX_ENVELOPE_BYTES = 65_536;
    public static final int MAX_PAYLOAD_BYTES = 32_768;
    public static final int HTTP_TIMEOUT_MS = 12_000;

    public static final long MAX_VALIDITY_MILLIS = 48L * 60L * 60L * 1000L;
    public static final long MAX_FUTURE_SKEW_MILLIS = 5L * 60L * 1000L;
    public static final long DEBOUNCE_MILLIS = 60L * 1000L;
    public static final long SNOOZE_LATER_MILLIS = 24L * 60L * 60L * 1000L;
    public static final long RETRY_DELAY_1_MILLIS = 60L * 1000L;
    public static final long RETRY_DELAY_2_MILLIS = 5L * 60L * 1000L;

    private HaokeUpdateConstants() {
    }
}
