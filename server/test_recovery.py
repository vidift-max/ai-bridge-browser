import sqlite3
import tempfile
import unittest
from pathlib import Path

from recovery import (
    verify_messenger_data_consistency,
    verify_messenger_schema,
    verify_sqlite_recovery,
)
from server.sqlite_store import SQLiteMessengerStore


def create_schema(path: Path, version: str, *, include_kind: bool = True, kind: str = "GROUP"):
    kind_column = ", kind TEXT" if include_kind else ""
    kind_value = ", ?" if include_kind else ""
    with sqlite3.connect(path) as connection:
        connection.executescript("""
            CREATE TABLE schema_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL);
            CREATE TABLE conversations (
                conversation_id TEXT PRIMARY KEY,
                member_ai_ids TEXT NOT NULL
                %s
            );
            CREATE TABLE messages (
                message_id TEXT PRIMARY KEY, conversation_id TEXT NOT NULL,
                sender_ai_id TEXT NOT NULL, recipient_ai_ids TEXT NOT NULL,
                body TEXT NOT NULL, client_request_id TEXT NOT NULL,
                sequence INTEGER NOT NULL
            );
            CREATE TABLE idempotency (
                sender_ai_id TEXT NOT NULL, client_request_id TEXT NOT NULL,
                message_id TEXT NOT NULL, PRIMARY KEY(sender_ai_id, client_request_id)
            );
            CREATE TABLE acknowledgements (
                message_id TEXT NOT NULL, ai_id TEXT NOT NULL,
                PRIMARY KEY(message_id, ai_id)
            );
            CREATE UNIQUE INDEX idx_messages_conversation_sequence
                ON messages(conversation_id, sequence);
        """ % kind_column)
        connection.execute("INSERT INTO schema_meta VALUES('version', ?)", (version,))
        if include_kind:
            connection.execute(
                "INSERT INTO conversations(conversation_id, member_ai_ids, kind) VALUES(?,?,?)",
                ("room-ab", "AI-01,AI-02", kind),
            )
        else:
            connection.execute(
                "INSERT INTO conversations(conversation_id, member_ai_ids) VALUES(?,?)",
                ("room-ab", "AI-01,AI-02"),
            )
        connection.execute(
            "INSERT INTO messages VALUES(?,?,?,?,?,?,?)",
            ("m-1", "room-ab", "AI-01", "AI-02", "hello", "req-1", 1),
        )
        connection.execute("INSERT INTO idempotency VALUES(?,?,?)", ("AI-01", "req-1", "m-1"))
        connection.execute("INSERT INTO acknowledgements VALUES(?,?)", ("m-1", "AI-02"))


class RecoveryTests(unittest.TestCase):
    def test_valid_sqlite_database_recovers(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "messenger.sqlite"
            with sqlite3.connect(path) as connection:
                connection.execute("CREATE TABLE messages (id TEXT PRIMARY KEY)")
            self.assertEqual(verify_sqlite_recovery(str(path)), (True, "STORAGE_RECOVERY_OK"))

    def test_missing_database_is_unavailable(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "missing.sqlite"
            self.assertEqual(verify_sqlite_recovery(str(path)), (False, "STORAGE_UNAVAILABLE"))

    def test_schema_v1_is_accepted_and_legacy_rooms_are_group(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "v1.sqlite"
            create_schema(path, "1", include_kind=False)
            self.assertEqual(verify_messenger_schema(str(path)), (True, "RESTORE_SCHEMA_COMPATIBLE"))
            self.assertEqual(verify_messenger_data_consistency(str(path)), (True, "RESTORE_DATA_CONSISTENT"))

    def test_schema_v2_is_accepted(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "v2.sqlite"
            store = SQLiteMessengerStore(str(path))
            store.save_conversation("room-ab", ["AI-01", "AI-02"], "PRIVATE")
            store.close()
            self.assertEqual(verify_messenger_schema(str(path)), (True, "RESTORE_SCHEMA_COMPATIBLE"))
            self.assertEqual(verify_messenger_data_consistency(str(path)), (True, "RESTORE_DATA_CONSISTENT"))

    def test_v2_without_kind_column_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "v2-no-kind.sqlite"
            create_schema(path, "2", include_kind=False)
            self.assertEqual(verify_messenger_schema(str(path)), (False, "RESTORE_SCHEMA_UNSUPPORTED"))

    def test_v2_invalid_kind_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "v2-invalid-kind.sqlite"
            create_schema(path, "2", kind="UNKNOWN")
            self.assertEqual(verify_messenger_data_consistency(str(path)), (False, "RESTORE_DATA_CONVERSATION_INVALID"))

    def test_v2_null_kind_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "v2-null-kind.sqlite"
            create_schema(path, "2", kind=None)
            self.assertEqual(verify_messenger_data_consistency(str(path)), (False, "RESTORE_DATA_CONVERSATION_INVALID"))

    def test_v2_private_room_requires_exactly_two_members(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "v2-private-invalid.sqlite"
            create_schema(path, "2", kind="PRIVATE")
            with sqlite3.connect(path) as connection:
                connection.execute(
                    "UPDATE conversations SET member_ai_ids='AI-01,AI-02,AI-03' WHERE conversation_id='room-ab'"
                )
            self.assertEqual(verify_messenger_data_consistency(str(path)), (False, "RESTORE_DATA_CONVERSATION_INVALID"))

    def test_unknown_schema_version_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "v3.sqlite"
            create_schema(path, "3")
            self.assertEqual(verify_messenger_schema(str(path)), (False, "RESTORE_SCHEMA_UNSUPPORTED"))

    def test_recovery_validation_does_not_modify_original(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "readonly.sqlite"
            create_schema(path, "2")
            before = path.read_bytes()
            verify_messenger_schema(str(path))
            verify_messenger_data_consistency(str(path))
            self.assertEqual(path.read_bytes(), before)

    def test_corrupt_database_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "corrupt.sqlite"
            path.write_bytes(b"not a sqlite database")
            self.assertEqual(verify_messenger_schema(str(path)), (False, "RESTORE_SCHEMA_UNSUPPORTED"))
            self.assertEqual(verify_messenger_data_consistency(str(path)), (False, "RESTORE_DATA_UNREADABLE"))


if __name__ == "__main__":
    unittest.main()
