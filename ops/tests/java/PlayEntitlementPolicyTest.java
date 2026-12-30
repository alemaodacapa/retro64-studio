package paulscode.android.mupen64plusae.retro;
import java.security.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
/** Generated ephemeral key only; no purchase or app entitlement is issued. */
public final class PlayEntitlementPolicyTest {
    private static final String PKG="br.com.hubplayer.retro64studio",PRODUCT="retro64_premium_lifetime";
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(2048);KeyPair k=g.generateKeyPair();
        String key=Base64.getEncoder().encodeToString(k.getPublic().getEncoded()),payload="test-payload";
        Signature s=Signature.getInstance("SHA1withRSA");s.initSign(k.getPrivate());s.update(payload.getBytes(StandardCharsets.UTF_8));
        String sig=Base64.getEncoder().encodeToString(s.sign());List<String> one=Collections.singletonList(PRODUCT);
        check(PlayEntitlementPolicy.verified(PKG,PKG,PRODUCT,one,true,"token",key,payload,sig),"signed purchased entitlement");
        check(!PlayEntitlementPolicy.verified(PKG,PKG,PRODUCT,one,false,"token",key,payload,sig),"pending blocked");
        check(!PlayEntitlementPolicy.verified(PKG,"wrong",PRODUCT,one,true,"token",key,payload,sig),"wrong app blocked");
        check(!PlayEntitlementPolicy.verified(PKG,PKG,PRODUCT,Collections.singletonList("wrong"),true,"token",key,payload,sig),"wrong product blocked");
        check(!PlayEntitlementPolicy.verified(PKG,PKG,PRODUCT,Arrays.asList(PRODUCT,"wrong"),true,"token",key,payload,sig),"multiple products blocked");
        check(!PlayEntitlementPolicy.verified(PKG,PKG,PRODUCT,one,true,"",key,payload,sig),"empty token blocked");
        check(!PlayEntitlementPolicy.verified(PKG,PKG,PRODUCT,one,true,"token",key,payload+" ",sig),"tampered receipt blocked");
        check(!PlayEntitlementPolicy.verified(PKG,PKG,PRODUCT,one,true,"token","",payload,sig),"key unavailable blocked");
        System.out.println("Play receipt policy unit tests passed; no SDK purchase or entitlement issued.");
    }
}
