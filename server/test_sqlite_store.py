import tempfile
import unittest
from server.sqlite_store import SQLiteMessengerStore

class SQLiteStoreTest(unittest.TestCase):
    def test_schema_and_restart_recovery(self):
        with tempfile.NamedTemporaryFile(suffix=".sqlite") as f:
            store=SQLiteMessengerStore(f.name)
            store.save_conversation("room-1", ["AI-B","AI-A"])
            store.save_message(("m-1","room-1","AI-A",("AI-B",),"hello","req-1",1))
            store.save_idempotency("AI-A","req-1","m-1")
            store.save_ack("m-1","AI-B")
            store.close()

            reopened=SQLiteMessengerStore(f.name)
            self.assertEqual(reopened.load_conversations()["room-1"], {"AI-A","AI-B"})
            self.assertEqual(reopened.load_messages()[0]["message_id"], "m-1")
            self.assertEqual(reopened.find_idempotency("AI-A","req-1"), "m-1")
            self.assertEqual(reopened.load_acknowledgements()["m-1"], {"AI-B"})
            reopened.close()

    def test_conversation_kind_persists_across_restart(self):
        with tempfile.NamedTemporaryFile(suffix=".sqlite") as f:
            first = SQLiteMessengerStore(f.name)
            first.save_conversation("private-room", ["AI-A", "AI-B"], "PRIVATE")
            first.save_conversation("group-room", ["AI-A", "AI-B"], "GROUP")
            first.close()
            second = SQLiteMessengerStore(f.name)
            self.assertEqual(second.load_conversation_kinds(), {"private-room": "PRIVATE", "group-room": "GROUP"})
            second.close()

    def test_legacy_schema_migrates_without_promoting_rooms_to_private(self):
        with tempfile.NamedTemporaryFile(suffix=".sqlite") as f:
            import sqlite3
            conn = sqlite3.connect(f.name)
            conn.executescript("CREATE TABLE schema_meta (key TEXT PRIMARY KEY, value TEXT NOT NULL); INSERT INTO schema_meta VALUES('version','1'); CREATE TABLE conversations (conversation_id TEXT PRIMARY KEY, member_ai_ids TEXT NOT NULL); INSERT INTO conversations VALUES('legacy-room','AI-A,AI-B');")
            conn.commit()
            conn.close()
            migrated = SQLiteMessengerStore(f.name)
            self.assertEqual(migrated.load_conversation_kinds()["legacy-room"], "GROUP")
            self.assertEqual(migrated.load_conversations()["legacy-room"], {"AI-A", "AI-B"})
            migrated.close()

    def test_memory_store_is_valid_for_unit_tests(self):
        store=SQLiteMessengerStore(":memory:")
        self.assertEqual(store.load_conversations(), {})
        store.close()

if __name__ == "__main__":
    unittest.main()
