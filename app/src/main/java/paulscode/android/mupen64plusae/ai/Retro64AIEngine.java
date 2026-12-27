package paulscode.android.mupen64plusae.ai;

import java.util.ArrayDeque;
import java.util.Locale;

public final class Retro64AIEngine {

    public enum Failure {
        NONE,
        GRAPHICS,
        MEMORY,
        CPU,
        AUDIO,
        ROM,
        UNKNOWN
    }

    private static final int MAX_LOGS = 100;
    private static final Retro64AIEngine INSTANCE =
        new Retro64AIEngine();

    private final ArrayDeque<String> logs =
        new ArrayDeque<>();

    private Failure lastFailure = Failure.NONE;
    private long lastFrameTime = 0;
    private int currentFps = 0;

    private Retro64AIEngine() {}

    public static Retro64AIEngine getInstance() {
        return INSTANCE;
    }

    public synchronized void reset() {
        logs.clear();
        lastFailure = Failure.NONE;
        lastFrameTime = 0;
        currentFps = 0;
    }

    public synchronized void analyzeLog(
            int level, String message) {

        if (message == null) return;

        String text = message.toLowerCase(Locale.ROOT);

        if (logs.size() >= MAX_LOGS) {
            logs.removeFirst();
        }

        logs.addLast(message.substring(
            0, Math.min(message.length(), 2048)));

        // Mupen64Plus: ERROR=1, WARNING=2.
        if (level != 1 && level != 2) return;

        if (text.contains("out of memory")
                || text.contains("bad_alloc")
                || text.contains("allocation failed")) {

            lastFailure = Failure.MEMORY;

        } else if (text.contains("invalid rom")
                || text.contains("invalid rom header")) {

            lastFailure = Failure.ROM;

        } else if (text.contains("shader")
                || text.contains("vulkan")
                || text.contains("opengl")
                || text.contains("framebuffer")) {

            lastFailure = Failure.GRAPHICS;

        } else if (text.contains("dynarec")
                || text.contains("recompiler")
                || text.contains("illegal instruction")) {

            lastFailure = Failure.CPU;

        } else if (text.contains("audio")
                || text.contains("oboe")) {

            lastFailure = Failure.AUDIO;

        } else if (lastFailure == Failure.NONE) {

            lastFailure = Failure.UNKNOWN;
        }
    }

    public synchronized void onFrameUpdate(int fps) {
        currentFps = fps;

        if (fps > 0) {
            lastFrameTime =
                android.os.SystemClock.elapsedRealtime();
        }
    }

    public synchronized int getFps() {
        return currentFps;
    }

    public synchronized Failure getLastFailure() {
        return lastFailure;
    }

    public synchronized long getLastFrameTime() {
        return lastFrameTime;
    }

    public synchronized String getReport() {
        StringBuilder report = new StringBuilder();

        report.append("Retro64 AI Engine\n");
        report.append("FPS: ").append(currentFps);
        report.append("\nDiagnostico: ");
        report.append(lastFailure).append("\n\n");

        for (String log : logs) {
            report.append(log).append('\n');
        }

        return report.toString();
    }
}
