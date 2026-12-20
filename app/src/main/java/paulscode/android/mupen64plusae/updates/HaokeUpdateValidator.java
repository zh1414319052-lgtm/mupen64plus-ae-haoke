package paulscode.android.mupen64plusae.updates;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Cryptographic and contract validator for Haoke Android v1 signed update envelopes.
 * Verifies Ed25519 signature over exact decoded payload bytes before parsing JSON.
 */
public final class HaokeUpdateValidator {

    private static final Pattern HEX_SHA256 = Pattern.compile("^[0-9a-fA-F]{64}$");
    private static final Pattern STRICT_BASE64 = Pattern.compile("^(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?$");

    public static final class CheckContext {
        public final String applicationId;
        public final String channel;
        public final String softwareId;
        public final long installedVersionCode;
        public final String signingCertificateSha256;
        public final int deviceSdkInt;
        public final List<String> deviceAbis;
        public final long nowEpochMillis;
        public final long lastAcceptedRevision;
        public final String lastAcceptedDigest;
        public final long maxSeenVersionCode;

        public CheckContext(
                String applicationId,
                String channel,
                String softwareId,
                long installedVersionCode,
                String signingCertificateSha256,
                int deviceSdkInt,
                List<String> deviceAbis,
                long nowEpochMillis,
                long lastAcceptedRevision,
                String lastAcceptedDigest,
                long maxSeenVersionCode) {
            this.applicationId = applicationId;
            this.channel = channel;
            this.softwareId = softwareId;
            this.installedVersionCode = installedVersionCode;
            this.signingCertificateSha256 = signingCertificateSha256;
            this.deviceSdkInt = deviceSdkInt;
            this.deviceAbis = deviceAbis != null ? deviceAbis : Collections.emptyList();
            this.nowEpochMillis = nowEpochMillis;
            this.lastAcceptedRevision = lastAcceptedRevision;
            this.lastAcceptedDigest = lastAcceptedDigest;
            this.maxSeenVersionCode = maxSeenVersionCode;
        }
    }

    public static final class ReleaseInfo {
        public final String releaseId;
        public final String softwareId;
        public final long versionCode;
        public final String versionName;
        public final String publishedAt;
        public final String notesZh;
        public final String notesEn;
        public final String pageUrl;
        public final String apkSha256;
        public final String certificateSha256;
        public final long sizeBytes;
        public final int minSdk;
        public final List<String> abis;

        public ReleaseInfo(
                String releaseId,
                String softwareId,
                long versionCode,
                String versionName,
                String publishedAt,
                String notesZh,
                String notesEn,
                String pageUrl,
                String apkSha256,
                String certificateSha256,
                long sizeBytes,
                int minSdk,
                List<String> abis) {
            this.releaseId = releaseId;
            this.softwareId = softwareId;
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.publishedAt = publishedAt;
            this.notesZh = notesZh;
            this.notesEn = notesEn;
            this.pageUrl = pageUrl;
            this.apkSha256 = apkSha256;
            this.certificateSha256 = certificateSha256;
            this.sizeBytes = sizeBytes;
            this.minSdk = minSdk;
            this.abis = abis;
        }

        public String localizedNotes(boolean preferChinese) {
            if (preferChinese && notesZh != null && !notesZh.trim().isEmpty()) {
                return notesZh.trim();
            }
            if (notesEn != null && !notesEn.trim().isEmpty()) {
                return notesEn.trim();
            }
            return notesZh != null ? notesZh.trim() : "";
        }
    }

    public static final class ValidationResult {
        public enum Kind { PUBLISHED, NO_UPDATE, REJECTED }

        public final Kind kind;
        public final long revision;
        public final String businessDigest;
        public final long maxVersionCode;
        public final String statusOrReason;
        public final ReleaseInfo release;

        private ValidationResult(Kind kind, long revision, String businessDigest, long maxVersionCode,
                                 String statusOrReason, ReleaseInfo release) {
            this.kind = kind;
            this.revision = revision;
            this.businessDigest = businessDigest;
            this.maxVersionCode = maxVersionCode;
            this.statusOrReason = statusOrReason;
            this.release = release;
        }

        public static ValidationResult published(long revision, String digest, long maxVersionCode, ReleaseInfo rel) {
            return new ValidationResult(Kind.PUBLISHED, revision, digest, maxVersionCode, "published", rel);
        }

