#!/usr/bin/env python3
"""Offline release gate. Requires two signed APKs and Android Build Tools.
No private key, password or network connection is needed or used.
"""
from __future__ import annotations

import argparse
import hashlib
import re
import subprocess
import sys
from pathlib import Path

PACKAGE = "com.onewave.onekey"
MIN_SDK = 26
# Published GitHub digest for the v1.0.6 production APK (not a certificate).
V106_SHA256 = "128cf218474e648200b456f105c8ee45c520061d08dc7f19236c5529f775af1c"

class VerificationError(Exception):
    pass

def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()

def command(program: str | Path, *args: str) -> str:
    # Use the signer JAR directly on both Windows and Unix, without a shell.
    result = subprocess.run([str(program), *args], capture_output=True, text=True, check=False)
    if result.returncode:
        raise VerificationError(f"{Path(program).name} failed ({result.returncode}): {result.stderr.strip() or result.stdout.strip()}")
    return result.stdout

def metadata(badging: str) -> tuple[str, int, str]:
    match = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", badging, re.M)
    if not match:
        raise VerificationError("Could not read APK package and version.")
    if not re.search(r"^sdkVersion:'26'$", badging, re.M):
        raise VerificationError("APK must preserve Android 8 (API 26) minimum support.")
    if re.search(r"^application-debuggable", badging, re.M):
        raise VerificationError("Debuggable APKs cannot be published as stable releases.")
    return match[1], int(match[2]), match[3]

def certificate_set(verification: str) -> frozenset[str]:
    certificates = re.findall(r"^Signer #\d+ certificate SHA-256 digest:\s*([0-9a-fA-F]{64})\s*$", verification, re.M)
    if not certificates:
        raise VerificationError("No signing certificate SHA-256 digest was reported.")
    return frozenset(cert.lower() for cert in certificates)

def version_code(version: str) -> int:
    match = re.fullmatch(r"(0|[1-9]\d*)\.(0|[1-9]\d?)\.(0|[1-9]\d?)", version)
    if not match:
        raise VerificationError("A stable release requires a numeric major.minor.patch version.")
    major, minor, patch = map(int, match.groups())
    return major * 10000 + minor * 100 + patch

def compare(reference: tuple[str, int, str], candidate: tuple[str, int, str],
            reference_certs: frozenset[str], candidate_certs: frozenset[str],
            expected_version: str) -> None:
    if reference[0] != PACKAGE or candidate[0] != PACKAGE:
        raise VerificationError(f"Both APKs must use the production package {PACKAGE}.")
    if reference[1] != version_code(reference[2]) or candidate[1] != version_code(expected_version):
        raise VerificationError("Version code does not follow the production version scheme.")
    if candidate[2] != expected_version or candidate[1] <= reference[1]:
        raise VerificationError("Candidate version must match the intended release and be newer than the stable APK.")
    if not reference_certs or reference_certs != candidate_certs:
        raise VerificationError("Signing certificate mismatch. Do not publish this APK.")

def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--reference", type=Path, required=True, help="Previously published production APK")
    parser.add_argument("--previous-version", default="1.0.6", help="Latest published stable version; update this for later releases")
    parser.add_argument("--candidate", type=Path, required=True, help="Candidate APK signed locally with original key")
    parser.add_argument("--version", required=True, help="Intended stable version, e.g. 1.0.7")
    parser.add_argument("--build-tools", type=Path, required=True, help="Android SDK build-tools version directory")
    args = parser.parse_args()
    try:
        if version_code(args.previous_version) < 10006 or version_code(args.version) <= version_code(args.previous_version):
            raise VerificationError("Candidate must be newer than the latest stable release.")
        for path in (args.reference, args.candidate):
            if not path.is_file():
                raise VerificationError(f"APK not found: {path}")
        reference_path, candidate_path = args.reference.resolve(), args.candidate.resolve()
        if reference_path == candidate_path:
            raise VerificationError("Reference and candidate must be different files.")
        if candidate_path.name != f"1-key-{args.version}.apk":
            raise VerificationError("Candidate filename does not match the OTA asset naming convention.")
        if sha256(reference_path) != V106_SHA256:
            raise VerificationError("Reference APK must be the original published v1.0.6 file.")
        is_windows = sys.platform == "win32"
        signer = args.build_tools.resolve() / "lib" / "apksigner.jar"
        aapt = args.build_tools.resolve() / ("aapt2.exe" if is_windows else "aapt2")
        for tool in (signer, aapt):
            if not tool.is_file():
                raise VerificationError(f"Android Build Tools executable not found: {tool}")
        def inspect(path: Path):
            certs = certificate_set(command("java", "-jar", str(signer), "verify", "--verbose", "--print-certs", "--min-sdk-version", str(MIN_SDK), str(path)))
            info = metadata(command(aapt, "dump", "badging", str(path)))
            return info, certs
        reference, reference_certs = inspect(reference_path)
        candidate, candidate_certs = inspect(candidate_path)
        if reference != (PACKAGE, 10006, "1.0.6"):
            raise VerificationError("Reference metadata does not match v1.0.6.")
        compare(reference, candidate, reference_certs, candidate_certs, args.version)
        print(f"PASS: {PACKAGE} {candidate[2]} (version code {candidate[1]})")
        print("Original certificate SHA-256: " + ", ".join(sorted(candidate_certs)))
        print("Candidate APK SHA-256: " + sha256(candidate_path))
        print("Signature and upgrade identity checks passed. Device testing and release approval are still required.")
    except (VerificationError, OSError) as exc:
        print(f"RELEASE BLOCKED: {exc}", file=sys.stderr)
        return 1
    return 0

if __name__ == "__main__":
    sys.exit(main())
