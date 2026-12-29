# Detached emulator test fixture

`m64p_test_rom.v64` was formerly under `app/src/main/assets/mupen64plus_data` and is retained unchanged for private developer regression testing, **not packaged in any Android build**. Original Git blob 9c3cea95a06bec788c048d3e982d43bc4025177d.

Mupen64Plus upstream identifies its demo ROM as by Marshallh, GPL-licensed: https://github.com/mupen64plus/mupen64plus-oldsvn/blob/trunk/LICENSES . See also the upstream console identification at https://github.com/mupen64plus/mupen64plus-core/issues/506 and the in-tree ROM database entry for that demo. This is not evidence of a retail Nintendo ROM license; no commercial games are provided. Verify fixture provenance and source-license obligations before any separate redistribution.

The original AppData.java declared a path pointing to this asset (and linked https://github.com/mupen64plus/mupen64plus-rom/ as the source). The unreferenced field and assignment are removed. The Android startup extractor's explicit versioned asset list does not include this file. CI rejects runtime references to either the filename or the former field and compiles the full client. ROMs for gameplay must be selected by users. The Play preview CI requires no .z64/.v64/.n64 files in the actual APK and checks the necessary startup assets are still present.
