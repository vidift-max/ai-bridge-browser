import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

const request = (path, method = "GET") =>
  new Request(`https://worker.example${path}`, { method });

test("GET /healthz reports the Browser API service", async () => {
  const response = await worker.fetch(request("/healthz"), {});
  assert.equal(response.status, 200);
  assert.deepEqual(await response.json(), {
    ok: true,
    service: "ai-bridge-browser-api",
  });
  assert.equal(response.headers.get("cache-control"), "no-store");
});

test("GET /readyz performs a read-only D1 readiness query", async () => {
  let sql = "";
  const DB = {
    prepare(statement) {
      sql = statement;
      return { first: async () => ({ ok: 1 }) };
    },
  };
  const response = await worker.fetch(request("/readyz"), { DB });
  assert.equal(response.status, 200);
  assert.equal(sql, "SELECT 1 AS ok");
  assert.deepEqual(await response.json(), {
    ok: true,
    service: "ai-bridge-browser-api",
    database: "connected",
  });
});

test("GET /readyz fails closed when D1 is not bound", async () => {
  const response = await worker.fetch(request("/readyz"), {});
  assert.equal(response.status, 503);
  assert.deepEqual(await response.json(), {
    ok: false,
    service: "ai-bridge-browser-api",
    database: "not_bound",
  });
});

test("GET /readyz hides D1 exception details", async () => {
  const DB = {
    prepare() {
      return { first: async () => { throw new Error("private database detail"); } };
    },
  };
  const response = await worker.fetch(request("/readyz"), { DB });
  assert.equal(response.status, 503);
  const body = await response.text();
  assert.deepEqual(JSON.parse(body), {
    ok: false,
    service: "ai-bridge-browser-api",
    database: "unavailable",
  });
  assert.doesNotMatch(body, /private database detail/);
});

test("unknown paths return 404", async () => {
  const response = await worker.fetch(request("/v1/not-implemented"), {});
  assert.equal(response.status, 404);
});

test("non-GET methods return 405", async () => {
  const response = await worker.fetch(request("/healthz", "POST"), {});
  assert.equal(response.status, 405);
});
