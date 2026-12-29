package paulscode.android.mupen64plusae.retro;

import java.net.URI;
import java.util.Locale;

/** Legacy network features must not bypass Play privacy or transport restrictions. */
public final class LegacyNetworkPolicy {
    private LegacyNetworkPolicy() {}
    public static boolean enabled(boolean playDistribution) { return !playDistribution; }
    public static boolean mayDownloadCover(boolean playDistribution, boolean userRequested) {
        return enabled(playDistribution) && userRequested;
    }
    private static boolean httpsHost(String url, String... hosts) {
        try {
            URI uri = new URI(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost()==null
                    || uri.getRawUserInfo()!=null || uri.getRawFragment()!=null
                    || (uri.getPort()!=-1 && uri.getPort()!=443)) return false;
            String host=uri.getHost().toLowerCase(Locale.ROOT);
            for (String allowed:hosts) if (allowed.equals(host)) return true;
        } catch (Exception ignored) {}
        return false;
    }
    public static boolean raApiUrl(String url) {
        return httpsHost(url,"retroachievements.org","www.retroachievements.org");
    }
    public static boolean raBadgeUrl(String url) {
        return httpsHost(url,"retroachievements.org","www.retroachievements.org","media.retroachievements.org");
    }
    public static boolean coverUrl(String url) { return httpsHost(url,"coverart.zurita.me"); }
}
