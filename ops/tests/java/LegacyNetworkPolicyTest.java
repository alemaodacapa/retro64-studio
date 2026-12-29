import paulscode.android.mupen64plusae.retro.LegacyNetworkPolicy;
public class LegacyNetworkPolicyTest {
    private static void require(boolean b) { if (!b) throw new AssertionError("Network safety failure"); }
    public static void main(String[] args) {
        require(!LegacyNetworkPolicy.enabled(true)); require(LegacyNetworkPolicy.enabled(false));
        require(!LegacyNetworkPolicy.mayDownloadCover(true,true)); require(!LegacyNetworkPolicy.mayDownloadCover(false,false)); require(LegacyNetworkPolicy.mayDownloadCover(false,true));
        require(LegacyNetworkPolicy.raApiUrl("https://retroachievements.org/dorequest.php"));
        require(LegacyNetworkPolicy.raApiUrl("https://www.retroachievements.org:443/dorequest.php"));
        require(LegacyNetworkPolicy.raBadgeUrl("https://media.retroachievements.org/Badge/001.png"));
        require(!LegacyNetworkPolicy.raApiUrl("https://media.retroachievements.org/dorequest.php"));
        for(String bad:new String[]{"http://retroachievements.org/dorequest.php","https://retroachievements.org.evil.test/","https://evil.test@retroachievements.org/","https://retroachievements.org@evil.test/","https://retroachievements.org:444/","https://retroachievements.org/#a","https://127.0.0.1/","file:///etc/passwd","https://retroachievements.org./","https://retroachievements.org%2e.evil.test/"})require(!LegacyNetworkPolicy.raApiUrl(bad));
        require(LegacyNetworkPolicy.coverUrl("https://coverart.zurita.me/CoverArt/Test.png"));
        require(!LegacyNetworkPolicy.coverUrl("http://coverart.zurita.me/CoverArt/Test.png"));
        require(!LegacyNetworkPolicy.coverUrl("https://coverart.zurita.me.evil.test/"));
        System.out.println("Legacy network safety regression tests passed");
    }
}