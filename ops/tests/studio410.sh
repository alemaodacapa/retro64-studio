#!/usr/bin/env bash
set -eu
src=app/src/main/java/paulscode/android/mupen64plusae/retro
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -d "$tmp" "$src"/{PrivacyPolicy,FamilyPolicy,LocalGuide}.java ops/tests/java/Studio410Test.java
java -cp "$tmp" paulscode.android.mupen64plusae.retro.Studio410Test
for check in premium_privacy friendly_cta romless_launch play_v401_network; do
    python3 "ops/tests/check_$check.py"
done
python3 ops/tests/check_testers_whatsapp.py
python3 ops/tests/check_fullscreen410_preview.py
java -m jdk.compiler/com.sun.tools.javac.Main -d "$tmp" "$src/FullscreenAdPolicy.java" ops/tests/java/FullscreenAdPolicyTest.java
java -cp "$tmp" paulscode.android.mupen64plusae.retro.FullscreenAdPolicyTest

python3 ops/tests/check_design410.py