        public static ValidationResult noUpdate(long revision, String digest, long maxVersionCode, String status) {
            return new ValidationResult(Kind.NO_UPDATE, revision, digest, maxVersionCode, status, null);
        }

        public static ValidationResult rejected(String reason) {
            return new ValidationResult(Kind.REJECTED, -1L, null, 0L, reason, null);
        }
    }

    private final Map<String, String> mTrustedKeys;

    public HaokeUpdateValidator() {
        this(Collections.singletonMap(
                HaokeUpdateConstants.PINNED_KEY_ID,
                HaokeUpdateConstants.PINNED_PUBLIC_KEY_BASE64
        ));
    }

    public HaokeUpdateValidator(Map<String, String> trustedKeys) {
        this.mTrustedKeys = trustedKeys != null ? trustedKeys : Collections.emptyMap();
    }

    public ValidationResult validate(byte[] envelopeBytes, CheckContext ctx) {
        if (ctx == null || envelopeBytes == null || envelopeBytes.length == 0
                || envelopeBytes.length > HaokeUpdateConstants.MAX_ENVELOPE_BYTES) {
            return ValidationResult.rejected("envelope_size");
        }
        JSONObject envelope;
        try {
            envelope = new JSONObject(new String(envelopeBytes, StandardCharsets.UTF_8));
        } catch (JSONException e) {
            return ValidationResult.rejected("envelope_json");
        }

        String algorithm = envelope.optString("algorithm", "");
        String keyId = envelope.optString("keyId", "");
        String payloadB64 = envelope.optString("payload", "");
        String signatureB64 = envelope.optString("signature", "");

        if (!"Ed25519".equals(algorithm)) {
            return ValidationResult.rejected("unsupported_algorithm");
        }
        String pinnedKeyB64 = mTrustedKeys.get(keyId);
        if (pinnedKeyB64 == null) {
            return ValidationResult.rejected("unknown_key_id");
        }

        byte[] publicKeyBytes = decodeBase64Strict(pinnedKeyB64);
        byte[] payloadBytes = decodeBase64Strict(payloadB64);
        byte[] signatureBytes = decodeBase64Strict(signatureB64);
        if (publicKeyBytes == null || publicKeyBytes.length != 32) {
            return ValidationResult.rejected("invalid_pinned_key");
        }
        if (payloadBytes == null || payloadBytes.length == 0
                || payloadBytes.length > HaokeUpdateConstants.MAX_PAYLOAD_BYTES) {
            return ValidationResult.rejected("payload_size");
        }
        if (signatureBytes == null || signatureBytes.length != 64) {
            return ValidationResult.rejected("invalid_signature_b64");
        }

        // Verify signature strictly over the exact decoded payload bytes BEFORE interpreting JSON.
        if (!Ed25519Verifier.verify(publicKeyBytes, payloadBytes, signatureBytes)) {
            return ValidationResult.rejected("invalid_signature");
        }

        JSONObject payload;
        try {
            payload = new JSONObject(new String(payloadBytes, StandardCharsets.UTF_8));
        } catch (JSONException e) {
            return ValidationResult.rejected("payload_json");
        }

        if (payload.optInt("schemaVersion", -1) != 1) {
            return ValidationResult.rejected("schema_version");
        }
        if (!ctx.applicationId.equals(payload.optString("applicationId", ""))) {
            return ValidationResult.rejected("application_id_mismatch");
        }
        if (!ctx.channel.equals(payload.optString("channel", ""))) {
            return ValidationResult.rejected("channel_mismatch");
        }

        long revision = payload.optLong("revision", -1L);
        if (revision < 0L) {
            return ValidationResult.rejected("invalid_revision");
        }

        long issuedAt = parseUtcMillis(payload.optString("issuedAt", ""));
        long expiresAt = parseUtcMillis(payload.optString("expiresAt", ""));
        if (issuedAt < 0L) {
            return ValidationResult.rejected("invalid_issued_at");
        }
        if (expiresAt < 0L) {
            return ValidationResult.rejected("invalid_expires_at");
        }
        if (issuedAt > ctx.nowEpochMillis + HaokeUpdateConstants.MAX_FUTURE_SKEW_MILLIS) {
            return ValidationResult.rejected("issued_in_future");
        }
        if (expiresAt <= ctx.nowEpochMillis) {
            return ValidationResult.rejected("expired");
        }
        if (expiresAt <= issuedAt || (expiresAt - issuedAt) > HaokeUpdateConstants.MAX_VALIDITY_MILLIS) {
            return ValidationResult.rejected("invalid_validity_window");
        }

        // Compute canonical digest over business fields (excluding hourly-renewed issuedAt/expiresAt)
        String businessDigest = computeBusinessDigest(payload);
        if (businessDigest == null) {
            return ValidationResult.rejected("digest_error");
        }

        if (ctx.lastAcceptedRevision >= 0L) {
            if (revision < ctx.lastAcceptedRevision) {
                return ValidationResult.rejected("revision_rollback");
            }
            if (revision == ctx.lastAcceptedRevision
                    && ctx.lastAcceptedDigest != null
                    && !ctx.lastAcceptedDigest.equals(businessDigest)) {
                return ValidationResult.rejected("revision_digest_changed");
            }
        }

        String status = payload.optString("status", "");
        boolean hasRelease = !payload.isNull("release") && payload.optJSONObject("release") != null;

        if ("none".equals(status) || "withdrawn".equals(status)) {
            if (hasRelease || !payload.isNull("release")) {
                return ValidationResult.rejected("unexpected_release_payload");
            }
            if ("none".equals(status) && revision != 0L) {
                return ValidationResult.rejected("invalid_none_revision");
            }
            if ("withdrawn".equals(status) && revision <= 0L) {
                return ValidationResult.rejected("invalid_withdrawn_revision");
            }
            return ValidationResult.noUpdate(revision, businessDigest, ctx.maxSeenVersionCode, status);
        }

        if (!"published".equals(status)) {
            return ValidationResult.rejected("unknown_status");
        }
        if (revision <= 0L || !hasRelease) {
            return ValidationResult.rejected("missing_release");
        }

        JSONObject relObj = payload.optJSONObject("release");
        return validateRelease(relObj, revision, businessDigest, issuedAt, ctx);
    }

