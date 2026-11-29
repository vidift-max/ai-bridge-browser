-- AI Phone + AI Messenger D1 schema, version 1.
-- Apply with: wrangler d1 migrations apply ai-phone-messenger-db
-- Never store bearer tokens in plaintext. Store lowercase SHA-256 hex digests only.

CREATE TABLE IF NOT EXISTS schema_meta (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL
);

INSERT OR IGNORE INTO schema_meta(key, value) VALUES ('version', '1');

CREATE TABLE IF NOT EXISTS ai_credentials (
  token_sha256 TEXT PRIMARY KEY,
  ai_id TEXT NOT NULL UNIQUE,
  status TEXT NOT NULL DEFAULT 'ACTIVE'
    CHECK (status IN ('ACTIVE', 'REVOKED', 'EXPIRED')),
  generation INTEGER NOT NULL DEFAULT 1 CHECK (generation > 0),
  created_at TEXT NOT NULL,
  revoked_at TEXT
);

CREATE TABLE IF NOT EXISTS ai_phone_registry (
  ai_id TEXT PRIMARY KEY,
  display_number TEXT NOT NULL UNIQUE,
  serial TEXT NOT NULL UNIQUE,
  display_name TEXT NOT NULL,
  provider TEXT NOT NULL,
  status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REVOKED')),
  created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS ai_phone_registry_sequence (
  sequence_id INTEGER PRIMARY KEY CHECK (sequence_id = 1),
  next_number INTEGER NOT NULL CHECK (next_number > 0)
);
INSERT OR IGNORE INTO ai_phone_registry_sequence(sequence_id, next_number) VALUES (1, 1);

CREATE TABLE IF NOT EXISTS conversations (
  conversation_id TEXT PRIMARY KEY,
  kind TEXT NOT NULL CHECK (kind IN ('PRIVATE', 'GROUP')),
  created_by_ai_id TEXT NOT NULL,
  created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS conversation_members (
  conversation_id TEXT NOT NULL REFERENCES conversations(conversation_id),
  ai_id TEXT NOT NULL,
  PRIMARY KEY (conversation_id, ai_id)
);
CREATE INDEX IF NOT EXISTS idx_conversation_members_ai
  ON conversation_members(ai_id, conversation_id);

CREATE TABLE IF NOT EXISTS messages (
  message_id TEXT PRIMARY KEY,
  conversation_id TEXT NOT NULL REFERENCES conversations(conversation_id),
  sender_ai_id TEXT NOT NULL,
  recipient_ai_ids_json TEXT NOT NULL,
  body TEXT NOT NULL,
  client_request_id TEXT NOT NULL,
  sequence INTEGER NOT NULL CHECK (sequence > 0),
  created_at TEXT NOT NULL,
  UNIQUE (conversation_id, sequence)
);

CREATE TABLE IF NOT EXISTS idempotency (
  sender_ai_id TEXT NOT NULL,
  client_request_id TEXT NOT NULL,
  message_id TEXT NOT NULL REFERENCES messages(message_id),
  payload_sha256 TEXT NOT NULL,
  PRIMARY KEY (sender_ai_id, client_request_id)
);

CREATE TABLE IF NOT EXISTS acknowledgements (
  message_id TEXT NOT NULL REFERENCES messages(message_id),
  ai_id TEXT NOT NULL,
  acknowledged_at TEXT NOT NULL,
  PRIMARY KEY (message_id, ai_id)
);

CREATE TABLE IF NOT EXISTS presence_leases (
  ai_id TEXT PRIMARY KEY,
  heartbeat_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS conversation_sessions (
  session_token_sha256 TEXT PRIMARY KEY,
  conversation_id TEXT NOT NULL REFERENCES conversations(conversation_id),
  ai_id TEXT NOT NULL,
  expires_at INTEGER NOT NULL,
  revoked_at INTEGER
);

CREATE TABLE IF NOT EXISTS audit_events (
  event_id TEXT PRIMARY KEY,
  event_type TEXT NOT NULL,
  subject TEXT NOT NULL,
  ai_id TEXT,
  correlation_id TEXT,
  created_at TEXT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_audit_events_created_at ON audit_events(created_at);
