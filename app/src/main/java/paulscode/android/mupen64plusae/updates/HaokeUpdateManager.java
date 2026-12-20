package paulscode.android.mupen64plusae.updates;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.appcompat.app.AlertDialog;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.HttpsURLConnection;

import paulscode.android.mupen64plusae.BuildConfig;
import paulscode.android.mupen64plusae.R;
import paulscode.android.mupen64plusae.util.N64ChineseTitles;
import paulscode.android.mupen64plusae.util.Notifier;

/**
 * Lifecycle-aware single-flight controller for Haoke Android v1 signed update notifications.
 * - Never auto-downloads or installs APKs.
 * - Never interrupts gameplay; runs only when GalleryActivity is settled in foreground.
 * - Enforces 1-minute debounce, max 2 bounded foreground retries (1m, 5m), strict Ed25519 verification,
 *   and synchronous persistence at the dialog presentation boundary.
 */
public final class HaokeUpdateManager {

    private static final String TAG = "HaokeUpdateManager";

    private final Context mAppContext;
    private final String mApplicationId;
    private final String mChannel;
    private final long mInstalledVersionCode;
    private final String mCertSha256;
    private final HaokeUpdateValidator mValidator;
    private final HaokeUpdateStore.Persistence mStore;
    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean mInFlight = new AtomicBoolean(false);
    private final AtomicInteger mGeneration = new AtomicInteger(0);

    private WeakReference<Activity> mForegroundActivity = new WeakReference<>(null);
    private boolean mForegroundActive = false;
    private int mRetriesUsed = 0;
    private Runnable mPendingRetry = null;
    private AlertDialog mActiveDialog = null;

    public HaokeUpdateManager(Context context) {
        mAppContext = context.getApplicationContext();
        mApplicationId = mAppContext.getPackageName();
        mChannel = BuildConfig.DEBUG ? "qa" : "stable";
        mInstalledVersionCode = resolveInstalledVersionCode(mAppContext);
        mCertSha256 = resolveSigningCertSha256(mAppContext);
        mValidator = new HaokeUpdateValidator();
        mStore = new HaokeUpdateStore.SharedPrefsPersistence(
                mAppContext,
                HaokeUpdateConstants.SOFTWARE_ID + "|" + mApplicationId + "|" + mChannel + "|" + mCertSha256
        );
    }

    public void onForegroundResumed(Activity activity) {
        mForegroundActivity = new WeakReference<>(activity);
        mForegroundActive = true;
        int gen = mGeneration.incrementAndGet();
        mMainHandler.postDelayed(() -> {
            if (mForegroundActive && mGeneration.get() == gen) {
                checkAsync(false, gen);
            }
        }, 1200L);
    }

    public void onForegroundPaused() {
        mForegroundActive = false;
        mGeneration.incrementAndGet();
        cancelRetry();
        dismissDialogSafely();
    }

    public void onDestroy() {
        onForegroundPaused();
        mExecutor.shutdownNow();
    }

    public void checkManually(Activity activity) {
        mForegroundActivity = new WeakReference<>(activity);
        mForegroundActive = true;
        cancelRetry();
        int gen = mGeneration.incrementAndGet();
        Notifier.showToast(activity, R.string.haokeUpdate_checking);
        checkAsync(true, gen);
    }

