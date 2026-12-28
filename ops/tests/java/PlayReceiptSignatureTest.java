package paulscode.android.mupen64plusae.retro;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;

public final class PlayReceiptSignatureTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        KeyPairGenerator keys = KeyPairGenerator.getInstance("RSA");
        keys.initialize(2048);
        KeyPair pair = keys.generateKeyPair(), other = keys.generateKeyPair();
        String key = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
        String wrongKey = Base64.getEncoder().encodeToString(other.getPublic().getEncoded());
        String json = "{\"packageName\":\"br.com.hubplayer.retro64studio\",\"productId\":\"retro64_premium_lifetime\",\"purchaseState\":0}";
        Signature sign = Signature.getInstance("SHA1withRSA");
        sign.initSign(pair.getPrivate());
        sign.update(json.getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getEncoder().encodeToString(sign.sign());
        check(PlayReceiptSignature.verify(key,json,signature), "Valid signed purchase accepted");
        check(!PlayReceiptSignature.verify(wrongKey,json,signature), "Wrong public key rejected");
        check(!PlayReceiptSignature.verify(key,json.replace("purchaseState\":0","purchaseState\":2"),signature), "Modified purchase state rejected");
        check(!PlayReceiptSignature.verify(key,json.replace("retro64_premium_lifetime","other"),signature), "Modified product rejected");
        check(!PlayReceiptSignature.verify("",json,signature), "No public key fails closed");
        check(!PlayReceiptSignature.verify(key,json,"invalid"), "Malformed signature rejected");
        check(!PlayReceiptSignature.verify(key,null,signature), "Missing receipt rejected");
        System.out.println("Play receipt signature tests passed.");
    }
}
