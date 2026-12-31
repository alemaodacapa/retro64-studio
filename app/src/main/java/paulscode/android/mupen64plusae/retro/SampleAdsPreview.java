package paulscode.android.mupen64plusae.retro;

import paulscode.android.mupen64plusae.BuildConfig;

/** Isolated, sideloaded developer preview: demo Google ads only, no real purchases or revenue. */
public final class SampleAdsPreview {
    private SampleAdsPreview() {}
    public static boolean enabled() {
        return BuildConfig.DEBUG
            && BuildConfig.RETRO64_PLAY_DISTRIBUTION
            && BuildConfig.RETRO64_MONETIZATION_QA
            && BuildConfig.RETRO64_TEST_ADS
            && !BuildConfig.RETRO64_CLOSED_OFFLINE
            && !BuildConfig.RETRO64_PRODUCTION_ADS_ENABLED
            && !BuildConfig.RETRO64_MEDIATION_QA
            && !BuildConfig.RETRO64_ANALYTICS_ENABLED
            && BuildConfig.RETRO64_PLAY_BILLING_PUBLIC_KEY.isEmpty()
            && ("br.com.hubplayer.retro64studio.ads410preview".equals(BuildConfig.APPLICATION_ID)
            || "br.com.hubplayer.retro64studio.design410preview".equals(BuildConfig.APPLICATION_ID));
    }
}
