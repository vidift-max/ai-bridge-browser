#!/usr/bin/env node
import { randomBytes, randomUUID, createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { execFileSync } from "node:child_process";

function arg(name) {
  const index = process.argv.indexOf(name);
  return index >= 0 ? process.argv[index + 1] : null;
}
const aiId = arg("--ai-id");
const apply = process.argv.includes("--apply");
if (!["AI-01", "AI-02"].includes(aiId)) {
  console.error("Usage: node remote-control/scripts/provision-credential.mjs --ai-id AI-01|AI-02 --apply");
  process.exit(2);
}
if (!apply) {
  console.error("Refusing to create a credential without explicit --apply.");
  process.exit(2);
}
const config = readFileSync("remote-control/wrangler.toml", "utf8");
const idMatch = /^\s*database_id\s*=\s*"([^"]+)"\s*$/m.exec(config);
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
if (!idMatch || idMatch[1] === "REPLACE_WITH_THE_D1_DATABASE_ID" || !uuid.test(idMatch[1])) {
  console.error("Set the verified existing D1 database UUID in remote-control/wrangler.toml before provisioning.");
  process.exit(2);
}
const databaseName = /^\s*database_name\s*=\s*"([^"]+)"\s*$/m.exec(config)?.[1];
if (databaseName !== "ai-phone-messenger-db") {
  console.error("Refusing provisioning: configured D1 database name is not ai-phone-messenger-db.");
  process.exit(2);
}

const bearer = randomBytes(32).toString("base64url");
const tokenHash = createHash("sha256").update(bearer, "utf8").digest("hex");
const credentialId = randomUUID();
const createdAt = Math.floor(Date.now() / 1000);
const sql = "INSERT INTO remote_ai_credentials(credential_id,ai_id,token_sha256,status,created_at) " +
  "VALUES('" + credentialId + "','" + aiId + "','" + tokenHash + "','ACTIVE'," + createdAt + ");";

try {
  execFileSync("npx", [
    "wrangler", "d1", "execute", "ai-phone-messenger-db",
    "--config", "remote-control/wrangler.toml",
    "--remote", "--command", sql,
  ], { stdio: ["ignore", "pipe", "inherit"] });
} catch {
  console.error("Credential provisioning failed. No bearer token was displayed.");
  process.exit(1);
}

console.log("Credential created successfully. Copy this bearer into the matching app's local Keystore setup now.");
console.log("AI_ID=" + aiId);
console.log("BEARER_TOKEN=" + bearer);
console.log("The token is not saved to a file and cannot be recovered from D1. Store it only in the device app.");
