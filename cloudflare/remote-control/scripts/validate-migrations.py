#!/usr/bin/env python3
"""Apply D1 migrations in isolated SQLite and assert schema/data invariants."""
from pathlib import Path
import sqlite3

root = Path(__file__).resolve().parents[1]
migrations = root / "migrations"
db = sqlite3.connect(":memory:")
db.execute("PRAGMA foreign_keys = ON")


def apply(name: str) -> None:
    db.executescript((migrations / name).read_text(encoding="utf-8"))


apply("0001_remote_control.sql")
pairing = "00000000-0000-4000-8000-000000000001"
db.execute(
    """INSERT INTO remote_pairings
       (pairing_id,pairing_code_sha256,owner_ai_id,status,code_expires_at,
        expires_at,created_at,last_sequence)
       VALUES(?,?,?,?,?,?,?,?)""",
    (pairing, "a" * 64, "AI-01", "ACTIVE", 2000, 3000, 1000, 1),
)
legacy = ("00000000-0000-4000-8000-000000000002", pairing, 1, "AI-02",
          "BACK", "{}", 1000, 1030, 1000)
db.execute(
    """INSERT INTO remote_commands
       (command_id,pairing_id,sequence,sender_ai_id,command_type,payload_json,
        issued_at,expires_at,created_at) VALUES(?,?,?,?,?,?,?,?,?)""",
    legacy,
)
original_indexes = {
    row[0] for row in db.execute(
        "SELECT name FROM sqlite_master WHERE type='index' AND tbl_name='remote_commands' AND sql IS NOT NULL"
    )
}
original_triggers = {
    row[0] for row in db.execute(
        "SELECT name FROM sqlite_master WHERE type='trigger' AND tbl_name='remote_commands'"
    )
}

for migration in (
    "0002_remote_audio_signaling.sql",
    "0003_remote_screen_signaling.sql",
    "0004_remote_ai_credentials.sql",
    "0005_remote_control_toggle_commands.sql",
):
    apply(migration)

preserved = db.execute(
    """SELECT command_id,pairing_id,sequence,sender_ai_id,command_type,
              payload_json,issued_at,expires_at,created_at
       FROM remote_commands WHERE command_id=?""", (legacy[0],)
).fetchone()
assert preserved == legacy, f"legacy command row changed: {preserved}"
new_indexes = {
    row[0] for row in db.execute(
        "SELECT name FROM sqlite_master WHERE type='index' AND tbl_name='remote_commands' AND sql IS NOT NULL"
    )
}
new_triggers = {
    row[0] for row in db.execute(
        "SELECT name FROM sqlite_master WHERE type='trigger' AND tbl_name='remote_commands'"
    )
}
assert original_indexes == new_indexes, f"remote_commands indexes changed: {original_indexes} -> {new_indexes}"
assert original_triggers == new_triggers, f"remote_commands triggers changed: {original_triggers} -> {new_triggers}"
foreign_keys = db.execute("PRAGMA foreign_key_list(remote_commands)").fetchall()
assert any(row[2] == "remote_pairings" and row[3] == "pairing_id" for row in foreign_keys), foreign_keys

for sequence, command in ((2, "ENABLE_CONTROL"), (3, "DISABLE_CONTROL")):
    db.execute(
        """INSERT INTO remote_commands
           (command_id,pairing_id,sequence,sender_ai_id,command_type,payload_json,
            issued_at,expires_at,created_at) VALUES(?,?,?,?,?,?,?,?,?)""",
        (f"00000000-0000-4000-8000-{sequence + 100:012d}", pairing,
         sequence, "AI-02", command, "{}", 1000, 1030, 1000),
    )

try:
    db.execute(
        """INSERT INTO remote_commands
           (command_id,pairing_id,sequence,sender_ai_id,command_type,payload_json,
            issued_at,expires_at,created_at) VALUES(?,?,?,?,?,?,?,?,?)""",
        ("00000000-0000-4000-8000-000000000099", pairing, 99, "AI-02",
         "EXECUTE_SHELL", "{}", 1000, 1030, 1000),
    )
except sqlite3.IntegrityError:
    pass
else:
    raise AssertionError("D1 CHECK unexpectedly accepted EXECUTE_SHELL")

# Credential storage must be digest-only and enforce one active credential per AI.
credential = ("00000000-0000-4000-8000-000000000010", "AI-01", "b" * 64, "ACTIVE", 1000)
db.execute(
    """INSERT INTO remote_ai_credentials
       (credential_id,ai_id,token_sha256,status,created_at) VALUES(?,?,?,?,?)""",
    credential,
)
try:
    db.execute(
        """INSERT INTO remote_ai_credentials
           (credential_id,ai_id,token_sha256,status,created_at)
           VALUES(?,?,?,?,?)""",
        ("00000000-0000-4000-8000-000000000011", "AI-01", "c" * 64, "ACTIVE", 1001),
    )
except sqlite3.IntegrityError:
    pass
else:
    raise AssertionError("multiple active credentials for one AI were accepted")
db.execute("UPDATE remote_ai_credentials SET status='REVOKED',revoked_at=1100 WHERE credential_id=?", (credential[0],))
db.execute(
    """INSERT INTO remote_ai_credentials
       (credential_id,ai_id,token_sha256,status,created_at)
       VALUES(?,?,?,?,?)""",
    ("00000000-0000-4000-8000-000000000012", "AI-01", "c" * 64, "ACTIVE", 1200),
)

violations = db.execute("PRAGMA foreign_key_check").fetchall()
assert not violations, f"foreign-key violations: {violations}"
print("PASS: migrations 0001-0005; full legacy row/index/trigger/FK invariants; toggle allow-list; credential uniqueness and rotation; invalid command rejected.")
