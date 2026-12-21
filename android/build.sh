#!/usr/bin/env bash
# Builds Pulsekit.apk with the plain Android SDK tools (no Gradle needed).
# Requires: JDK 17+, ANDROID_HOME with platforms;android-34 and build-tools;35.0.0.
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
BT="$SDK/build-tools/${BUILD_TOOLS:-35.0.0}"
JAR="$SDK/platforms/android-${PLATFORM:-34}/android.jar"
OUT=build

rm -rf "$OUT" && mkdir -p "$OUT/classes" "$OUT/dex"

# 1. Resources + manifest (assets plus the shared midiutil.py and Programs/)
cp -r assets "$OUT/assets"
cp ../shared/src/pulsekit/midiutil.py "$OUT/assets/"
# DrumMidi_CRT.jar (DrumMidi_CRT with an MP3 decoder) follows DrumMidi_CRT.java.
python3 ../tools/make_drummidi_jar.py
cp -r ../Programs "$OUT/assets/Programs"   # PyJav's Java / Python / Code menus
rm -f "$OUT/assets/Programs/Java/DK_Tool.java"   # DK_Tool needs Demucs: a computer only
rm -f "$OUT/assets/Programs/Java/LoRA_Trainer.java"   # LoRA training needs an NVIDIA GPU: a computer only
cp -r ../Prompts "$OUT/assets/Programs/Scripts"   # PyJav's Scripts menu (the repo's Prompts folder)
# SogniMusic, SogniChat, SogniVideo, SogniPedit, SogniPadd, SogniTextVideo, ImageUpscaler, Sogni_RTV, SogniVideoUpscale and SogniJoin carry a copy of shared SogniApi (programs see only rt.jar); keep them the same.
sogni_body() { sed -n '/--- SogniApi begin ---/,/--- SogniApi end ---/p' "$1" | sed 's/^ *//'; }
for prog in SogniMusic SogniChat SogniVideo SogniPedit SogniPadd SogniTextVideo ImageUpscaler Sogni_RTV SogniVideoUpscale SogniJoin; do
  if ! diff <(sogni_body ../shared/src/pulsekit/SogniApi.java) <(sogni_body ../Programs/Java/$prog.java) >/dev/null; then
    echo "Programs/Java/$prog.java's SogniApi copy differs from shared/src/pulsekit/SogniApi.java" >&2; exit 1
  fi
done
# JoinVideo.java carries a copy of SogniVideo's Mp4Join (programs are one file each); keep them the same.
mp4join() { sed -n '/--- Mp4Join begin ---/,/--- Mp4Join end ---/p' "$1"; }
if ! diff <(mp4join ../Programs/Java/SogniVideo.java) <(mp4join ../Programs/Java/JoinVideo.java) >/dev/null; then
  echo "Programs/Java/JoinVideo.java's Mp4Join copy differs from Programs/Java/SogniVideo.java" >&2; exit 1
fi
# shared Mp4Media (Extract audio) carries a copy of it too.
if ! diff <(mp4join ../Programs/Java/SogniVideo.java) <(mp4join ../shared/src/pulsekit/Mp4Media.java) >/dev/null; then
  echo "shared/src/pulsekit/Mp4Media.java's Mp4Join copy differs from Programs/Java/SogniVideo.java" >&2; exit 1
fi
# MidiDrumGen.java carries a copy of the style database (shared StyleDb); keep them the same.
style_rows() { grep -o '"[^"|]*|[a-z0-9]*|[0-9]*|[0-9]*|[0-9]*|[^"]*' "$1" | tr -d '"' | sed 's/\\n$//' | sort; }
if ! diff <(style_rows ../shared/src/pulsekit/StyleDb.java) <(style_rows ../Programs/Java/MidiDrumGen.java) >/dev/null; then
  echo "Programs/Java/MidiDrumGen.java's style table differs from shared/src/pulsekit/StyleDb.java" >&2; exit 1
fi
# Each bundled Java program must compile on the phone: the in-app compiler sees only
# assets/rt.jar (Java 8, no lambdas), so check them against it here.
for prog in ../Programs/Java/*.java; do
  mkdir -p "$OUT/program-check"
  javac -source 8 -target 8 -nowarn -encoding UTF-8 -Xlint:none -proc:none \
    -bootclasspath assets/rt.jar -classpath assets/rt.jar:assets/javax-midi.jar -d "$OUT/program-check" "$prog" \
    || { echo "$prog does not compile with PyJav's on-phone compiler (assets/rt.jar)" >&2; exit 1; }
done
rm -rf "$OUT/program-check"
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml \
  --min-sdk-version 24 --target-sdk-version 33 \
  -A "$OUT/assets" -o "$OUT/base.apk" "$OUT/res.zip"

# 2. Java sources
javac -source 8 -target 8 -nowarn -encoding UTF-8 -Xlint:none \
  -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d "$OUT/classes" \
  $(find src ../shared/src -name '*.java' ! -name Mp3Decode.java)

# 3. Dex (Mp3Decode/JLayer are desktop-only; Android decodes MP3 with MediaExtractor)
"$BT/d8" --release --min-api 24 --lib "$JAR" --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -j ../unsigned.apk classes*.dex)

# 3b. The plugin hosts (native/: clap_render.c, lv2_render.c, called through host_jni.c by ClapService), for arm64
# phones, built with the NDK (ndk;29 in the SDK, or ANDROID_NDK_HOME). Without an NDK the APK is
# built without it, and Plugins says the phone has no CLAP host.
NDK="${ANDROID_NDK_HOME:-$(ls -d "$SDK"/ndk/* 2>/dev/null | sort -V | tail -1)}"
CC="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android24-clang"
if [ -n "$NDK" ] && [ -x "$CC" ]; then
  mkdir -p "$OUT/native/lib/arm64-v8a"
  "$CC" -shared -fPIC -O2 -Wall -Inative -Inative/clap -Inative/lv2 -Wl,-z,max-page-size=16384 \
    -o "$OUT/native/lib/arm64-v8a/libpulsekitclap.so" native/clap_render.c native/lv2_render.c native/midi_wav.c native/host_jni.c -ldl -lm -llog
  # Stored, not compressed: Android maps the library from the APK as it is.
  (cd "$OUT/native" && zip -q -0 -r ../unsigned.apk lib)
else
  echo "WARNING: no Android NDK: Pulsekit.apk is built without its CLAP host (Plugins > CLAP cannot play)" >&2
fi

# 4. Align + sign (debug key is generated on first run)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
KS="${KEYSTORE:-debug.keystore}"
if [ ! -f "$KS" ]; then
  # A new key: the phone takes this APK only after Pulsekit is uninstalled. Put the kept key
  # (pulsekit-signing-key.keystore, SHA-256 7D:E9:57:70...) here as android/debug.keystore first.
  echo "WARNING: no $KS: making a new signing key; an installed Pulsekit will not update to this APK (restore the kept key first)" >&2
  keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/Pulsekit.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify "$OUT/Pulsekit.apk"
# A copy named with the version (Pulsekit-983.apk), the earlier numbered ones removed.
VER=$(grep -o 'versionName="[0-9]*' AndroidManifest.xml | grep -o '[0-9]*$')
rm -f "$OUT"/Pulsekit-[0-9]*.apk
cp "$OUT/Pulsekit.apk" "$OUT/Pulsekit-$VER.apk"
echo "Built $(pwd)/$OUT/Pulsekit.apk ($(pwd)/$OUT/Pulsekit-$VER.apk)"
