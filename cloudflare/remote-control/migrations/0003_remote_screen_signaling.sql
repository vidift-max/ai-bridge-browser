-- WebRTC screen signaling metadata only. Never store or proxy screen pixels.
CREATE TABLE IF NOT EXISTS remote_screen_signals (
  signal_id INTEGER PRIMARY KEY AUTOINCREMENT,
  pairing_id TEXT NOT NULL REFERENCES remote_pairings(pairing_id) ON DELETE CASCADE,
  sender_ai_id TEXT NOT NULL,
  sender_sequence INTEGER NOT NULL CHECK (sender_sequence > 0),
  signal_type TEXT NOT NULL CHECK (signal_type IN ('SCREEN_OFFER','SCREEN_ANSWER','SCREEN_ICE_CANDIDATE','SCREEN_STOP')),
  payload_json TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  UNIQUE(pairing_id, sender_ai_id, sender_sequence)
);
CREATE INDEX IF NOT EXISTS idx_remote_screen_signals_poll
  ON remote_screen_signals(pairing_id, signal_id, expires_at);
CREATE INDEX IF NOT EXISTS idx_remote_screen_signals_expiry
  ON remote_screen_signals(expires_at);
