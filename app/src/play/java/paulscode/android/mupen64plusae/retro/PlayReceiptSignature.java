package paulscode.android.mupen64plusae.retro;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/** Verifies the original Google Play signed purchase payload, never an untrusted boolean. */
final class PlayReceiptSignature {
    static boolean verify(String key, String payload, String signature) {
        if (key == null || key.isEmpty() || payload == null || payload.isEmpty() || signature == null || signature.isEmpty()) return false;
        try {
            Signature verifier = Signature.getInstance("SHA1withRSA");
            verifier.initVerify(KeyFactory.getInstance("RSA").generatePublic(
                    new X509EncodedKeySpec(Base64.getDecoder().decode(key))));
            verifier.update(payload.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(signature));
        } catch (Exception invalid) {
            return false;
        }
    }
    private PlayReceiptSignature() {}
}
