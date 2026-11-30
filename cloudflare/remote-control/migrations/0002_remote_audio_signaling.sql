-- Audio signaling metadata only. Never store or proxy media frames.
CREATE TABLE IF NOT EXISTS remote_audio_signals (
  signal_id INTEGER PRIMARY KEY AUTOINCREMENT,
  pairing_id TEXT NOT NULL REFERENCES remote_pairings(pairing_id) ON DELETE CASCADE,
  sender_ai_id TEXT NOT NULL,
  sender_sequence INTEGER NOT NULL CHECK (sender_sequence > 0),
  signal_type TEXT NOT NULL CHECK (signal_type IN ('AUDIO_OFFER','AUDIO_ANSWER','AUDIO_ICE_CANDIDATE','AUDIO_HANGUP')),
  payload_json TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  expires_at INTEGER NOT NULL,
  UNIQUE(pairing_id, sender_ai_id, sender_sequence)
);
CREATE INDEX IF NOT EXISTS idx_remote_audio_signals_poll
  ON remote_audio_signals(pairing_id, signal_id, expires_at);
CREATE INDEX IF NOT EXISTS idx_remote_audio_signals_expiry
  ON remote_audio_signals(expires_at);
