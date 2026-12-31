#!/bin/sh
# build.sh: the APK, for phones (ABIS="arm64-v8a x86_64" for an emulator too), from the game libraries already in build/android/<abi> (ports/gba/module/build.sh)
set -e
cd "$(dirname "$0")"; P=${1:-yugioh}
B=build/android; rm -rf $B/jni; mkdir -p $B/assets/$P $B/licenses/licenses; rm -rf $B/assets/$P/pack/covers
[ -z "$COVERS" ] || { mkdir -p $B/assets/$P/pack/covers; cp pack/$P/covers/*.webp $B/assets/$P/pack/covers/; } # COVERS=1: box art inside, for an APK that is not published
for a in ${ABIS:-arm64-v8a}; do [ ! -d $B/$a ] || { mkdir -p $B/jni/$a; for l in $(grep -o '"lib": *"[^"]*"' pack/$P/assets/pack/pack.json | cut -d'"' -f4); do cp $B/$a/lib$l.so $B/jni/$a/; done; }; done # only the games of pack.json
cp licenses/* $B/licenses/licenses/
export ANDROID_HOME=${ANDROID_HOME:-$HOME/Android/Sdk} JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}
GRADLE=${GRADLE:-$(ls ~/.gradle/wrapper/dists/gradle-8.14.3-bin/*/gradle-8.14.3/bin/gradle 2>/dev/null || echo gradle)}
nice "$GRADLE" -q -p android assembleRelease -Ppack=$P
ls -la android/app/build/outputs/apk/release/*.apk
