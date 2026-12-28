package paulscode.android.mupen64plusae.retro;

/** Convert a drag to a normalized top-left placement, without moving outside its control pane. */
public final class ControlPlacement {
    private ControlPlacement() {}
    public static int percent(float point, float offset, int extent, int assetSize) {
        int space = extent-assetSize;
        if(extent<=0 || assetSize<=0 || space<=0 || !Float.isFinite(point) || !Float.isFinite(offset))return -1;
        return Math.max(0,Math.min(100,Math.round((point-offset)*100f/space)));
    }
}
