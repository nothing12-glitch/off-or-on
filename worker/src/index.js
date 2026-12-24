const UPSTREAM = "https://desvitlo.in.ua/api/v1";

const ALLOWED = [
  /^\/schedules\/today-tomorrow\/[a-z-]+\/?$/,
];

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method !== "GET") {
      return json({ error: "method_not_allowed" }, 405);
    }
    const path = url.pathname.replace(/^\/api\/v1/, "") || "/";
    if (!ALLOWED.some((re) => re.test(path))) {
      return json({ error: "not_found" }, 404);
    }
    if (!env.DESVITLO_KEY) {
      return json({ error: "misconfigured" }, 500);
    }

    const upstreamUrl = UPSTREAM + path + url.search;
    const cache = caches.default;
    const cacheKey = new Request(upstreamUrl, { method: "GET" });
    const cached = await cache.match(cacheKey);
    if (cached) return cached;

    const upstream = await fetch(upstreamUrl, {
      headers: { "X-API-Key": env.DESVITLO_KEY, "Accept": "application/json" },
    });

    const body = await upstream.arrayBuffer();
    const response = new Response(body, {
      status: upstream.status,
      headers: {
        "Content-Type": upstream.headers.get("Content-Type") ?? "application/json",
        // Fresh data lives ~10 min; schedules rarely change faster than that.
        "Cache-Control": upstream.ok ? "public, max-age=600, stale-while-revalidate=3600" : "no-store",
      },
    });
    if (upstream.ok) {
      // Swallow cache write errors (e.g. entity too large).
      await Promise.resolve(cache.put(cacheKey, response.clone()));
    }
    return response;
  },
};

function json(obj, status) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}
