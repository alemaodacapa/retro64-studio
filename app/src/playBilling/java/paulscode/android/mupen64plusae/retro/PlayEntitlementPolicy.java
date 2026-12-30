package paulscode.android.mupen64plusae.retro;
import java.util.List;
/** Pure validation of an actual SDK Purchase, never a simulated entitlement. */
final class PlayEntitlementPolicy {
    private PlayEntitlementPolicy(){}
    static boolean verified(String expectedPackage,String actualPackage,String product,List<String> products,
                            boolean purchased,String token,String key,String payload,String signature){
        return purchased&&expectedPackage.equals(actualPackage)&&products!=null&&products.size()==1
                &&products.contains(product)&&token!=null&&!token.isEmpty()
                &&PlayReceiptSignature.verify(key,payload,signature);
    }
}
