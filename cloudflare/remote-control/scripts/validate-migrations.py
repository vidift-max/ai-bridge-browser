#!/usr/bin/env python3
"""Apply the D1 SQL migrations in SQLite and verify the command-table rebuild."""
from pathlib import Path
import sqlite3

root = Path(__file__).resolve().parents[1]
migrations = root / "migrations"
db = sqlite3.connect(":memory:")
db.execute("PRAGMA foreign_keys = ON")


def apply(name: str) -> None:
    sql = (migrations / name).read_text(encoding="utf-8")
    db.executescript(sql)


apply("0001_remote_control.sql")
db.execute(
    """INSERT INTO remote_pairings
       (pairing_id,pairing_code_sha256,owner_ai_id,status,code_expires_at,
        expires_at,created_at,last_sequence)
       VALUES(?,?,?,?,?,?,?,?)""",
    ("00000000-0000-4000-8000-000000000001", "a" * 64, "AI-01",
     "ACTIVE", 2000, 3000, 1000, 1),
)
db.execute(
    """INSERT INTO remote_commands
       (command_id,pairing_id,sequence,sender_ai_id,command_type,payload_json,
        issued_at,expires_at,created_at)
       VALUES(?,?,?,?,?,?,?,?,?)""",
    ("00000000-0000-4000-8000-000000000002",
     "00000000-0000-4000-8000-000000000001", 1, "AI-02", "BACK", "{}",
     1000, 1030, 1000),
)

for migration in (
    "0002_remote_audio_signaling.sql",
    "0003_remote_screen_signaling.sql",
    "0004_remote_ai_credentials.sql",
    "0005_remote_control_toggle_commands.sql",
):
    apply(migration)

preserved = db.execute(
    "SELECT command_type,sequence FROM remote_commands WHERE sequence=1"
).fetchone()
assert preserved == ("BACK", 1), f"existing command was not preserved: {preserved}"

for sequence, command in ((2, "ENABLE_CONTROL"), (3, "DISABLE_CONTROL")):
    db.execute(
        """INSERT INTO remote_commands
           (command_id,pairing_id,sequence,sender_ai_id,command_type,payload_json,
            issued_at,expires_at,created_at)
           VALUES(?,?,?,?,?,?,?,?,?)""",
        (f"00000000-0000-4000-8000-{sequence + 100:012d}",
         "00000000-0000-4000-8000-000000000001", sequence, "AI-02",
         command, "{}", 1000, 1030, 1000),
    )

try:
    db.execute(
        """INSERT INTO remote_commands
           (command_id,pairing_id,sequence,sender_ai_id,command_type,payload_json,
            issued_at,expires_at,created_at)
           VALUES(?,?,?,?,?,?,?,?,?)""",
        ("00000000-0000-4000-8000-000000000099",
         "00000000-0000-4000-8000-000000000001", 99, "AI-02",
         "EXECUTE_SHELL", "{}", 1000, 1030, 1000),
    )
except sqlite3.IntegrityError:
    pass
else:
    raise AssertionError("D1 CHECK unexpectedly accepted EXECUTE_SHELL")

violations = db.execute("PRAGMA foreign_key_check").fetchall()
assert not violations, f"foreign-key violations after migrations: {violations}"
print("PASS: migrations 0001-0005 apply; legacy rows survive; toggle commands persist; unknown command rejected; foreign keys valid.")
