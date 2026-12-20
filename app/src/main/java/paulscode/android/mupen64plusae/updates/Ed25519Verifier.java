package paulscode.android.mupen64plusae.updates;

import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Pure-Java RFC 8032 Ed25519 signature verifier.
 * Works identically on Android API 28+ and JVM 17/21 with zero third-party crypto dependencies.
 */
public final class Ed25519Verifier {

    private static final BigInteger TWO = BigInteger.valueOf(2);
    private static final BigInteger P = TWO.pow(255).subtract(BigInteger.valueOf(19));
    private static final BigInteger L = TWO.pow(252).add(
            new BigInteger("27742317777372353535851937790883648493"));
    private static final BigInteger D = BigInteger.valueOf(-121665)
            .multiply(BigInteger.valueOf(121666).modInverse(P))
            .mod(P);
    private static final BigInteger D2 = D.multiply(TWO).mod(P);
    private static final BigInteger SQRT_M1 = TWO.modPow(P.subtract(BigInteger.ONE).shiftRight(2), P);
    private static final BigInteger P_MINUS_5_DIV_8 = P.subtract(BigInteger.valueOf(5)).shiftRight(3);

    private static final ExtPoint IDENTITY = new ExtPoint(
            BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO);
    private static final ExtPoint BASE_POINT = buildBasePoint();

    private static final class ExtPoint {
        final BigInteger x;
        final BigInteger y;
        final BigInteger z;
        final BigInteger t;

        ExtPoint(BigInteger x, BigInteger y, BigInteger z, BigInteger t) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.t = t;
        }
    }

    private Ed25519Verifier() {
    }

    private static ExtPoint buildBasePoint() {
        BigInteger by = BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P);
        BigInteger u = by.multiply(by).subtract(BigInteger.ONE).mod(P);
        BigInteger v = D.multiply(by).multiply(by).add(BigInteger.ONE).mod(P);
        BigInteger bx = recoverX(u, v);
        if (bx == null) {
            throw new IllegalStateException("Failed to initialize Ed25519 base point");
        }
        if (bx.testBit(0)) {
            bx = P.subtract(bx);
        }
        return new ExtPoint(bx, by, BigInteger.ONE, bx.multiply(by).mod(P));
    }

    public static boolean verify(byte[] publicKey, byte[] message, byte[] signature) {
        if (publicKey == null || message == null || signature == null) {
            return false;
        }
        if (publicKey.length != 32 || signature.length != 64) {
            return false;
        }

        byte[] rBytes = Arrays.copyOfRange(signature, 0, 32);
        byte[] sBytes = Arrays.copyOfRange(signature, 32, 64);
        BigInteger s = decodeLittleEndian(sBytes);
        if (s.compareTo(L) >= 0) {
            return false;
        }

        ExtPoint aPoint = decodePoint(publicKey);
        ExtPoint rPoint = decodePoint(rBytes);
        if (aPoint == null || rPoint == null) {
            return false;
        }

        byte[] hDigest;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            md.update(rBytes);
            md.update(publicKey);
            md.update(message);
            hDigest = md.digest();
        } catch (NoSuchAlgorithmException e) {
            return false;
        }

        BigInteger k = decodeLittleEndian(hDigest).mod(L);
        ExtPoint lhs = scalarMul(BASE_POINT, s);
        ExtPoint rhs = pointAdd(rPoint, scalarMul(aPoint, k));
        return pointsEqual(lhs, rhs);
    }

    private static BigInteger decodeLittleEndian(byte[] bytes) {
        byte[] reversed = new byte[bytes.length];
        for (int i = 0; i < bytes.length; i++) {
            reversed[i] = bytes[bytes.length - 1 - i];
        }
        return new BigInteger(1, reversed);
    }

    private static ExtPoint decodePoint(byte[] encoded) {
        if (encoded.length != 32) {
            return null;
        }
        byte[] copy = Arrays.copyOf(encoded, 32);
        boolean xSign = (copy[31] & 0x80) != 0;
        copy[31] = (byte) (copy[31] & 0x7F);
        BigInteger y = decodeLittleEndian(copy);
        if (y.compareTo(P) >= 0) {
            return null;
        }

        BigInteger y2 = y.multiply(y).mod(P);
        BigInteger u = y2.subtract(BigInteger.ONE).mod(P);
        BigInteger v = D.multiply(y2).add(BigInteger.ONE).mod(P);
        BigInteger x = recoverX(u, v);
        if (x == null) {
            return null;
        }
        if (x.equals(BigInteger.ZERO) && xSign) {
            return null;
        }
        if (x.testBit(0) != xSign) {
            x = P.subtract(x);
        }
        return new ExtPoint(x, y, BigInteger.ONE, x.multiply(y).mod(P));
    }

    private static BigInteger recoverX(BigInteger u, BigInteger v) {
        BigInteger v3 = v.multiply(v).mod(P).multiply(v).mod(P);
        BigInteger v7 = v3.multiply(v3).mod(P).multiply(v).mod(P);
        BigInteger candidate = u.multiply(v3).mod(P)
                .multiply(u.multiply(v7).mod(P).modPow(P_MINUS_5_DIV_8, P))
                .mod(P);
        BigInteger check = v.multiply(candidate).mod(P).multiply(candidate).mod(P);
        if (check.equals(u)) {
            return candidate;
        }
        if (check.equals(P.subtract(u).mod(P))) {
            return candidate.multiply(SQRT_M1).mod(P);
        }
        return null;
    }

    private static ExtPoint pointAdd(ExtPoint p1, ExtPoint p2) {
        BigInteger a = p1.y.subtract(p1.x).mod(P).multiply(p2.y.subtract(p2.x).mod(P)).mod(P);
        BigInteger b = p1.y.add(p1.x).mod(P).multiply(p2.y.add(p2.x).mod(P)).mod(P);
        BigInteger c = p1.t.multiply(D2).mod(P).multiply(p2.t).mod(P);
        BigInteger d = p1.z.multiply(TWO).mod(P).multiply(p2.z).mod(P);
        BigInteger e = b.subtract(a).mod(P);
        BigInteger f = d.subtract(c).mod(P);
        BigInteger g = d.add(c).mod(P);
        BigInteger h = b.add(a).mod(P);
        return new ExtPoint(
                e.multiply(f).mod(P),
                g.multiply(h).mod(P),
                f.multiply(g).mod(P),
                e.multiply(h).mod(P)
        );
    }

    private static ExtPoint scalarMul(ExtPoint base, BigInteger scalar) {
        ExtPoint result = IDENTITY;
        ExtPoint addend = base;
        int bitLen = scalar.bitLength();
        for (int i = 0; i < bitLen; i++) {
            if (scalar.testBit(i)) {
                result = pointAdd(result, addend);
            }
            addend = pointAdd(addend, addend);
        }
        return result;
    }

    private static boolean pointsEqual(ExtPoint p1, ExtPoint p2) {
        BigInteger x1z2 = p1.x.multiply(p2.z).mod(P);
        BigInteger x2z1 = p2.x.multiply(p1.z).mod(P);
        BigInteger y1z2 = p1.y.multiply(p2.z).mod(P);
        BigInteger y2z1 = p2.y.multiply(p1.z).mod(P);
        return x1z2.equals(x2z1) && y1z2.equals(y2z1);
    }
}