    private ValidationResult validateRelease(
            JSONObject relObj,
            long revision,
            String businessDigest,
            long issuedAt,
            CheckContext ctx) {
        String releaseId = relObj.optString("releaseId", "");
        String softwareId = relObj.optString("softwareId", "");
        long versionCode = relObj.optLong("versionCode", -1L);
        String versionName = relObj.optString("versionName", "");
        String publishedAt = relObj.optString("publishedAt", "");

        if (releaseId.trim().isEmpty() || versionCode <= 0L || versionName.trim().isEmpty()) {
            return ValidationResult.rejected("invalid_release");
        }
        if (!ctx.softwareId.equals(softwareId)) {
            return ValidationResult.rejected("software_id_mismatch");
        }
        if (!publishedAt.isEmpty()) {
            long pubMs = parseUtcMillis(publishedAt);
            if (pubMs < 0L || pubMs > issuedAt + HaokeUpdateConstants.MAX_FUTURE_SKEW_MILLIS) {
                return ValidationResult.rejected("invalid_published_at");
            }
        }

        String certSha = relObj.optString("certificateSha256",
                relObj.optString("signingCertificateSha256", ""));
        if (ctx.signingCertificateSha256 == null || ctx.signingCertificateSha256.isEmpty()
                || !certSha.equalsIgnoreCase(ctx.signingCertificateSha256)) {
            return ValidationResult.rejected("certificate_mismatch");
        }

        String apkSha = relObj.optString("apkSha256", relObj.optString("sha256", ""));
        long sizeBytes = relObj.optLong("sizeBytes", -1L);
        if (sizeBytes <= 0L || !HEX_SHA256.matcher(apkSha).matches()) {
            return ValidationResult.rejected("invalid_artifact_metadata");
        }

        String pageUrl = relObj.optString("pageUrl", relObj.optString("versionPageUrl", ""));
        if (!isValidHaokePageUrl(pageUrl, ctx.softwareId)) {
            return ValidationResult.rejected("invalid_version_page_url");
        }

        int minSdk = relObj.optInt("minSdk", 28);
        if (minSdk > ctx.deviceSdkInt) {
            return ValidationResult.rejected("incompatible_sdk");
        }

        List<String> abis = new ArrayList<>();
        JSONArray abiArr = relObj.optJSONArray("abis");
        if (abiArr == null) {
            abiArr = relObj.optJSONArray("supportedAbis");
        }
        if (abiArr != null) {
            for (int i = 0; i < abiArr.length(); i++) {
                String a = abiArr.optString(i, "");
                if (!a.isEmpty()) {
                    abis.add(a);
                }
            }
        }
        if (!abis.isEmpty() && !ctx.deviceAbis.isEmpty()) {
            boolean matchedAbi = false;
            for (String devAbi : ctx.deviceAbis) {
                if (abis.contains(devAbi)) {
                    matchedAbi = true;
                    break;
                }
            }
            if (!matchedAbi) {
                return ValidationResult.rejected("incompatible_abi");
            }
        }

        if (versionCode < ctx.maxSeenVersionCode) {
            return ValidationResult.rejected("version_rollback");
        }

        JSONObject notesObj = relObj.optJSONObject("notes");
        if (notesObj == null) {
            notesObj = relObj.optJSONObject("releaseNotes");
        }
        String notesZh = notesObj != null ? notesObj.optString("zh", "") : "";
        String notesEn = notesObj != null ? notesObj.optString("en", "") : "";

        long newMaxVersion = Math.max(ctx.maxSeenVersionCode, versionCode);
        if (versionCode <= ctx.installedVersionCode) {
            return ValidationResult.noUpdate(revision, businessDigest, newMaxVersion, "up_to_date");
        }

        ReleaseInfo info = new ReleaseInfo(
                releaseId,
                softwareId,
                versionCode,
                versionName,
                publishedAt,
                notesZh,
                notesEn,
                pageUrl,
                apkSha.toLowerCase(Locale.ROOT),
                certSha.toLowerCase(Locale.ROOT),
                sizeBytes,
                minSdk,
                Collections.unmodifiableList(abis)
        );
        return ValidationResult.published(revision, businessDigest, newMaxVersion, info);
    }

