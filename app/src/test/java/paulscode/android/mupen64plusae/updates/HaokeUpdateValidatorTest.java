package paulscode.android.mupen64plusae.updates;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class HaokeUpdateValidatorTest {

    private static byte[] hex(String s) {
        int len = s.length();
        byte[] out = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            out[i / 2] = (byte) Integer.parseInt(s.substring(i, i + 2), 16);
        }
        return out;
    }

    private static final class MemoryStore implements HaokeUpdateStore.Persistence {
        long lastCheck;
        long rev = -1L;
        String digest;
        long maxVer;
        long ackVer = -1L;
        long ignoredVer = -1L;
        long snoozedVer = -1L;
        long snoozedUntil = 0L;

        @Override public long getLastCheckAt() { return lastCheck; }
        @Override public boolean setLastCheckAt(long epochMs) { lastCheck = epochMs; return true; }
        @Override public long getLastAcceptedRevision() { return rev; }
        @Override public String getLastAcceptedDigest() { return digest; }
        @Override public long getMaxSeenVersionCode() { return maxVer; }
        @Override public boolean saveCheckpoint(long r, String d, long m) { rev = r; digest = d; maxVer = m; return true; }
        @Override public long getAcknowledgedVersionCode() { return ackVer; }
        @Override public long getIgnoredVersionCode() { return ignoredVer; }
        @Override public long getSnoozedVersionCode() { return snoozedVer; }
        @Override public long getSnoozedUntil() { return snoozedUntil; }
        @Override public boolean markPresented(long v) { ackVer = v; snoozedVer = -1L; snoozedUntil = 0L; return true; }
        @Override public boolean setIgnoredVersionCode(long v) { ignoredVer = v; snoozedVer = -1L; snoozedUntil = 0L; return true; }
        @Override public boolean setSnooze(long v, long u) { snoozedVer = v; snoozedUntil = u; return true; }
    }

    private static byte[] signEnvelope(KeyPair kp, String keyId, String payloadJson) throws Exception {
        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);
        Signature sig = Signature.getInstance("Ed25519");
        sig.initSign(kp.getPrivate());
        sig.update(payloadBytes);
        byte[] sigBytes = sig.sign();
        String env = "{\"algorithm\":\"Ed25519\",\"keyId\":\"" + keyId
                + "\",\"payload\":\"" + Base64.getEncoder().encodeToString(payloadBytes)
                + "\",\"signature\":\"" + Base64.getEncoder().encodeToString(sigBytes) + "\"}";
        return env.getBytes(StandardCharsets.UTF_8);
    }

    private static String rawPublicKeyBase64(KeyPair kp) {
        byte[] x509 = kp.getPublic().getEncoded();
        byte[] raw = Arrays.copyOfRange(x509, x509.length - 32, x509.length);
        return Base64.getEncoder().encodeToString(raw);
    }

    @Test
    public void ed25519Rfc8032VectorsAndNonCanonicalS() {
        byte[] pub1 = hex("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a");
        byte[] sig1 = hex("e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155"
                + "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b");
        assertTrue(Ed25519Verifier.verify(pub1, new byte[0], sig1));
        assertFalse(Ed25519Verifier.verify(pub1, new byte[] { 1 }, sig1));

        byte[] badS = Arrays.copyOf(sig1, sig1.length);
        for (int i = 32; i < 64; i++) badS[i] = (byte) 0xFF;
        assertFalse(Ed25519Verifier.verify(pub1, new byte[0], badS));

        byte[] pinned = Base64.getDecoder().decode(HaokeUpdateConstants.PINNED_PUBLIC_KEY_BASE64);
        assertEquals(32, pinned.length);
    }

    @Test
    public void verifiesValidPublishedAndAllowsHourlyRenewalButRejectsTampering() throws Exception {
        KeyPair kp = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String keyId = "test-key-1";
        HaokeUpdateValidator validator = new HaokeUpdateValidator(
                Collections.singletonMap(keyId, rawPublicKeyBase64(kp)));

        String cert = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        String apkHash = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
        long now = Instant.parse("2026-12-20T12:00:00.000Z").toEpochMilli();

        String payload1 = "{"
                + "\"schemaVersion\":1,"
                + "\"applicationId\":\"org.mupen64plusae.v3.alpha\","
                + "\"channel\":\"stable\","
                + "\"revision\":1,"
                + "\"issuedAt\":\"2026-12-20T11:00:00.000Z\","
                + "\"expiresAt\":\"2026-12-21T11:00:00.000Z\","
                + "\"status\":\"published\","
                + "\"release\":{"
                + "\"releaseId\":\"mupen-3-0-249-haoke-4\","
                + "\"softwareId\":\"17206ee05ed71169\","
                + "\"versionCode\":253,"
                + "\"versionName\":\"3.0.249-haoke.4\","
                + "\"publishedAt\":\"2026-12-20T10:30:00.000Z\","
                + "\"notes\":{\"zh\":\"中文更新日志\",\"en\":\"English notes\"},"
                + "\"pageUrl\":\"https://haoke.org/software/17206ee05ed71169/releases/mupen-3-0-249-haoke-4\","
                + "\"apkSha256\":\"" + apkHash + "\","
                + "\"certificateSha256\":\"" + cert + "\","
                + "\"sizeBytes\":52000000,"
                + "\"minSdk\":28,"
                + "\"abis\":[\"arm64-v8a\",\"armeabi-v7a\"]"
                + "}}";

        HaokeUpdateValidator.CheckContext ctx = new HaokeUpdateValidator.CheckContext(
                "org.mupen64plusae.v3.alpha", "stable", "17206ee05ed71169",
                252, cert, 34, Arrays.asList("arm64-v8a"), now, -1L, null, 0L);

        HaokeUpdateValidator.ValidationResult r1 = validator.validate(signEnvelope(kp, keyId, payload1), ctx);
        assertEquals(HaokeUpdateValidator.ValidationResult.Kind.PUBLISHED, r1.kind);
        assertNotNull(r1.release);
        assertEquals(253L, r1.release.versionCode);
        assertEquals("中文更新日志", r1.release.localizedNotes(true));

        // Hourly renewal with updated issuedAt/expiresAt at same revision MUST pass
        String payloadRenewed = payload1
                .replace("2026-12-20T11:00:00.000Z", "2026-12-20T12:00:00.000Z")
                .replace("2026-12-21T11:00:00.000Z", "2026-12-21T12:00:00.000Z");
        HaokeUpdateValidator.CheckContext ctxAfter = new HaokeUpdateValidator.CheckContext(
                "org.mupen64plusae.v3.alpha", "stable", "17206ee05ed71169",
                252, cert, 34, Arrays.asList("arm64-v8a"), now, r1.revision, r1.businessDigest, r1.maxVersionCode);
        HaokeUpdateValidator.ValidationResult rRenew = validator.validate(signEnvelope(kp, keyId, payloadRenewed), ctxAfter);
        assertEquals(HaokeUpdateValidator.ValidationResult.Kind.PUBLISHED, rRenew.kind);

        // Same revision with altered notes MUST be rejected as revision_digest_changed
        String payloadAltered = payload1.replace("中文更新日志", "篡改内容");
        HaokeUpdateValidator.ValidationResult rAltered = validator.validate(signEnvelope(kp, keyId, payloadAltered), ctxAfter);
        assertEquals(HaokeUpdateValidator.ValidationResult.Kind.REJECTED, rAltered.kind);
        assertEquals("revision_digest_changed", rAltered.statusOrReason);

        // Wrong product / channel / certificate MUST be rejected
        HaokeUpdateValidator.CheckContext wrongApp = new HaokeUpdateValidator.CheckContext(
                "com.other.app", "stable", "17206ee05ed71169",
                252, cert, 34, Arrays.asList("arm64-v8a"), now, -1L, null, 0L);
        assertEquals("application_id_mismatch",
                validator.validate(signEnvelope(kp, keyId, payload1), wrongApp).statusOrReason);

        HaokeUpdateValidator.CheckContext wrongChannel = new HaokeUpdateValidator.CheckContext(
                "org.mupen64plusae.v3.alpha", "qa", "17206ee05ed71169",
                252, cert, 34, Arrays.asList("arm64-v8a"), now, -1L, null, 0L);
        assertEquals("channel_mismatch",
                validator.validate(signEnvelope(kp, keyId, payload1), wrongChannel).statusOrReason);

        HaokeUpdateValidator.CheckContext wrongCert = new HaokeUpdateValidator.CheckContext(
                "org.mupen64plusae.v3.alpha", "stable", "17206ee05ed71169",
                252, "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc",
                34, Arrays.asList("arm64-v8a"), now, -1L, null, 0L);
        assertEquals("certificate_mismatch",
                validator.validate(signEnvelope(kp, keyId, payload1), wrongCert).statusOrReason);

        // Expired envelope MUST be rejected
        long afterExpiry = Instant.parse("2026-12-22T00:00:00.000Z").toEpochMilli();
        HaokeUpdateValidator.CheckContext expiredCtx = new HaokeUpdateValidator.CheckContext(
                "org.mupen64plusae.v3.alpha", "stable", "17206ee05ed71169",
                252, cert, 34, Arrays.asList("arm64-v8a"), afterExpiry, -1L, null, 0L);
        assertEquals("expired",
                validator.validate(signEnvelope(kp, keyId, payload1), expiredCtx).statusOrReason);

        // Signed none state MUST succeed as NO_UPDATE
        String nonePayload = "{"
                + "\"schemaVersion\":1,"
                + "\"applicationId\":\"org.mupen64plusae.v3.alpha\","
                + "\"channel\":\"stable\","
                + "\"revision\":0,"
                + "\"issuedAt\":\"2026-12-20T11:00:00.000Z\","
                + "\"expiresAt\":\"2026-12-21T11:00:00.000Z\","
                + "\"status\":\"none\","
                + "\"release\":null}";
        HaokeUpdateValidator.ValidationResult rNone = validator.validate(signEnvelope(kp, keyId, nonePayload), ctx);
        assertEquals(HaokeUpdateValidator.ValidationResult.Kind.NO_UPDATE, rNone.kind);
        assertEquals("none", rNone.statusOrReason);
    }

    @Test
    public void promptPolicyHandlesAcknowledgeSnoozeIgnoreAndNewerVersion() {
        MemoryStore store = new MemoryStore();
        long t0 = 1_700_000_000_000L;
        assertTrue(HaokeUpdateStore.PromptPolicy.shouldAutoPresent(store, 253L, t0));

        // After presentation, same version is acknowledged across restart
        store.markPresented(253L);
        assertFalse(HaokeUpdateStore.PromptPolicy.shouldAutoPresent(store, 253L, t0 + 10_000L));
        // Newer version remains eligible
        assertTrue(HaokeUpdateStore.PromptPolicy.shouldAutoPresent(store, 254L, t0 + 10_000L));

        // Explicit Later snoozes for 24h, then re-arms
        store.setSnooze(253L, t0 + HaokeUpdateConstants.SNOOZE_LATER_MILLIS);
        assertFalse(HaokeUpdateStore.PromptPolicy.shouldAutoPresent(store, 253L, t0 + 3600_000L));
        assertTrue(HaokeUpdateStore.PromptPolicy.shouldAutoPresent(store, 253L, t0 + HaokeUpdateConstants.SNOOZE_LATER_MILLIS + 1L));

        // Ignore suppresses permanently for that version only
        store.setIgnoredVersionCode(253L);
        assertFalse(HaokeUpdateStore.PromptPolicy.shouldAutoPresent(store, 253L, t0 + 100L * HaokeUpdateConstants.SNOOZE_LATER_MILLIS));
        assertTrue(HaokeUpdateStore.PromptPolicy.shouldAutoPresent(store, 254L, t0 + 100L * HaokeUpdateConstants.SNOOZE_LATER_MILLIS));
    }

    @Test
    public void realLiveServerEnvelopeVerifiesPinnedEd25519KeyAndBlocksCrossProductReplay() {
        // Real signed envelope issued by https://www.haoke.org for another product (Symphony).
        // Proves exact-byte Ed25519 interoperability with the pinned production key AND cross-product isolation.
        String liveEnvelope = "{\"algorithm\":\"Ed25519\",\"keyId\":\"haoke-updates-000ef7a45a5a58d5\","
                + "\"payload\":\"eyJzY2hlbWFWZXJzaW9uIjoxLCJhcHBsaWNhdGlvbklkIjoiaW8uZ2l0aHViLnp5cm91Z2Uuc3ltcGhvbnkuaGFva2UiLCJjaGFubmVsIjoic3RhYmxlIiwicmV2aXNpb24iOjEsImlzc3VlZEF0IjoiMjAyNi0xMi0yMFQwMTo0NDoyOC4xNDNaIiwiZXhwaXJlc0F0IjoiMjAyNi0xMi0yMVQwMTo0NDoyOC4xNDNaIiwic3RhdHVzIjoicHVibGlzaGVkIiwicmVsZWFzZSI6eyJyZWxlYXNlSWQiOiJzeW1waG9ueS0yMDI0LTEyLTExNS1oYW9rZS0zIiwic29mdHdhcmVJZCI6IjdmMzA1OTEyMTlhNmRlZjkiLCJ2ZXJzaW9uQ29kZSI6MTE4LCJ2ZXJzaW9uTmFtZSI6IjIwMjQuMTIuMTE1LWhhb2tlLjMiLCJwdWJsaXNoZWRBdCI6IjIwMjYtMTItMjBUMDE6NDQ6MjguMTQzWiIsIm5vdGVzIjp7InpoIjoi5rWp56eR5LyY5YyW5q2j5byP54mIIDIwMjQuMTIuMTE1LWhhb2tlLjPvvJpcbjEuIOWFqOaWsOOAjOaZqOmbvua4hemjjsK35p+U5ZKM546J55+z77yIU29mdCBTYWdlIE1pc3TvvInjgI3mtYXmt7HoibLnlYzpnaLkuI7lkIzpo47moLzoh6rpgILlupTlm77moIfvvIzkvJjljJbmrYzmm7LliJfooajliIbnu4TljaHniYfjgIHliqjmgIHmkq3mlL7lnYfooaHmnaHjgIHmgqzmta7ov7fkvaDmkq3mlL7mnaHjgIHmraPlnKjmkq3mlL7pobXjgIHmkJzntKLkuI7orr7nva7kuqTkupLvvJvnp7vpmaTorr7nva7pobXotKHnjK7mqKrluYXjgIJcbjIuIOWujOaVtOS4reiLseaWh+S4juezu+e7n+mmlumAieivreiogOmAgumFje+8iDMwMyDor43mnaHkuIDoh7TmoKHpqozvvInvvIzkuK3mlofns7vnu5/mmL7npLrjgIzkuqTlk43kuZDpn7PkuZDmkq3mlL7lmajjgI3vvJvph43mnoTor43mnaHlj43luo/liJfljJbkuLogTWFw77yM5L+u5aSN55yf5py65Ya35ZCv5YqoIERFWCDlr4TlrZjlmajmoKHpqozltKnmuoPjgIJcbjMuIOaWsOWinuS4juWinuW8uu+8muiHqueEtuaVsOWtl+aOkuW6j+OAgU0zVS9MUkMg5aSa57yW56CB77yIVVRGLTggQk9NIC8gR0IxODAzMO+8ieS4juWQjOatpeatjOivjeWunuaXtuWBj+enu+OAgeeyvuWHhi/mqKHns4rmkJzntKLkv67lpI3jgIHlhoXnva7lnYfooaHlmajkuI7kvY7pn7Plop7lvLrjgIFBLUIg5aSN6K+744CB6ZW/6Z+z6aKR6L+b5bqm6K6w5b+G44CB5pyA6L+RL+acgOW4uOaSreaUvuOAgUpTT04g5aSH5Lu95oGi5aSN44CBU0FGIOWuieWFqOWIoOatjOWPiiA0w5cxIOahjOmdouW+ruS7tuOAglxuNC4g56e76Zmk5pyq6ZmE5bim5byA5rqQ6K645Y+v55qEIFByb2R1Y3QgU2FucyDlrZfkvZPvvIjmlLnnlKjns7vnu5/pu5jorqTlrZfkvZPvvInvvIzlhoXnva7mtannp5EgRWQyNTUxOSDnrb7lkI3mm7TmlrDmo4Dmn6XkuI7jgIzlvIDmupDorrjlj6/kuI7kv67mlLnor7TmmI7jgI3pobXvvJvni6znq4vljIXlkI3kuI7kuIrmuLjljp/niYjlhbHlrZjkuI3opobnm5bmlbDmja7jgIIiLCJlbiI6Ikhhb2tlIE9wdGltaXplZCBSZWxlYXNlIDIwMjQuMTIuMTE1LWhhb2tlLjM6XG4xLiBOZXcgU29mdCBTYWdlIE1pc3QgbGlnaHQgJiBkYXJrIFVJIHdpdGggbWF0Y2hpbmcgYWRhcHRpdmUgaWNvbiBhY3Jvc3MgU29uZ3MsIE5vdyBQbGF5aW5nLCBMeXJpY3MsIFNlYXJjaCwgU2V0dGluZ3MsIGRpYWxvZ3MsIGFuZCBtZW51czsgcmVtb3ZlZCBTZXR0aW5ncyBjb250cmlidXRpbmcgYmFubmVyLlxuMi4gRnVsbCBTaW1wbGlmaWVkIENoaW5lc2UgLyBFbmdsaXNoIGxvY2FsaXphdGlvbiAoMzAzLWtleSBwYXJpdHkpIHdpdGggTWFwLWJhY2tlZCB0cmFuc2xhdGlvbiBkZXNlcmlhbGl6YXRpb24gZml4aW5nIEFuZHJvaWQgQVJUIERFWCByZWdpc3RlciBWZXJpZnlFcnJvciBvbiBsYXVuY2guXG4zLiBFbmhhbmNlbWVudHM6IG5hdHVyYWwgbnVtZXJpYyBzb3J0aW5nLCBNM1UvTFJDIG11bHRpLWVuY29kaW5nIChVVEYtOCBCT00gLyBHQjE4MDMwKSAmIGxpdmUgbHlyaWNzIG9mZnNldCwgZXhhY3QvZnV6enkgc2VhcmNoIGZpeCwgYnVpbHQtaW4gZXF1YWxpemVyICYgYmFzcyBib29zdCwgQS1CIGxvb3AsIGxvbmctdHJhY2sgcmVzdW1lLCByZWNlbnRseS9tb3N0IHBsYXllZCwgSlNPTiBiYWNrdXAvcmVzdG9yZSwgU0FGIGRlbGV0ZSwgYW5kIDR4MSB3aWRnZXQuXG40LiBSZW1vdmVkIHVubGljZW5zZWQgUHJvZHVjdCBTYW5zIGZvbnQsIGFkZGVkIGluLWFwcCBvcGVuLXNvdXJjZSBsaWNlbnNlIG5vdGljZSBhbmQgSGFva2UgRWQyNTUxOSBzaWduZWQgdXBkYXRlIGNoZWNrOyBpbnN0YWxscyBpbmRlcGVuZGVudGx5IGFsb25nc2lkZSB1cHN0cmVhbSBTeW1waG9ueS4ifSwicGFnZVVybCI6Imh0dHBzOi8vaGFva2Uub3JnL3NvZnR3YXJlLzdmMzA1OTEyMTlhNmRlZjkvcmVsZWFzZXMvc3ltcGhvbnktMjAyNC0xMi0xMTUtaGFva2UtMyIsImFwa1NoYTI1NiI6IjY2MGVkZDk0MDI1NDJiNGM1NWQzMmViNGY4OGU4OTdhMzM3MjI3ZjQxNWJlNjA1NzAyNmNhOTdiMmQ1YzgxYmEiLCJjZXJ0aWZpY2F0ZVNoYTI1NiI6IjU4N2U5OTA3YTI3YTQ0M2VlYjhlZGFlNjI0OTUyYTc5ZTFhMWY1YjZmMmQzZDIzNzQ3OWY4ZjdhNDUwZTFmNmIiLCJzaXplQnl0ZXMiOjUzMDM4NzUsIm1pblNkayI6MjgsImFiaXMiOlsiYXJtNjQtdjhhIiwiYXJtZWFiaS12N2EiLCJ4ODYiLCJ4ODZfNjQiXX19\","
                + "\"signature\":\"T9jOrgzbP4R1dyGn9sS8x+6zLv88wrUe5n/R/f9zZF4uOfbx/WCVxgwL2bOJWQxkDKiSvvUs20Bt4Tzvnvw3BA==\"}";
        byte[] bytes = liveEnvelope.getBytes(StandardCharsets.UTF_8);
        HaokeUpdateValidator validator = new HaokeUpdateValidator();
        long liveNow = Instant.parse("2026-12-20T08:00:00.000Z").toEpochMilli();

        // 1. Accepted when checked against matching product/cert context (proves real server Ed25519 signature passes)
        HaokeUpdateValidator.CheckContext matchingCtx = new HaokeUpdateValidator.CheckContext(
                "io.github.zyrouge.symphony.haoke", "stable", "7f30591219a6def9",
                117, "587e9907a27a443eeb8edae624952a79e1a1f5b6f2d3d237479f8f7a450e1f6b",
                34, Arrays.asList("arm64-v8a"), liveNow, -1L, null, 0L);
        HaokeUpdateValidator.ValidationResult ok = validator.validate(bytes, matchingCtx);
        assertEquals(HaokeUpdateValidator.ValidationResult.Kind.PUBLISHED, ok.kind);
        assertEquals(118L, ok.release.versionCode);

        // 2. Rejected when replayed against Mupen64Plus AE context (signature valid, applicationId mismatch!)
        HaokeUpdateValidator.CheckContext mupenCtx = new HaokeUpdateValidator.CheckContext(
                "org.mupen64plusae.v3.alpha", "stable", HaokeUpdateConstants.SOFTWARE_ID,
                252, "587e9907a27a443eeb8edae624952a79e1a1f5b6f2d3d237479f8f7a450e1f6b",
                34, Arrays.asList("arm64-v8a"), liveNow, -1L, null, 0L);
        HaokeUpdateValidator.ValidationResult blocked = validator.validate(bytes, mupenCtx);
        assertEquals(HaokeUpdateValidator.ValidationResult.Kind.REJECTED, blocked.kind);
        assertEquals("application_id_mismatch", blocked.statusOrReason);
    }
}