    private void checkAsync(boolean manual, int generation) {
        if (!mInFlight.compareAndSet(false, true)) {
            return;
        }
        mExecutor.execute(() -> {
            try {
                long now = System.currentTimeMillis();
                if (!manual) {
                    long elapsed = now - mStore.getLastCheckAt();
                    if (elapsed >= 0L && elapsed < HaokeUpdateConstants.DEBOUNCE_MILLIS) {
                        return;
                    }
                }
                if (mCertSha256.isEmpty()) {
                    postManualError(manual, generation);
                    return;
                }
                if (!mForegroundActive || mGeneration.get() != generation) {
                    return;
                }

                byte[] envelopeBytes = fetchEnvelopeBytes();
                if (envelopeBytes == null) {
                    handleFailure(manual, generation);
                    return;
                }

                HaokeUpdateValidator.CheckContext ctx = new HaokeUpdateValidator.CheckContext(
                        mApplicationId,
                        mChannel,
                        HaokeUpdateConstants.SOFTWARE_ID,
                        mInstalledVersionCode,
                        mCertSha256,
                        Build.VERSION.SDK_INT,
                        Arrays.asList(Build.SUPPORTED_ABIS),
                        System.currentTimeMillis(),
                        mStore.getLastAcceptedRevision(),
                        mStore.getLastAcceptedDigest(),
                        mStore.getMaxSeenVersionCode()
                );

                HaokeUpdateValidator.ValidationResult result = mValidator.validate(envelopeBytes, ctx);
                if (!mForegroundActive || mGeneration.get() != generation) {
                    return;
                }

                if (result.kind == HaokeUpdateValidator.ValidationResult.Kind.REJECTED) {
                    Log.w(TAG, "Update envelope rejected: " + result.statusOrReason);
                    handleFailure(manual, generation);
                    return;
                }

                mRetriesUsed = 0;
                cancelRetry();
                mStore.setLastCheckAt(now);
                mStore.saveCheckpoint(result.revision, result.businessDigest, result.maxVersionCode);

                if (result.kind == HaokeUpdateValidator.ValidationResult.Kind.NO_UPDATE) {
                    if (manual) {
                        mMainHandler.post(() -> {
                            Activity act = getValidForegroundActivity(generation);
                            if (act != null) {
                                Notifier.showToast(act, R.string.haokeUpdate_upToDate);
                            }
                        });
                    }
                    return;
                }

                final HaokeUpdateValidator.ReleaseInfo rel = result.release;
                final long presentNow = System.currentTimeMillis();
                if (manual || HaokeUpdateStore.PromptPolicy.shouldAutoPresent(mStore, rel.versionCode, presentNow)) {
                    mMainHandler.post(() -> presentAtUiBoundary(rel, manual, generation));
                }
            } catch (Exception e) {
                Log.w(TAG, "Update check error: " + e.getMessage());
                handleFailure(manual, generation);
            } finally {
                mInFlight.set(false);
            }
        });
    }

