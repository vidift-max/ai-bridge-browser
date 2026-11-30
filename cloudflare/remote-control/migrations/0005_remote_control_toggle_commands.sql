-- Expand the persisted command allow-list for the authenticated control toggle protocol.
-- Rebuild the table because SQLite cannot alter an existing CHECK constraint.
-- Existing command rows and sequence history are preserved.
CREATE TABLE remote_commands_v2 (
  command_id TEXT PRIMARY KEY,
  pairing_id TEXT NOT NULL REFERENCES remote_pairings(pairing_id),
  sequence INTEGER NOT NULL CHECK (sequence > 0),
  sender_ai_id TEXT NOT NULL,
  command_type TEXT NOT NULL CHECK (
    command_type IN (
      'TAP','SWIPE','BACK','HOME','RECENTS','STOP',
      'ENABLE_CONTROL','DISABLE_CONTROL'
    )
  ),
  payload_json TEXT NOT NULL,
  issued_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  UNIQUE(pairing_id, sequence)
);

INSERT INTO remote_commands_v2 (
  command_id,pairing_id,sequence,sender_ai_id,command_type,
  payload_json,issued_at,expires_at,created_at
)
SELECT
  command_id,pairing_id,sequence,sender_ai_id,command_type,
  payload_json,issued_at,expires_at,created_at
FROM remote_commands;

DROP TABLE remote_commands;
ALTER TABLE remote_commands_v2 RENAME TO remote_commands;

CREATE INDEX idx_remote_commands_pairing_sequence
  ON remote_commands(pairing_id, sequence);
