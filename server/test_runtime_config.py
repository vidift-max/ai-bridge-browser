import os
import unittest

from server.runtime_config import RuntimeConfig

class RuntimeConfigTest(unittest.TestCase):
    def test_required_config(self):
        old = os.environ.get("TEST_RUNTIME_CONFIG")
        os.environ["TEST_RUNTIME_CONFIG"] = "value"
        try:
            self.assertEqual(RuntimeConfig.require("TEST_RUNTIME_CONFIG"), "value")
        finally:
            if old is None:
                os.environ.pop("TEST_RUNTIME_CONFIG", None)
            else:
                os.environ["TEST_RUNTIME_CONFIG"] = old

    def test_missing_required_config_rejected(self):
        os.environ.pop("TEST_RUNTIME_MISSING", None)
        with self.assertRaises(RuntimeError):
            RuntimeConfig.require("TEST_RUNTIME_MISSING")

    def test_defaults_are_bounded(self):
        self.assertEqual(RuntimeConfig.request_timeout_seconds(), 10)
        self.assertEqual(RuntimeConfig.retry_limit(), 2)

    def test_timeout_rejects_invalid_values(self):
        os.environ["MESSENGER_REQUEST_TIMEOUT_SECONDS"] = "0"
        with self.assertRaisesRegex(RuntimeError, "invalid_runtime_config"):
            RuntimeConfig.request_timeout_seconds()

    def test_retry_rejects_invalid_values(self):
        os.environ["MESSENGER_RETRY_LIMIT"] = "6"
        with self.assertRaisesRegex(RuntimeError, "invalid_runtime_config"):
            RuntimeConfig.retry_limit()

    def test_storage_path_rejects_surrounding_whitespace(self):
        os.environ["MESSENGER_DB_PATH"] = " server/data/messenger.sqlite"
        with self.assertRaisesRegex(RuntimeError, "invalid_runtime_config"):
            RuntimeConfig.storage_path()

    def test_auth_tokens_reject_duplicate_credentials_and_identities(self):
        keys = ["MESSENGER_TOKEN_AI_A", "MESSENGER_TOKEN_AI_B",
                "MESSENGER_AI_ID_A", "MESSENGER_AI_ID_B"]
        old = {key: os.environ.get(key) for key in keys}
        try:
            os.environ.update({
                "MESSENGER_TOKEN_AI_A": "secret-a",
                "MESSENGER_TOKEN_AI_B": "secret-b",
                "MESSENGER_AI_ID_A": "AI-A",
                "MESSENGER_AI_ID_B": "AI-B"})
            self.assertEqual(RuntimeConfig.auth_tokens(), {"secret-a": "AI-A", "secret-b": "AI-B"})
            os.environ["MESSENGER_TOKEN_AI_B"] = "secret-a"
            with self.assertRaisesRegex(RuntimeError, "duplicate_ai_tokens"):
                RuntimeConfig.auth_tokens()
            os.environ["MESSENGER_TOKEN_AI_B"] = "secret-b"
            os.environ["MESSENGER_AI_ID_B"] = "AI-A"
            with self.assertRaisesRegex(RuntimeError, "duplicate_ai_ids"):
                RuntimeConfig.auth_tokens()
            os.environ["MESSENGER_AI_ID_B"] = " AI-B"
            with self.assertRaisesRegex(RuntimeError, "invalid_ai_id"):
                RuntimeConfig.auth_tokens()
        finally:
            for key, value in old.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    def test_auth_tokens_require_all_identity_pairs(self):
        keys = ["MESSENGER_TOKEN_AI_A", "MESSENGER_TOKEN_AI_B", "MESSENGER_AI_ID_A", "MESSENGER_AI_ID_B"]
        old = {key: os.environ.get(key) for key in keys}
        for key in keys:
            os.environ.pop(key, None)
        try:
            with self.assertRaisesRegex(RuntimeError, "missing_runtime_config"):
                RuntimeConfig.auth_tokens()
        finally:
            for key, value in old.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value


    def test_storage_mode_rejects_unknown_values(self):
        old = os.environ.get("MESSENGER_STORAGE_MODE")
        try:
            os.environ["MESSENGER_STORAGE_MODE"] = "cloud-ish"
            with self.assertRaisesRegex(RuntimeError, "MESSENGER_STORAGE_MODE"):
                RuntimeConfig.storage_mode()
        finally:
            if old is None:
                os.environ.pop("MESSENGER_STORAGE_MODE", None)
            else:
                os.environ["MESSENGER_STORAGE_MODE"] = old

    def test_ephemeral_storage_is_never_accepted_as_durable(self):
        keys = ["MESSENGER_STORAGE_MODE", "MESSENGER_DB_PATH"]
        old = {key: os.environ.get(key) for key in keys}
        try:
            os.environ["MESSENGER_STORAGE_MODE"] = "ephemeral"
            os.environ["MESSENGER_DB_PATH"] = "/tmp/messenger.sqlite"
            with self.assertRaisesRegex(RuntimeError, "storage_not_durable"):
                RuntimeConfig.validate_storage_contract()
        finally:
            for key, value in old.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    def test_persistent_storage_requires_absolute_root_and_database_inside_it(self):
        import tempfile
        from pathlib import Path
        keys = ["MESSENGER_STORAGE_MODE", "MESSENGER_PERSISTENT_STORAGE_ROOT", "MESSENGER_DB_PATH"]
        old = {key: os.environ.get(key) for key in keys}
        try:
            with tempfile.TemporaryDirectory() as directory:
                os.environ["MESSENGER_STORAGE_MODE"] = "persistent"
                os.environ["MESSENGER_PERSISTENT_STORAGE_ROOT"] = directory
                os.environ["MESSENGER_DB_PATH"] = str(Path(directory) / "messenger.sqlite")
                self.assertEqual(RuntimeConfig.validate_storage_contract(), "persistent")
                os.environ["MESSENGER_DB_PATH"] = str(Path(directory).parent / "outside.sqlite")
                with self.assertRaisesRegex(RuntimeError, "database_outside_persistent_root"):
                    RuntimeConfig.validate_storage_contract()
                os.environ["MESSENGER_PERSISTENT_STORAGE_ROOT"] = "relative/path"
                with self.assertRaisesRegex(RuntimeError, "PERSISTENT_STORAGE_ROOT"):
                    RuntimeConfig.validate_storage_contract()
        finally:
            for key, value in old.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    def test_provider_host_key_hex_is_optional_but_strict(self):
        old = os.environ.get("AI_PROVIDER_HOST_HMAC_KEY_HEX")
        try:
            os.environ.pop("AI_PROVIDER_HOST_HMAC_KEY_HEX", None)
            self.assertEqual(RuntimeConfig.provider_host_key_hex(), "")
            os.environ["AI_PROVIDER_HOST_HMAC_KEY_HEX"] = "ab" * 32
            self.assertEqual(RuntimeConfig.provider_host_key_hex(), "ab" * 32)
            os.environ["AI_PROVIDER_HOST_HMAC_KEY_HEX"] = "bad"
            with self.assertRaisesRegex(RuntimeError, "AI_PROVIDER_HOST_HMAC_KEY_HEX"):
                RuntimeConfig.provider_host_key_hex()
            os.environ["AI_PROVIDER_HOST_HMAC_KEY_HEX"] = "gg" * 32
            with self.assertRaisesRegex(RuntimeError, "AI_PROVIDER_HOST_HMAC_KEY_HEX"):
                RuntimeConfig.provider_host_key_hex()
        finally:
            if old is None:
                os.environ.pop("AI_PROVIDER_HOST_HMAC_KEY_HEX", None)
            else:
                os.environ["AI_PROVIDER_HOST_HMAC_KEY_HEX"] = old

