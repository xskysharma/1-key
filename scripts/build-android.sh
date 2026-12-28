#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUST_DIR="$ROOT_DIR/rust"
ANDROID_DIR="$ROOT_DIR/android"
JNI_OUT="$ANDROID_DIR/app/src/main/jniLibs"

echo "[1/4] Running Rust workspace unit tests..."
(cd "$RUST_DIR" && cargo test --workspace)

echo "[2/4] Ensuring Android Rust targets..."
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android

echo "[3/4] Building libonekey_jni.so for arm64-v8a, armeabi-v7a, x86_64..."
(cd "$RUST_DIR" && cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o "$JNI_OUT" build --release -p onekey-jni)

echo "[4/4] Assembling Android Debug APK..."
if [ -x "$ANDROID_DIR/gradlew" ]; then
  (cd "$ANDROID_DIR" && ./gradlew assembleOfflineDebug)
else
  (cd "$ANDROID_DIR" && gradle assembleOfflineDebug)
fi

echo "Done! Offline APK located in android/app/build/outputs/apk/offline/debug/"
