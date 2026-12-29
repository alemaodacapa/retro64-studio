package paulscode.android.mupen64plusae.retro;
public final class PremiumPrivacyPolicyTest {
    private static void check(boolean value,String name){if(!value)throw new AssertionError(name);}
    public static void main(String[] args){
        for(int age:new int[]{0,1,2,3,4})for(boolean allowed:new boolean[]{false,true}){
            check(PrivacyPolicy.allowOptional(age,allowed)==(age==PrivacyPolicy.ADULT&&allowed),"age/consent gate");
            for(boolean storeRequired:new boolean[]{false,true})for(boolean signal:new boolean[]{false,true}){
                check(PrivacyPolicy.adultAccess(age,storeRequired,signal)==(age==PrivacyPolicy.ADULT&&(!storeRequired||signal)),"Play store age gate");
            }
        }
        check(!EntitlementPolicy.resolve(false,false,true,true,true,true),"sandbox cannot grant");
        check(!EntitlementPolicy.resolve(false,true,false,false,true,true),"missing known cannot grant");
        check(!EntitlementPolicy.resolve(false,true,true,false,true,true),"unknown account cannot grant");
        check(!EntitlementPolicy.resolve(false,true,true,true,false,true),"missing premium field");
        check(EntitlementPolicy.resolve(false,true,true,true,true,true),"verified payment grants");
        check(!EntitlementPolicy.resolve(true,true,true,true,true,false),"authoritative revoke removes entitlement");
        check(EntitlementPolicy.resolve(true,false,true,true,true,false),"non-live response preserves last verified status");
        check(EntitlementPolicy.resolve(true,true,false,false,false,false),"transport error preserves entitlement");
        check(!AdPolicy.preferNative(640)&&!AdPolicy.preferNative(839)&&AdPolicy.preferNative(840),"small screens avoid tall ads");
        check(!AdPolicy.showHouse(true,true)&&!AdPolicy.allowNetwork(true,false,true,true),"premium hides all adverts, including test ads");
        System.out.println("Premium/age/consent/placement policy tests passed.");
    }
}
