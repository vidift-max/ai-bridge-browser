const json = (body, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: {
      "content-type": "application/json; charset=utf-8",
      "cache-control": "no-store",
      "x-content-type-options": "nosniff",
    },
  });

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method !== "GET") {
      return json({ ok: false, error: "method_not_allowed" }, 405);
    }

    if (url.pathname === "/healthz") {
      return json({ ok: true, service: "ai-bridge-browser-api" });
    }

    if (url.pathname === "/readyz") {
      if (!env.DB) {
        return json(
          { ok: false, service: "ai-bridge-browser-api", database: "not_bound" },
          503,
        );
      }

      try {
        await env.DB.prepare("SELECT 1 AS ok").first();
        return json({
          ok: true,
          service: "ai-bridge-browser-api",
          database: "connected",
        });
      } catch {
        return json(
          { ok: false, service: "ai-bridge-browser-api", database: "unavailable" },
          503,
        );
      }
    }

    return json({ ok: false, error: "not_found" }, 404);
  },
};