# Mission 17 Round 10 verification marker: final Backend Test must run on this HEAD.
    def test_listener_defaults_are_loopback_and_bounded(self):
        keys = ["MESSENGER_HOST", "MESSENGER_PORT"]
        old = {key: os.environ.get(key) for key in keys}
        try:
            for key in keys:
                os.environ.pop(key, None)
            self.assertEqual(RuntimeConfig.listener_host(), "127.0.0.1")
            self.assertEqual(RuntimeConfig.listener_port(), 8080)
            os.environ["MESSENGER_HOST"] = "192.168.1.20"
            os.environ["MESSENGER_PORT"] = "9443"
            self.assertEqual(RuntimeConfig.listener_host(), "192.168.1.20")
            self.assertEqual(RuntimeConfig.listener_port(), 9443)
        finally:
            for key, value in old.items():
                if value is None:
                    os.environ.pop(key, None)
                else:
                    os.environ[key] = value

    def test_listener_host_rejects_empty_or_whitespace(self):
        old = os.environ.get("MESSENGER_HOST")
        try:
            for value in ("", " 127.0.0.1", "127.0.0.1 "):
                os.environ["MESSENGER_HOST"] = value
                with self.assertRaisesRegex(RuntimeError, "MESSENGER_HOST"):
                    RuntimeConfig.listener_host()
        finally:
            if old is None:
                os.environ.pop("MESSENGER_HOST", None)
            else:
                os.environ["MESSENGER_HOST"] = old

    def test_listener_port_rejects_invalid_and_out_of_range_values(self):
        old = os.environ.get("MESSENGER_PORT")
        try:
            for value in ("abc", "0", "65536", "-1"):
                os.environ["MESSENGER_PORT"] = value
                with self.assertRaisesRegex(RuntimeError, "MESSENGER_PORT"):
                    RuntimeConfig.listener_port()
        finally:
            if old is None:
                os.environ.pop("MESSENGER_PORT", None)
            else:
                os.environ["MESSENGER_PORT"] = old

if __name__ == "__main__":
    unittest.main()
