# Play closed candidate v407 — checkpoint transaction and explicit recording consent
Branch isolated from v406 47bf7198fba1232d71516e851ddd770a843b2e84; production and direct
distribution branches unchanged. No Ads/Billing/analytics SDK enabled; no ROM bundled.
Only the closed Play variant uses the new background checkpoint transaction.

- Background close: mute and neutral input, drain any accepted capture, then service-owned
  final checkpoint. A paused core is resumed briefly with audio muted/controllers neutral
  to let native interrupt processing deliver the save callback. No pause before accepted
  save completion; ordinary periodic or manual save cannot overlap it.
- Returning before shutdown cancels background close, preserves a finalized clip and restores
  prior pause/audio state after any active save callback. Explicit Exit is noncancelable.
- Native callback success plus checksum marker are required before reporting committed.
  Failure/timeout retains older completed states, requests graceful stop, records a local
  warning (no fake success). No explicit process kill on failed/pending save; normal
  Android background limits may still terminate a process. No connectedDevice FGS for core.
- Reviewed changes from separate recording-consent branch: explicit app dialog explaining
  Android's capture permission (not file sharing), stop-only action label, no duplicate start,
  restore pending consent on recreation, PCM16 stereo reads and valid AAC buffering.
  If OS offers app-only selection, choose it; older system UI may record whole screen.
- Capture code has no ACTION_SEND or share chooser; Studio sharing is explicit.
- Debug-only diagnostic tags/opaque operation numbers, no ROM names/paths or personal data.
  A synthetic signed test APK is not production; Play candidate unsigned for owner signing.
- Gates: coordinator Java assertions; synthetic Android x86 legal silent SaveTest ROM,
  explicit per-ROM GlideN64-Fast (not changed ARM64 default), Framerate enabled for debug
  frame marker; Home without capture, real native LOADCOMPLETE, consent cancellation and
  rotation, actual MediaProjection FGS/stop/MP4+Aac, stop+Home save, distinct PID restore,
  normal paused Exit, local SAF export; verify marker bytes and digest. Audio duration
  difference reported, no sync claim on silent ROM/software AVD; physical A17 needed.
  Runtime gate must pass before generating ARM64 preview/unsigned AAB.