    public static boolean isValidHaokePageUrl(String url, String softwareId) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            String path = uri.getPath();
            if (scheme == null || !scheme.equalsIgnoreCase("https")) {
                return false;
            }
            if (host == null) {
                return false;
            }
            String lowerHost = host.toLowerCase(Locale.ROOT);
            if (!"haoke.org".equals(lowerHost) && !"www.haoke.org".equals(lowerHost)) {
                return false;
            }
            if (uri.getPort() != -1 || uri.getUserInfo() != null) {
                return false;
            }
            if (path == null || !path.startsWith("/software/" + softwareId + "/releases/")) {
                return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static byte[] decodeBase64Strict(String value) {
        if (value == null || value.isEmpty() || !STRICT_BASE64.matcher(value).matches()) {
            return null;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(value);
            if (!Base64.getEncoder().encodeToString(decoded).equals(value)) {
                return null;
            }
            return decoded;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return "";
        }
    }

    private static long parseUtcMillis(String iso) {
        if (iso == null || iso.isEmpty() || !iso.endsWith("Z")) {
            return -1L;
        }
        try {
            return Instant.parse(iso).toEpochMilli();
        } catch (Exception e) {
            return -1L;
        }
    }

    private static String computeBusinessDigest(JSONObject payload) {
        try {
            String canonical = canonicalJson(payload, true);
            return sha256Hex(canonical.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    private static String canonicalJson(Object value, boolean isRootPayload) throws JSONException {
        if (value == null || value == JSONObject.NULL) {
            return "null";
        }
        if (value instanceof JSONObject) {
            JSONObject obj = (JSONObject) value;
            TreeMap<String, Object> sorted = new TreeMap<>();
            JSONArray names = obj.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String key = names.getString(i);
                    if (isRootPayload && ("issuedAt".equals(key) || "expiresAt".equals(key))) {
                        continue;
                    }
                    sorted.put(key, obj.get(key));
                }
            }
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, Object> entry : sorted.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append(JSONObject.quote(entry.getKey())).append(':').append(canonicalJson(entry.getValue(), false));
            }
            sb.append('}');
            return sb.toString();
        }
        if (value instanceof JSONArray) {
            JSONArray arr = (JSONArray) value;
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < arr.length(); i++) {
                if (i > 0) sb.append(',');
                sb.append(canonicalJson(arr.get(i), false));
            }
            sb.append(']');
            return sb.toString();
        }
        if (value instanceof String) {
            return JSONObject.quote((String) value);
        }
        return String.valueOf(value);
    }
}
