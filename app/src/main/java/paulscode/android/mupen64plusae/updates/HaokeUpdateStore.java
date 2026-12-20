package paulscode.android.mupen64plusae.updates;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Per-identity scoped persistence and reminder policy for Haoke signed updates.
 */
public final class HaokeUpdateStore {

    public interface Persistence {
        long getLastCheckAt();
        boolean setLastCheckAt(long epochMs);

        long getLastAcceptedRevision();
        String getLastAcceptedDigest();
        long getMaxSeenVersionCode();
        boolean saveCheckpoint(long revision, String digest, long maxVersionCode);

        long getAcknowledgedVersionCode();
        long getIgnoredVersionCode();
        long getSnoozedVersionCode();
        long getSnoozedUntil();

        boolean markPresented(long versionCode);
        boolean setIgnoredVersionCode(long versionCode);
        boolean setSnooze(long versionCode, long untilEpochMs);
    }

    public static final class PromptPolicy {
        private PromptPolicy() {
        }

        public static boolean shouldAutoPresent(Persistence store, long versionCode, long nowMs) {
            if (store == null || versionCode <= 0L) {
                return false;
            }
            if (store.getIgnoredVersionCode() == versionCode) {
                return false;
            }
            if (store.getSnoozedVersionCode() == versionCode) {
                return nowMs >= store.getSnoozedUntil();
            }
            return store.getAcknowledgedVersionCode() != versionCode;
        }
    }

    public static final class SharedPrefsPersistence implements Persistence {
        private static final String PREF_PREFIX = "haoke_updates_v1_";
        private static final String KEY_LAST_CHECK = "last_check_at";
        private static final String KEY_REV = "checkpoint_rev";
        private static final String KEY_DIGEST = "checkpoint_digest";
        private static final String KEY_MAX_VER = "checkpoint_max_ver";
        private static final String KEY_ACK_VER = "ack_ver";
        private static final String KEY_IGNORED_VER = "ignored_ver";
        private static final String KEY_SNOOZED_VER = "snoozed_ver";
        private static final String KEY_SNOOZED_UNTIL = "snoozed_until";

        private final SharedPreferences mPrefs;

        public SharedPrefsPersistence(Context context, String identityScope) {
            String safeHash = HaokeUpdateValidator.sha256Hex(identityScope.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String prefName = PREF_PREFIX + (safeHash.length() >= 16 ? safeHash.substring(0, 16) : "default");
            mPrefs = context.getApplicationContext().getSharedPreferences(prefName, Context.MODE_PRIVATE);
        }

        @Override
        public long getLastCheckAt() {
            return mPrefs.getLong(KEY_LAST_CHECK, 0L);
        }

        @Override
        public boolean setLastCheckAt(long epochMs) {
            return mPrefs.edit().putLong(KEY_LAST_CHECK, epochMs).commit();
        }

        @Override
        public long getLastAcceptedRevision() {
            return mPrefs.getLong(KEY_REV, -1L);
        }

        @Override
        public String getLastAcceptedDigest() {
            return mPrefs.getString(KEY_DIGEST, null);
        }

        @Override
        public long getMaxSeenVersionCode() {
            return mPrefs.getLong(KEY_MAX_VER, 0L);
        }

        @Override
        public boolean saveCheckpoint(long revision, String digest, long maxVersionCode) {
            return mPrefs.edit()
                    .putLong(KEY_REV, revision)
                    .putString(KEY_DIGEST, digest)
                    .putLong(KEY_MAX_VER, maxVersionCode)
                    .commit();
        }

        @Override
        public long getAcknowledgedVersionCode() {
            return mPrefs.getLong(KEY_ACK_VER, -1L);
        }

        @Override
        public long getIgnoredVersionCode() {
            return mPrefs.getLong(KEY_IGNORED_VER, -1L);
        }

        @Override
        public long getSnoozedVersionCode() {
            return mPrefs.getLong(KEY_SNOOZED_VER, -1L);
        }

        @Override
        public long getSnoozedUntil() {
            return mPrefs.getLong(KEY_SNOOZED_UNTIL, 0L);
        }

        @Override
        public boolean markPresented(long versionCode) {
            return mPrefs.edit()
                    .putLong(KEY_ACK_VER, versionCode)
                    .putLong(KEY_SNOOZED_VER, -1L)
                    .putLong(KEY_SNOOZED_UNTIL, 0L)
                    .commit();
        }

        @Override
        public boolean setIgnoredVersionCode(long versionCode) {
            return mPrefs.edit()
                    .putLong(KEY_IGNORED_VER, versionCode)
                    .putLong(KEY_SNOOZED_VER, -1L)
                    .putLong(KEY_SNOOZED_UNTIL, 0L)
                    .commit();
        }

        @Override
        public boolean setSnooze(long versionCode, long untilEpochMs) {
            return mPrefs.edit()
                    .putLong(KEY_SNOOZED_VER, versionCode)
                    .putLong(KEY_SNOOZED_UNTIL, untilEpochMs)
                    .commit();
        }
    }

    private HaokeUpdateStore() {
    }
}
