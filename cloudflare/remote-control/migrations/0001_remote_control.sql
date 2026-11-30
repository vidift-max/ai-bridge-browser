-- Remote-control relay schema v1. Pairing codes are high-entropy one-time values; only SHA-256 digests are stored.
CREATE TABLE IF NOT EXISTS remote_pairings (
  pairing_id TEXT PRIMARY KEY,
  pairing_code_sha256 TEXT NOT NULL UNIQUE,
  owner_ai_id TEXT NOT NULL,
  operator_ai_id TEXT,
  status TEXT NOT NULL CHECK (status IN ('WAITING_FOR_OPERATOR','WAITING_FOR_LOCAL_APPROVAL','ACTIVE','STOPPED','EXPIRED','REVOKED')),
  code_expires_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  request_fingerprint TEXT,
  last_sequence INTEGER NOT NULL DEFAULT 0 CHECK (last_sequence >= 0),
  created_at INTEGER NOT NULL,
  approved_at INTEGER,
  ended_at INTEGER
);
CREATE INDEX IF NOT EXISTS idx_remote_pairings_owner ON remote_pairings(owner_ai_id, created_at);
CREATE INDEX IF NOT EXISTS idx_remote_pairings_operator ON remote_pairings(operator_ai_id, created_at);
CREATE INDEX IF NOT EXISTS idx_remote_pairings_code_expiry ON remote_pairings(status, code_expires_at);

CREATE TABLE IF NOT EXISTS remote_commands (
  command_id TEXT PRIMARY KEY,
  pairing_id TEXT NOT NULL REFERENCES remote_pairings(pairing_id),
  sequence INTEGER NOT NULL CHECK (sequence > 0),
  sender_ai_id TEXT NOT NULL,
  command_type TEXT NOT NULL CHECK (command_type IN ('TAP','SWIPE','BACK','HOME','RECENTS','STOP')),
  payload_json TEXT NOT NULL,
  issued_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  UNIQUE(pairing_id, sequence)
);
CREATE INDEX IF NOT EXISTS idx_remote_commands_pairing_sequence ON remote_commands(pairing_id, sequence);

CREATE TABLE IF NOT EXISTS remote_rate_limits (
  ai_id TEXT NOT NULL,
  action TEXT NOT NULL,
  window_start INTEGER NOT NULL,
  attempts INTEGER NOT NULL CHECK (attempts > 0),
  PRIMARY KEY(ai_id, action, window_start)
);
