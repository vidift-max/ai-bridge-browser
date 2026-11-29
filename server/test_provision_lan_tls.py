import tempfile
import unittest
from pathlib import Path

from scripts.provision_lan_tls import provision, validate_lan_ip


class LanTlsProvisioningTest(unittest.TestCase):
    def test_accepts_private_ipv4_and_ipv6(self):
        self.assertEqual(str(validate_lan_ip("192.168.1.20")), "192.168.1.20")
        self.assertEqual(str(validate_lan_ip("fd00::20")), "fd00::20")

    def test_accepts_link_local_address(self):
        self.assertEqual(str(validate_lan_ip("169.254.10.2")), "169.254.10.2")

    def test_rejects_loopback_unspecified_public_and_special_addresses(self):
        for value in ("127.0.0.1", "::1", "0.0.0.0", "::",
                      "8.8.8.8", "224.0.0.1", "255.255.255.255"):
            with self.subTest(value=value):
                with self.assertRaises(ValueError):
                    validate_lan_ip(value)

    def test_rejects_hostnames_and_whitespace(self):
        for value in ("localhost", "messenger.local", " 192.168.1.2", ""):
            with self.subTest(value=value):
                with self.assertRaises(ValueError):
                    validate_lan_ip(value)

    def test_provision_refuses_to_overwrite_existing_material(self):
        with tempfile.TemporaryDirectory() as directory:
            key = Path(directory) / "messenger-server.key"
            key.write_text("do-not-overwrite", encoding="utf-8")
            with self.assertRaises(FileExistsError):
                provision("192.168.1.20", directory)
            self.assertEqual(key.read_text(encoding="utf-8"), "do-not-overwrite")


if __name__ == "__main__":
    unittest.main()
