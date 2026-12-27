package br.com.fitowaylabs.retro64;

// Independent policy prototype. Host must implement profile mapping and watchdog.
public final class RecoveryPolicy {
    public enum Failure { GRAPHICS, MEMORY, CPU, UNKNOWN, ROM_INVALID }
    public enum Action { SAFE_GRAPHICS, LOW_MEMORY, INTERPRETER, ACCURATE_GRAPHICS, STOP }
    private int attempts;
    private static final int MAX_ATTEMPTS = 2;
    public synchronized Action next(Failure failure) {
        if (failure == null || failure == Failure.ROM_INVALID || attempts >= MAX_ATTEMPTS)
            return Action.STOP;
        int attempt = attempts++;
        if (attempt == 1) return Action.ACCURATE_GRAPHICS;
        switch (failure) {
            case MEMORY: return Action.LOW_MEMORY;
            case CPU: return Action.INTERPRETER;
            default: return Action.SAFE_GRAPHICS;
        }
    }
    public synchronized int attempts() { return attempts; }
}
