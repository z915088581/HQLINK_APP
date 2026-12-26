package com.hqzl.car;

/** Stateless app policy. Android owns permissions, storage and external effects. */
final class RustAppCore {
    static {
        System.loadLibrary("hqlink_theme");
    }

    private RustAppCore() {}

    /** Returns -1 when an event is not accepted from the given stage. */
    static native int updateNext(int stage, int event);
    static native int style(String id, boolean dark);
    static native int imageSample(int width, int height, int edge);
    static native int sizeUnit(long bytes);
    static native int backTarget(boolean subpage, boolean radial);
    static native int navigationNext(int state, int event, int tab);
    /** Restore decision; 1 and 2 are also the valid IDs for an explicit user selection. */
    static native int themeRestore(String id);
    /** Upper bits: selected page; lower 32: remaining visual offset as IEEE float bits. */
    static native long carouselSettle(int page, int count, float width, float distance, float visible);
    /** A local profile row, empty for family defaults, or null on bridge failure. */
    static native String themeProfile(String id);
    static native double[] vehicleDisplay(boolean guest, boolean online, double battery, double oil,
                                          double liters, double tire, double consumption);
    static native int[] serviceDisplay(boolean guest);
    static native double[] drivingOverview(boolean guest, double mileage, double days, double trips,
                                           double score, double fuel, double speed);
    static native double[] drivingSummary(boolean guest, long now, long[] dayBoundaries,
                                          long suppliedTotal, long[] times, double[] distances);
    static native int[] themePalette(long session, int style, boolean dark);
    static native int[] themeProjection(int[] styleCodes, int category);
    /** Catalog reducer wire shape is defined in catalog_load.rs. */
    static native String[] clockDisplay(int month, int day, int weekday, int hour, int minute);
    static native String[] telemetryTimeDisplay(int state, int year, int month, int day, int hour, int minute);
    static native String telemetryTripDate(int year, int month, int day);
    static native String updateVersionTag(String raw);
    static native long[] updateProgress(long got, long latestTotal, long previousTotal);
    static native long[] catalogLoadNext(long[] state, int event, long elapsedMillis, long request);
    static native String[] imagePlan(String kind, String id, String version);
    static native int[] imageCandidates(String stem, String current, String[] names,
                                       long[] modified, boolean cleanup);
    /** Native certificate/package gate; the Kotlin layer cannot answer this by itself. */
    static native boolean verifyOfficialSigner(android.content.Context context);
    /** Legacy v2 request stub (retired); v2 requests are rejected by moibox. */
    static native String attestSignRequest(android.content.Context context, String challenge,
                                           String deviceId, String devicePub, String deviceSig);
    /** Cloud attestation v3: Ed25519-friendly request bound to Key Attestation + envelope key. */
    static native String attestSignRequestV3(android.content.Context context, String challenge,
                                             String deviceId, String devicePub, String deviceSig,
                                             String installFp, String wrapKey, String keyAttestationJson);
    /** Verify an Ed25519-signed payload envelope (e.g. hq-update-v1); returns payload JSON or null. */
    static native String verifySignedPayload(String payloadHex, String sigHex, String domain);
    /** Native atsCode for official gateway requests; requires a valid live secure session. */
    static native String apiAtsCode(android.content.Context context, long signt, String nonce);
    /** Native control-action authorization gate; requires live session + official identity + no hook. */
    static native boolean authorizeControl(android.content.Context context, String vin, String op,
                                           String opType, String extJson);
    /** Verify a moibox-issued v3 Ed25519 token (device bound, anchored clock); unlocks native state. */
    static native boolean attestVerifyToken(android.content.Context context, String token, String deviceId);
    /** True only after this process verified a valid cloud token and it has not expired. */
    static native boolean attestUnlocked();
    /** Mint an opaque capability handle after a valid attestation; 0 on failure. */
    static native long openSecureSession(android.content.Context context);
    /** Capability handles self-expire with the token and die on clock rollback. */
    static native boolean secureSessionValid(long session);
    static native void closeSecureSession(long session);
    /** Drop the in-process unlock and capability handle (expiry, revoke, tamper). */
    static native void revokeCloudSession();
}
