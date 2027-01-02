"""Run with: python3 tools/test-verify-release.py"""
import importlib.util
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("verify_release", Path(__file__).with_name("verify-release.py"))
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)

class ReleaseGateTests(unittest.TestCase):
    def setUp(self):
        self.reference = (gate.PACKAGE, 10006, "1.0.6")
        self.candidate = (gate.PACKAGE, 10007, "1.0.7")
        self.original = frozenset({"a" * 64})

    def verify(self, reference=None, candidate=None, reference_certs=None, candidate_certs=None, expected="1.0.7"):
        gate.compare(self.reference if reference is None else reference,
                     self.candidate if candidate is None else candidate,
                     self.original if reference_certs is None else reference_certs,
                     self.original if candidate_certs is None else candidate_certs,
                     expected)

    def test_valid(self):
        self.verify()

    def test_replacement_key_rejected(self):
        with self.assertRaises(gate.VerificationError):
            self.verify(candidate_certs=frozenset({"b" * 64}))

    def test_extra_signer_rejected(self):
        with self.assertRaises(gate.VerificationError):
            self.verify(candidate_certs=self.original | {"b" * 64})

    def test_missing_signer_rejected(self):
        with self.assertRaises(gate.VerificationError):
            self.verify(reference_certs=frozenset(), candidate_certs=frozenset())

    def test_different_package_rejected(self):
        with self.assertRaises(gate.VerificationError):
            self.verify(candidate=(gate.PACKAGE + ".dev", 10007, "1.0.7"))

    def test_mismatched_version_code_rejected(self):
        with self.assertRaises(gate.VerificationError):
            self.verify(candidate=(gate.PACKAGE, 4, "1.0.7"))

    def test_downgrade_rejected(self):
        with self.assertRaises(gate.VerificationError):
            self.verify(candidate=self.reference, expected="1.0.6")

    def test_version_name_mismatch_rejected(self):
        with self.assertRaises(gate.VerificationError):
            self.verify(candidate=(gate.PACKAGE, 10007, "1.0.8"))

    def test_previews_rejected(self):
        with self.assertRaises(gate.VerificationError):
            gate.version_code("1.0.7-preview")

    def test_badging_parse(self):
        self.assertEqual(gate.metadata("package: name='com.onewave.onekey' versionCode='10007' versionName='1.0.7'\nsdkVersion:'26'"), self.candidate)
        with self.assertRaises(gate.VerificationError):
            gate.metadata("no package information")

    def test_debuggable_rejected(self):
        with self.assertRaises(gate.VerificationError):
            gate.metadata("package: name='com.onewave.onekey' versionCode='10007' versionName='1.0.7'\nsdkVersion:'26'\napplication-debuggable")

    def test_sdk_regression_rejected(self):
        with self.assertRaises(gate.VerificationError):
            gate.metadata("package: name='com.onewave.onekey' versionCode='10007' versionName='1.0.7'\nsdkVersion:'28'")

    def test_certificate_parse(self):
        self.assertEqual(gate.certificate_set("Signer #1 certificate SHA-256 digest: " + "A" * 64), self.original)
        with self.assertRaises(gate.VerificationError):
            gate.certificate_set("no valid certificate")

if __name__ == "__main__":
    unittest.main(verbosity=2)
