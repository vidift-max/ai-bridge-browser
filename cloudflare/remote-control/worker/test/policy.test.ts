import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { payloadValid, REMOTE_COMMAND_TYPES } from "../src/index";

describe("remote command payload policy", () => {
  it("accepts TAP with normalized coordinates and exact keys", () => {
    expect(payloadValid("TAP", { x: 0, y: 1 })).toBe(true);
    expect(payloadValid("TAP", { x: 0.5, y: 0.5 })).toBe(true);
  });

  it("rejects out-of-range, non-finite and extra TAP fields", () => {
    expect(payloadValid("TAP", { x: -0.01, y: 0.5 })).toBe(false);
    expect(payloadValid("TAP", { x: Number.NaN, y: 0.5 })).toBe(false);
    expect(payloadValid("TAP", { x: 0.5, y: 0.5, text: "unexpected" })).toBe(false);
  });

  it("accepts bounded integer SWIPE duration only", () => {
    expect(payloadValid("SWIPE", { x1: 0, y1: 0, x2: 1, y2: 1, duration_ms: 50 })).toBe(true);
    expect(payloadValid("SWIPE", { x1: 0, y1: 0, x2: 1, y2: 1, duration_ms: 10000 })).toBe(true);
    expect(payloadValid("SWIPE", { x1: 0, y1: 0, x2: 1, y2: 1, duration_ms: 49 })).toBe(false);
    expect(payloadValid("SWIPE", { x1: 0, y1: 0, x2: 1, y2: 1, duration_ms: 50.5 })).toBe(false);
  });

  it("allows control toggle commands through the command endpoint allowlist", () => {
    expect(REMOTE_COMMAND_TYPES).toContain("ENABLE_CONTROL");
    expect(REMOTE_COMMAND_TYPES).toContain("DISABLE_CONTROL");
    expect(REMOTE_COMMAND_TYPES).not.toContain("EXECUTE_SHELL");
  });

  it("requires empty payload for navigation, STOP and control toggle commands", () => {
    for (const type of ["BACK", "HOME", "RECENTS", "STOP", "ENABLE_CONTROL", "DISABLE_CONTROL"]) {
      expect(payloadValid(type, {})).toBe(true);
      expect(payloadValid(type, { x: 0.5 })).toBe(false);
    }
  });

  it("keeps the D1 persisted command CHECK aligned with the Worker allow-list", () => {
    const migration = readFileSync(
      new URL("../../migrations/0005_remote_control_toggle_commands.sql", import.meta.url),
      "utf8",
    );
    for (const type of REMOTE_COMMAND_TYPES) {
      expect(migration).toContain("'" + type + "'");
    }
    expect(migration).toContain("FROM remote_commands;");
    expect(migration).toContain("DROP TABLE remote_commands;");
  });

  it("rejects unknown commands and malformed payloads", () => {
    expect(payloadValid("EXECUTE_SHELL", {})).toBe(false);
    expect(payloadValid("TAP", null)).toBe(false);
    expect(payloadValid("SWIPE", [])).toBe(false);
  });
});
