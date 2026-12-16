#!/usr/bin/env bash
# Build the Rift Resume Tier 1 root helper dex and stage it as
# the base64 asset the app extracts at runtime.
#
# Requires: JDK 17 (javac), Android SDK android.jar (API 34),
# build-tools d8. Paths default to this workspace's toolchain;
# override with JDK_HOME / ANDROID_SDK.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
JDK_HOME="${JDK_HOME:-$HOME/workspace/tools/jdk-17}"
ANDROID_SDK="${ANDROID_SDK:-$HOME/workspace/android-sdk}"
ANDROID_JAR="$ANDROID_SDK/platforms/android-34/android.jar"
D8="$ANDROID_SDK/build-tools/34.0.0/d8"
OUT="$HERE/out"

export JAVA_HOME="$JDK_HOME"
export PATH="$JDK_HOME/bin:$PATH"

mkdir -p "$OUT/classes"
"$JDK_HOME/bin/javac" -encoding UTF-8 -cp "$ANDROID_JAR" -source 8 -target 8 \
    -d "$OUT/classes" "$HERE/RiftTaskHelper.java"
# Fix #4: dex every compiled helper class, not a named
# subset — RiftTaskHelper gained an inner class
# (SnapshotResult) and a named list would silently drop it.
"$D8" --min-api 33 --output "$OUT" "$OUT"/classes/com/overclocked/launcher/helper/*.class

mkdir -p "$REPO/app/src/main/assets/enhanced-access"
base64 -w 76 "$OUT/classes.dex" > "$REPO/app/src/main/assets/enhanced-access/classes.dex.b64"
echo "staged: app/src/main/assets/enhanced-access/classes.dex.b64 ($(wc -c < "$OUT/classes.dex") dex bytes)"