    private void presentAtUiBoundary(HaokeUpdateValidator.ReleaseInfo rel, boolean manual, int generation) {
        Activity act = getValidForegroundActivity(generation);
        if (act == null || rel == null) {
            return;
        }
        if (!manual && !HaokeUpdateStore.PromptPolicy.shouldAutoPresent(mStore, rel.versionCode, System.currentTimeMillis())) {
            return;
        }
        // Persist acknowledgement synchronously at the actual UI presentation boundary (fail closed).
        if (!mStore.markPresented(rel.versionCode)) {
            return;
        }

        dismissDialogSafely();
        boolean preferChinese = N64ChineseTitles.isChineseUi(act);
        String notes = rel.localizedNotes(preferChinese);
        StringBuilder msg = new StringBuilder();
        msg.append(act.getString(R.string.haokeUpdate_versionLine, rel.versionName));
        if (!notes.isEmpty()) {
            msg.append("\n\n").append(notes);
        }

        mActiveDialog = new AlertDialog.Builder(act)
                .setTitle(R.string.haokeUpdate_dialogTitle)
                .setMessage(msg.toString())
                .setPositiveButton(R.string.haokeUpdate_actionOpenPage, (d, w) -> {
                    if (HaokeUpdateValidator.isValidHaokePageUrl(rel.pageUrl, HaokeUpdateConstants.SOFTWARE_ID)) {
                        try {
                            Intent viewIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(rel.pageUrl));
                            viewIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            act.startActivity(viewIntent);
                        } catch (Exception ex) {
                            Notifier.showToast(act, R.string.haokeUpdate_openFailed);
                        }
                    }
                })
                .setNeutralButton(R.string.haokeUpdate_actionLater, (d, w) ->
                        mStore.setSnooze(rel.versionCode, System.currentTimeMillis() + HaokeUpdateConstants.SNOOZE_LATER_MILLIS))
                .setNegativeButton(R.string.haokeUpdate_actionIgnore, (d, w) ->
                        mStore.setIgnoredVersionCode(rel.versionCode))
                .show();
    }

    private void handleFailure(boolean manual, int generation) {
        if (manual) {
            postManualError(true, generation);
        } else {
            scheduleBoundedRetry(generation);
        }
    }

    private void postManualError(boolean manual, int generation) {
        if (!manual) {
            return;
        }
        mMainHandler.post(() -> {
            Activity act = getValidForegroundActivity(generation);
            if (act != null) {
                Notifier.showToast(act, R.string.haokeUpdate_checkFailed);
            }
        });
    }

    private void scheduleBoundedRetry(int generation) {
        mMainHandler.post(() -> {
            if (!mForegroundActive || mGeneration.get() != generation || mRetriesUsed >= 2) {
                return;
            }
            long delay = (mRetriesUsed == 0)
                    ? HaokeUpdateConstants.RETRY_DELAY_1_MILLIS
                    : HaokeUpdateConstants.RETRY_DELAY_2_MILLIS;
            mRetriesUsed++;
            cancelRetry();
            mPendingRetry = () -> {
                if (mForegroundActive && mGeneration.get() == generation) {
                    checkAsync(false, generation);
                }
            };
            mMainHandler.postDelayed(mPendingRetry, delay);
        });
    }

    private void cancelRetry() {
        if (mPendingRetry != null) {
            mMainHandler.removeCallbacks(mPendingRetry);
            mPendingRetry = null;
        }
    }

    private void dismissDialogSafely() {
        if (mActiveDialog != null) {
            try {
                if (mActiveDialog.isShowing()) {
                    mActiveDialog.dismiss();
                }
            } catch (Exception ignored) {
            }
            mActiveDialog = null;
        }
    }

    private Activity getValidForegroundActivity(int generation) {
        if (!mForegroundActive || mGeneration.get() != generation) {
            return null;
        }
        Activity act = mForegroundActivity.get();
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            return null;
        }
        return act;
    }

    private byte[] fetchEnvelopeBytes() throws IOException {
        String urlStr = "https://" + HaokeUpdateConstants.FEED_HOST
                + "/api/client-updates/v1/" + mApplicationId + "/" + mChannel;
        URL url = new URL(urlStr);
        HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
        try {
            conn.setRequestMethod("GET");
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setConnectTimeout(HaokeUpdateConstants.HTTP_TIMEOUT_MS);
            conn.setReadTimeout(HaokeUpdateConstants.HTTP_TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Cache-Control", "no-store");

            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                return null;
            }
            long contentLength = conn.getContentLengthLong();
            if (contentLength > HaokeUpdateConstants.MAX_ENVELOPE_BYTES) {
                return null;
            }
            try (InputStream is = conn.getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int total = 0;
                int n;
                while ((n = is.read(buf)) != -1) {
                    total += n;
                    if (total > HaokeUpdateConstants.MAX_ENVELOPE_BYTES) {
                        return null;
                    }
                    out.write(buf, 0, n);
                }
                return out.toByteArray();
            }
        } finally {
            conn.disconnect();
        }
    }

    public static long resolveInstalledVersionCode(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.getLongVersionCode();
        } catch (Exception e) {
            return BuildConfig.VERSION_CODE;
        }
    }

    public static String resolveSigningCertSha256(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(
                    context.getPackageName(),
                    PackageManager.GET_SIGNING_CERTIFICATES
            );
            SigningInfo signingInfo = info.signingInfo;
            if (signingInfo == null) {
                return "";
            }
            Signature[] signers = signingInfo.getApkContentsSigners();
            if (signers == null || signers.length == 0) {
                signers = signingInfo.getSigningCertificateHistory();
            }
            if (signers == null || signers.length == 0) {
                return "";
            }
            return HaokeUpdateValidator.sha256Hex(signers[0].toByteArray());
        } catch (Exception e) {
            return "";
        }
    }
}
