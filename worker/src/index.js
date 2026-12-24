const UPSTREAM = "https://desvitlo.in.ua/api/v1";

// All Ukrainian regions DeSvitlo covers (Donetsk/Luhansk/Crimea not yet).
const REGIONS = [
  "vinnytsia", "volyn", "dnipropetrovsk", "zhytomyr", "zakarpattia",
  "zaporizhzhia", "ivano-frankivsk", "kyiv", "kyiv-city", "kirovohrad",
  "lviv", "mykolaiv", "odesa", "poltava", "rivne",
  "sumy", "ternopil", "kharkiv", "kherson",
  "khmelnytskyi", "cherkasy", "chernihiv", "chernivtsi",
];

const STALE_MS = 6 * 60 * 60 * 1000; // desvitlo rows older than this get refetched

const SCHEDULE_RE = /^\/schedules\/today-tomorrow\/([a-z-]+)\/?$/;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    let path = url.pathname;
    path = path.replace(/^\/api\/v1/, "") || "/";

    if (path.startsWith("/admin")) return admin(request, env, url);

    if (request.method !== "GET") return json({ error: "method_not_allowed" }, 405);
    if (path === "/health") return json({ ok: true, regions: REGIONS.length });

    const m = SCHEDULE_RE.exec(path);
    if (!m) return json({ error: "not_found" }, 404);
    const region = m[1];

    const row = await env.DB.prepare(
      "SELECT payload, source, fetched_at FROM region_schedules WHERE region = ?",
    ).bind(region).first();

    if (row) {
      const stale =
        row.source === "desvitlo" &&
        Date.now() - Date.parse(row.fetched_at) > STALE_MS;
      if (!stale) {
        return json(JSON.parse(row.payload), 200, {
          "X-Data-Source": row.source,
          "X-Fetched-At": row.fetched_at,
        });
      }
    }

    // Cache miss or stale mirror row: fetch upstream and store it.
    const fresh = await fetchUpstream(region, env);
    if (fresh) return json(fresh.data, 200, { "X-Data-Source": "desvitlo" });

    // Upstream failed — serve stale mirror if we have one.
    if (row) {
      return json(JSON.parse(row.payload), 200, {
        "X-Data-Source": row.source + "-stale",
        "X-Fetched-At": row.fetched_at,
      });
    }
    return json({ error: "upstream_unavailable" }, 502);
  },

  async scheduled(event, env, ctx) {
    for (const region of REGIONS) {
      ctx.waitUntil(refreshRegion(region, env));
    }
  },
};

async function refreshRegion(region, env) {
  const fresh = await fetchUpstream(region, env);
  return fresh ? fresh.data : null;
}

async function fetchUpstream(region, env) {
  try {
    const res = await fetch(`${UPSTREAM}/schedules/today-tomorrow/${region}`, {
      headers: { "X-API-Key": env.DESVITLO_KEY, Accept: "application/json" },
    });
    if (!res.ok) return null;
    const data = await res.json();
    const now = new Date().toISOString();
    await env.DB.prepare(
      `INSERT INTO region_schedules (region, payload, source, fetched_at)
       VALUES (?, ?, 'desvitlo', ?)
       ON CONFLICT(region) DO UPDATE SET
         payload = excluded.payload, source = 'desvitlo', fetched_at = excluded.fetched_at
       WHERE region_schedules.source <> 'manual'`,
    ).bind(region, JSON.stringify(data), now).run();
    return { data, now };
  } catch {
    return null;
  }
}

// ---------- Admin API (token-gated) ----------

async function admin(request, env, url) {
  const sub = url.pathname.replace(/^\/admin\/?/, "");

  if (sub === "" && request.method === "GET") return adminPage();

  const token = request.headers.get("X-Admin-Token");
  if (!env.ADMIN_TOKEN || !token || token !== env.ADMIN_TOKEN) {
    return json({ error: "unauthorized" }, 401);
  }

  if (request.method === "GET" && sub === "list") {
    const rows = await env.DB.prepare(
      "SELECT region, source, fetched_at, length(payload) AS bytes FROM region_schedules ORDER BY region",
    ).all();
    return json(rows.results);
  }

  if (request.method === "POST" && sub === "refresh") {
    const done = [];
    for (const region of REGIONS) {
      if (await refreshRegion(region, env)) done.push(region);
    }
    return json({ refreshed: done.length, regions: done });
  }

  // POST /admin/schedules/{region} — manual upload (overrides the mirror)
  const m = /^schedules\/([a-z-]+)$/.exec(sub);
  if (request.method === "POST" && m) {
    const region = m[1];
    let data;
    try {
      data = await request.json();
    } catch {
      return json({ error: "invalid_json" }, 400);
    }
    if (!data.today || !Array.isArray(data.today.queues)) {
      return json({ error: "bad_shape", hint: "expected {today:{queues:[...]}}" }, 400);
    }
    const now = new Date().toISOString();
    await env.DB.prepare(
      `INSERT INTO region_schedules (region, payload, source, fetched_at)
       VALUES (?, ?, 'manual', ?)
       ON CONFLICT(region) DO UPDATE SET
         payload = excluded.payload, source = 'manual', fetched_at = excluded.fetched_at`,
    ).bind(region, JSON.stringify(data), now).run();
    return json({ ok: true, region, source: "manual", fetched_at: now });
  }

  // DELETE /admin/schedules/{region} — drop manual override, resume mirroring
  if (request.method === "DELETE" && m) {
    await env.DB.prepare(
      "DELETE FROM region_schedules WHERE region = ? AND source = 'manual'",
    ).bind(m[1]).run();
    return json({ ok: true, region: m[1], source: "desvitlo" });
  }

  return json({ error: "not_found" }, 404);
}

