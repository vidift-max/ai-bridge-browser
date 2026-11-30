-- Isolated relay credentials. Store only SHA-256 digests; bearer values are generated and shown once by the local provisioning script.
CREATE TABLE IF NOT EXISTS remote_ai_credentials (
  credential_id TEXT PRIMARY KEY,
  ai_id TEXT NOT NULL,
  token_sha256 TEXT NOT NULL UNIQUE,
  status TEXT NOT NULL CHECK (status IN ('ACTIVE','REVOKED')),
  created_at INTEGER NOT NULL,
  revoked_at INTEGER
);
CREATE INDEX IF NOT EXISTS idx_remote_ai_credentials_lookup
  ON remote_ai_credentials(token_sha256, status);
CREATE UNIQUE INDEX IF NOT EXISTS idx_remote_ai_credentials_one_active_per_ai
  ON remote_ai_credentials(ai_id) WHERE status='ACTIVE';
