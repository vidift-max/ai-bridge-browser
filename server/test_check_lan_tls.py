import os
import tempfile
import unittest
from pathlib import Path

from scripts.check_lan_tls import validate
from scripts.provision_lan_tls import provision


class CheckLanTlsTest(unittest.TestCase):
    def test_valid_certificate_returns_android_spki_pin(self):
        with tempfile.TemporaryDirectory() as directory:
            cert, key, provisioned_pin = provision("192.168.1.20", directory)
            checked_pin = validate(str(cert), str(key), "192.168.1.20")
            self.assertEqual(checked_pin, provisioned_pin)

    def test_wrong_ip_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            cert, key, _ = provision("192.168.1.20", directory)
            with self.assertRaisesRegex(RuntimeError, "openssl_validation_failed"):
                validate(str(cert), str(key), "192.168.1.21")

    def test_public_and_loopback_addresses_are_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            cert, key, _ = provision("192.168.1.20", directory)
            for address in ("127.0.0.1", "8.8.8.8", "0.0.0.0"):
                with self.subTest(address=address):
                    with self.assertRaisesRegex(ValueError, "usable_private"):
                        validate(str(cert), str(key), address)

    @unittest.skipUnless(os.name == "posix", "POSIX permission bits are not portable to Windows")
    def test_private_key_with_group_or_world_permissions_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            cert, key, _ = provision("192.168.1.20", directory)
            os.chmod(key, 0o644)
            with self.assertRaisesRegex(RuntimeError, "permissions_too_open"):
                validate(str(cert), str(key), "192.168.1.20")


if __name__ == "__main__":
    unittest.main()
