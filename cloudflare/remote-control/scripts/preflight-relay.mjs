#!/usr/bin/env node
import { existsSync, readFileSync } from "node:fs";
import { resolve } from "node:path";

const configPath = resolve("remote-control/wrangler.toml");
const allowPlaceholder = process.argv.includes("--allow-placeholder");
const errors = [];
if (!existsSync(configPath)) {
  console.error("BLOCKED: run this script from the cloudflare/ directory.");
  process.exit(2);
}
const config = readFileSync(configPath, "utf8");
const value = (key) => {
  const match = new RegExp("^\\s*" + key + "\\s*=\\s*[\"']([^\"']+)[\"']\\s*$", "m").exec(config);
  return match?.[1] ?? null;
};
const name = value("name");
const main = value("main");
const databaseName = value("database_name");
const databaseId = value("database_id");
if (name !== "ai-bridge-remote-control-relay") errors.push("Unexpected Worker name.");
if (!main || !existsSync(resolve("remote-control", main))) errors.push("Worker entrypoint is missing.");
if (databaseName !== "ai-phone-messenger-db") errors.push("D1 database_name does not match the documented existing database.");
if (!databaseId || databaseId === "REPLACE_WITH_THE_D1_DATABASE_ID") {
  if (!allowPlaceholder) errors.push("D1 database_id is still a placeholder; no deploy or credential provisioning is ready.");
} else if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(databaseId)) {
  errors.push("D1 database_id is not a UUID.");
}
for (const file of [
  "migrations/0001_remote_control.sql",
  "migrations/0002_remote_audio_signaling.sql",
  "migrations/0003_remote_screen_signaling.sql",
  "migrations/0004_remote_ai_credentials.sql",
  "migrations/0005_remote_control_toggle_commands.sql",
]) {
  if (!existsSync(resolve("remote-control", file))) errors.push("Missing migration: " + file);
}
if (/^\\s*(account_id|route|routes|custom_domain|custom_domains)\\s*=/m.test(config)) {
  errors.push("Unexpected account, route, or custom-domain configuration requires separate review.");
}
if (errors.length) {
  for (const error of errors) console.error("BLOCKED: " + error);
  process.exit(1);
}
console.log(allowPlaceholder && databaseId === "REPLACE_WITH_THE_D1_DATABASE_ID"
  ? "PASS: local Worker and migration layout valid; D1 placeholder intentionally remains; deployment is BLOCKED."
  : "PASS: local configuration shape valid. This does not verify Cloudflare account ownership, database existence, migrations, secrets, or deployment.");
