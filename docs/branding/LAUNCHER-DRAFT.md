# Optional original launcher brand draft

This is an isolated design alternative, not approved for publication. The latest user direction supersedes this proposed adaptation; no merge or Play upload. Uses the original custom R/controller artwork approved at an earlier draft stage, no Nintendo logo or character. Native raster resources: 48–192 px legacy and round icons; 108–432 px adaptive foreground. Important design confined to central 60% adaptive safe zone; background navy; no app name, package, signing, code, permissions or gameplay changes.

## Local private test with a supplied icon

Do not commit third-party branding or publish any build without the required rights. Use a disposable **private** checkout of this branch and a PNG/JPEG kept outside the repository. The tool never uploads, commits or signs anything; the default dry run validates source format, native sizes, alpha and safe zone without changing files.

```bash
python3 -m pip install pillow
python3 ops/tools/prepare_private_launcher_icon.py /path/to/local-icon.jpg
python3 ops/tools/prepare_private_launcher_icon.py /path/to/local-icon.jpg --apply-private-test
bash gradlew :app:assembleDebug -Pretro64PlayDistribution=true -Pretro64PlayPreflight=true -Pretro64ClosedOffline=true -Pretro64PreviewSuffix=.localicontest -Pretro64HomebrewReviewed=true
```

The local build requires an already configured compatible Android SDK/NDK/JDK. Do not use the developer upload key, push the generated variant, or put it on Play. All data stays in the local private checkout. The script scales the original square image without distorting or cropping it; adaptive/round versions add the safe-zone padding needed by Android masks.
