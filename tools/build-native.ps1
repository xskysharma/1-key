# Build all four Rust libraries for Android and place them in the app.
# Usage: pwsh tools/build-native.ps1 [-Sdk FOLDER] [-Only engine,grammar,translate,voice] [-Jobs N]
param([string]$Sdk = $env:ANDROID_HOME, [string[]]$Only = @('engine', 'grammar', 'translate', 'voice'), [int]$Jobs = 4)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$ndk = "$Sdk/ndk/30.0.16248370"
if (-not (Test-Path $ndk)) { throw "NDK 30.0.16248370 was not found in $Sdk. Set ANDROID_HOME or pass -Sdk." }
$bin = (Get-ChildItem "$ndk/toolchains/llvm/prebuilt/*/bin" -Directory | Select-Object -First 1).FullName
$cmd, $exe = if ($IsWindows) { '.cmd', '.exe' } else { '', '' }
$abis = [ordered]@{
    'arm64-v8a'   = 'aarch64-linux-android', 'aarch64-linux-android26'
    'armeabi-v7a' = 'armv7-linux-androideabi', 'armv7a-linux-androideabi26'
    'x86_64'      = 'x86_64-linux-android', 'x86_64-linux-android26'
}
# Speech needs a 64-bit processor, and translation is tested on ARM only.
$where = @{ engine = @($abis.Keys); grammar = @($abis.Keys); voice = 'arm64-v8a', 'x86_64'; translate = @('arm64-v8a') }
foreach ($v in $abis.Values) {
    $u = $v[0].Replace('-', '_')
    Set-Item "env:CC_$u" "$bin/$($v[1])-clang$cmd"
    Set-Item "env:CXX_$u" "$bin/$($v[1])-clang++$cmd"
    Set-Item "env:AR_$u" "$bin/llvm-ar$exe"
    Set-Item "env:CARGO_TARGET_$($u.ToUpper())_LINKER" "$bin/$($v[1])-clang$cmd"
}
$env:ANDROID_NDK_ROOT = $ndk
$env:CARGO_NDK_PLATFORM = '26'
$env:CMAKE_GENERATOR = 'Ninja'
$env:CMAKE_POLICY_VERSION_MINIMUM = '3.5'
$env:CMAKE_BUILD_PARALLEL_LEVEL = $Jobs

# A list given on the command line of pwsh arrives as one piece.
foreach ($crate in $Only -split ',') {
    # Android 15 and later need libraries aligned to 16 KB pages.
    $env:RUSTFLAGS = '-C link-arg=-Wl,-z,max-page-size=16384'
    if ($crate -eq 'translate') {
        # New compilers refuse one line of an older SentencePiece.
        $piece = "$root/vendor/bergamot-sys/bergamot-translator/3rd_party/marian-dev/src/3rd_party/sentencepiece"
        if (-not (Test-Path "$piece/src")) { throw 'Run: git submodule update --init --recursive' }
        git -C $piece apply --check "$PSScriptRoot/sentencepiece.patch" 2>$null
        if ($LASTEXITCODE -eq 0) { git -C $piece apply "$PSScriptRoot/sentencepiece.patch" }
        $builtins = (Get-ChildItem "$ndk/toolchains/llvm/prebuilt/*/lib/clang/*/lib/linux/libclang_rt.builtins-aarch64-android.a" | Select-Object -First 1).FullName.Replace('\', '/')
        $env:RUSTFLAGS += " -C link-arg=$builtins"
    }
    $build = 'build', '--release', '--lib', '--locked', '--jobs', $Jobs, '--manifest-path', "$root/$crate/Cargo.toml", '--target-dir', "$root/build/rust/$crate"
    foreach ($abi in $where[$crate]) { $build += '--target', $abis[$abi][0] }
    cargo @build
    if ($LASTEXITCODE -ne 0) { throw "$crate did not build." }
    $name = if ($crate -eq 'engine') { 'libonekey.so' } else { "libonekey_$crate.so" }
    foreach ($abi in $where[$crate]) {
        $folder = New-Item -ItemType Directory -Force "$root/app/src/main/jniLibs/$abi"
        Copy-Item "$root/build/rust/$crate/$($abis[$abi][0])/release/$name" $folder -Force
        if ($crate -eq 'translate') { Copy-Item (Get-ChildItem "$ndk/toolchains/llvm/prebuilt/*/sysroot/usr/lib/aarch64-linux-android/libc++_shared.so").FullName $folder -Force }
        "$crate $abi"
    }
}
