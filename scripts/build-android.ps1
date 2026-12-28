# 1-Key Windows Build Script (Rust NDK -> Android APK)
# Prerequisites: rustup, cargo-ndk, Android SDK + NDK (ANDROID_NDK_HOME), JDK 17, Gradle
$ErrorActionPreference = "Stop"

$Root = Split-Path -Parent $PSScriptRoot
$RustDir = Join-Path $Root "rust"
$AndroidDir = Join-Path $Root "android"
$JniOut = Join-Path $AndroidDir "app\src\main\jniLibs"

Write-Host "[1/4] Verifying Rust workspace tests..." -ForegroundColor Cyan
Push-Location $RustDir
cargo test --workspace

Write-Host "[2/4] Ensuring Android Rust targets are installed..." -ForegroundColor Cyan
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android

Write-Host "[3/4] Compiling Rust libonekey_jni.so via cargo-ndk..." -ForegroundColor Cyan
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o $JniOut build --release -p onekey-jni
Pop-Location

Write-Host "[4/4] Building Android APK..." -ForegroundColor Cyan
Push-Location $AndroidDir
if (Test-Path ".\gradlew.bat") {
    .\gradlew.bat assembleOfflineDebug
} else {
    gradle assembleOfflineDebug
}
Pop-Location

Write-Host "Done! Offline zero-tracking APK ready under android\app\build\outputs\apk\offline\debug\" -ForegroundColor Green