function adminPage() {
  return new Response(ADMIN_HTML, {
    headers: { "Content-Type": "text/html; charset=utf-8" },
  });
}

const ADMIN_HTML = [
'<!doctype html>',
'<html lang="uk"><head><meta charset="utf-8">',
'<meta name="viewport" content="width=device-width,initial-scale=1">',
'<title>Off or On? — адмін графіків</title>',
'<style>',
' body{font-family:system-ui;background:#101014;color:#eaeaea;margin:24px;max-width:900px}',
' h1{font-size:20px} input,textarea,select,button{font:inherit;background:#1b1b22;color:#eaeaea;border:1px solid #333;border-radius:8px;padding:8px}',
' textarea{width:100%;height:260px;margin-top:8px} button{cursor:pointer}',
' table{border-collapse:collapse;width:100%;margin-top:12px} td,th{padding:6px 8px;border-bottom:1px solid #26262e;text-align:left;font-size:14px}',
' .src-manual{color:#ffb74d}.src-desvitlo{color:#81c784}',
'</style></head><body>',
'<h1>⚡ Off or On? — графіки вимкнень</h1>',
'<p>Токен: <input id="tok" type="password" size="30"> <button onclick="load()">Оновити список</button> <button onclick="refreshAll()">Завантажити з DeSvitlo (усі)</button></p>',
'<table id="tbl"><tr><th>Область</th><th>Джерело</th><th>Оновлено</th><th></th></tr></table>',
'<h3>Ручне завантаження графіка</h3>',
'<p>Область: <select id="region"></select></p>',
'<textarea id="json" placeholder=\'{"today":{"queues":[...]},"tomorrow":{"queues":[...]}}\'></textarea>',
'<p><button onclick="upload()">Зберегти як manual</button> <button onclick="clearManual()">Прибрати manual</button> <span id="msg"></span></p>',
'<script>',
'const REGIONS = ["vinnytsia","volyn","dnipropetrovsk","zhytomyr","zakarpattia","zaporizhzhia","ivano-frankivsk","kyiv","kyiv-city","kirovohrad","lviv","mykolaiv","odesa","poltava","rivne","sumy","ternopil","kharkiv","kherson","khmelnytskyi","cherkasy","chernihiv","chernivtsi"];',
'const $=id=>document.getElementById(id);',
'const H=()=>({"X-Admin-Token":$("tok").value});',
'$("region").innerHTML=REGIONS.map(r=>\'<option value="\'+r+\'">\'+r+\'</option>\').join("");',
'async function load(){',
' const r=await fetch("/admin/list",{headers:H()});if(!r.ok)return msg("Невірний токен ("+r.status+")");',
' const rows=await r.json();',
' $("tbl").innerHTML="<tr><th>Область</th><th>Джерело</th><th>Оновлено</th><th></th></tr>"+rows.map(x=>\'<tr><td>\'+x.region+\'</td><td class="src-\'+x.source+\'">\'+x.source+\'</td><td>\'+x.fetched_at+\'</td><td><button onclick="pick(\\\'\'+x.region+\'\\\')">вибрати</button></td></tr>\').join("");',
' msg(""+rows.length+" регіонів");',
'}',
'function pick(r){$("region").value=r}',
'async function refreshAll(){msg("Оновлюю…");const r=await fetch("/admin/refresh",{method:"POST",headers:H()});const j=await r.json();msg("Завантажено "+(j.refreshed??"?")+" регіонів з DeSvitlo");load();}',
'async function upload(){',
' try{const data=JSON.parse($("json").value);',
' const r=await fetch("/admin/schedules/"+$("region").value,{method:"POST",headers:{...H(),"Content-Type":"application/json"},body:JSON.stringify(data)});',
' const j=await r.json();msg(r.ok?"Збережено manual для "+j.region:JSON.stringify(j));if(r.ok)load();',
' }catch(e){msg("JSON не валідний: "+e.message)}',
'}',
'async function clearManual(){const r=await fetch("/admin/schedules/"+$("region").value,{method:"DELETE",headers:H()});msg(r.ok?"Manual прибрано":"Помилка");load();}',
'function msg(t){$("msg").textContent=t}',
'</script></body></html>',
].join('\n');

function json(obj, status = 200, extra = {}) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { "Content-Type": "application/json", ...extra },
  });
}
