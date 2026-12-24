// Data source: outage-data-ua (github.com/uapowerguardkit/outage-data-ua),
// a free MIT-licensed aggregator that parses published schedules from regional
// energy companies. Vinnytsia comes from oldevnet/eos_ua (same JSON schema,
// AlexSoft's copy of it is empty). Kherson, Donetsk, Luhansk have no open
// dataset — use /admin manual override. "As is" data per their DISCLAIMER:
// app must credit the project.
const DATA_BASES = {
  "": "https://raw.githubusercontent.com/uapowerguardkit/outage-data-ua/main/data/",
  vinnytsia: "https://raw.githubusercontent.com/oldevnet/eos_ua/main/data/Vinnytsiaoblenerho.json",
};

// Our region slug -> file id in the dataset (most slugs match directly).
const REGION_IDS = {
  dnipropetrovsk: "dnipro",
  kyiv: "kyiv-region",
  "kyiv-city": "kyiv",
};

// Regions without any open dataset — served only via manual /admin upload.
const MANUAL_ONLY = ["kherson"];

// All Ukrainian regions we mirror (Donetsk/Luhansk/Crimea not yet).
const REGIONS = [
  "vinnytsia", "volyn", "dnipropetrovsk", "zhytomyr", "zakarpattia",
  "zaporizhzhia", "ivano-frankivsk", "kyiv", "kyiv-city", "kirovohrad",
  "lviv", "mykolaiv", "odesa", "poltava", "rivne",
  "sumy", "ternopil", "kharkiv", "kherson",
  "khmelnytskyi", "cherkasy", "chernihiv", "chernivtsi",
];

const REGION_NAMES = {
  vinnytsia: "Вінницька", volyn: "Волинська", dnipropetrovsk: "Дніпропетровська",
  zhytomyr: "Житомирська", zakarpattia: "Закарпатська", zaporizhzhia: "Запорізька",
  "ivano-frankivsk": "Івано-Франківська", kyiv: "Київська", "kyiv-city": "Київ",
  kirovohrad: "Кіровоградська", lviv: "Львівська", mykolaiv: "Миколаївська",
  odesa: "Одеська", poltava: "Полтавська", rivne: "Рівненська", sumy: "Сумська",
  ternopil: "Тернопільська", kharkiv: "Харківська", kherson: "Херсонська",
  khmelnytskyi: "Хмельницька", cherkasy: "Черкаська", chernihiv: "Чернігівська",
  chernivtsi: "Чернівецька",
};

const STALE_MS = 6 * 60 * 60 * 1000; // mirror rows older than this get refetched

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
        row.source !== "manual" &&
        Date.now() - Date.parse(row.fetched_at) > STALE_MS;
      if (!stale) {
        return json(JSON.parse(row.payload), 200, {
          "X-Data-Source": row.source,
          "X-Fetched-At": row.fetched_at,
        });
      }
    }

    // Cache miss or stale mirror row: fetch the dataset and store it.
    const fresh = await fetchRegion(region, env);
    if (fresh) return json(fresh.data, 200, { "X-Data-Source": "odu" });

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
  const fresh = await fetchRegion(region, env);
  return fresh ? fresh.data : null;
}

async function fetchRegion(region, env) {
  try {
    if (MANUAL_ONLY.includes(region)) return null;
    const id = REGION_IDS[region] || region;
    const base = DATA_BASES[region] || DATA_BASES[""];
    const url = base.endsWith(".json") ? base : base + id + ".json";
    const res = await fetch(url, {
      headers: { Accept: "application/json" },
    });
    if (!res.ok) return null;
    const odu = await res.json();
    const data = toAppShape(region, odu);
    if (!data.today && !data.tomorrow) return null;
    const now = new Date().toISOString();
    await env.DB.prepare(
      `INSERT INTO region_schedules (region, payload, source, fetched_at)
       VALUES (?, ?, 'odu', ?)
       ON CONFLICT(region) DO UPDATE SET
         payload = excluded.payload, source = 'odu', fetched_at = excluded.fetched_at
       WHERE region_schedules.source <> 'manual'`,
    ).bind(region, JSON.stringify(data), now).run();
    return { data, now };
  } catch {
    return null;
  }
}

// ---------- converter: outage-data-ua JSON -> app payload shape ----------

const HOUR_STATES = {
  no: 1, first: 1, second: 1, // planned outage (half-hour or whole hour)
  maybe: 2, mfirst: 2, msecond: 2, // possible outage
};

// Hour map {"1".."24": value} -> outages [{start,end,switching,possible}] "HH:mm".
function hourMapToOutages(hours) {
  if (!hours) return [];
  const slots = new Array(48).fill(0);
  for (let h = 1; h <= 24; h++) {
    const v = hours[h];
    if (!v) continue;
    let a = 0;
    let b = 0;
    if (v === "no" || v === "maybe") { a = b = HOUR_STATES[v]; }
    else if (v === "first" || v === "mfirst") { a = HOUR_STATES[v]; }
    else if (v === "second" || v === "msecond") { b = HOUR_STATES[v]; }
    slots[(h - 1) * 2] = a;
    slots[(h - 1) * 2 + 1] = b;
  }
  const out = [];
  let i = 0;
  while (i < 48) {
    const s = slots[i];
    if (!s) { i++; continue; }
    let j = i;
    while (j < 48 && slots[j] === s) j++;
    out.push({
      start: hhmm(i * 30),
      end: hhmm(j * 30),
      switching: false,
      possible: s === 2,
    });
    i = j;
  }
  return out;
}

function hhmm(min) {
  const h = Math.floor(min / 60);
  const m = min % 60;
  return `${String(h).padStart(2, "0")}:${String(m).padStart(2, "0")}`;
}

function kyivDate(tsMs) {
  const f = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Europe/Kyiv", year: "numeric", month: "2-digit", day: "2-digit",
  });
  return f.format(new Date(tsMs)); // YYYY-MM-DD
}

function kyivWeekday(tsMs) {
  const d = new Intl.DateTimeFormat("en-US", {
    timeZone: "Europe/Kyiv", weekday: "short",
  }).format(new Date(tsMs));
  return { Mon: 1, Tue: 2, Wed: 3, Thu: 4, Fri: 5, Sat: 6, Sun: 7 }[d] || 1;
}

function toAppShape(region, odu) {
  const fact = odu.fact || {};
  const preset = odu.preset || {};
  const nowMs = Date.now();
  const actualToday = kyivDate(nowMs);
  // Stale sources must not masquerade as today's schedule (e.g. lviv lags a day).
  const factFresh = fact.today && kyivDate(Number(fact.today) * 1000) === actualToday;
  const todayTs = factFresh ? Number(fact.today) * 1000 : nowMs;
  const todayDate = actualToday;
  // Tomorrow = next calendar day in Kyiv; DST-safe via date arithmetic.
  const t = new Date(todayDate + "T12:00:00Z");
  t.setUTCDate(t.getUTCDate() + 1);
  const tomorrowDate = t.toISOString().slice(0, 10);
  const presetDows = {
    today: kyivWeekday(todayTs),
    tomorrow: kyivWeekday(t.getTime()),
  };
  const updatedAt = (factFresh && fact.update) || odu.lastUpdated || null;

  const factDay = factFresh ? fact.data?.[fact.today] : null;
  const queueKeys = new Set();
  for (const day of [factDay, ...Object.values(preset.data || {})]) {
    if (day) for (const k of Object.keys(day)) queueKeys.add(k);
  }

  const buildDay = (which) => {
    const queues = [];
    for (const key of queueKeys) {
      const q = key.replace(/^GPV/, "") || key;
      if (!q) continue;
      const hours =
        which === "today"
          ? (factDay?.[key] || preset.data?.[key]?.[presetDows.today])
          : preset.data?.[key]?.[presetDows.tomorrow];
      const outages = hourMapToOutages(hours);
      if (outages.length) queues.push({ id: q, subqueue: q, outages });
    }
    if (!queues.length && which === "tomorrow") return null;
    queues.sort((a, b) => a.subqueue.localeCompare(b.subqueue, "en", { numeric: true }));
    return {
      region,
      name: (REGION_NAMES[region] || region) + " область",
      date: which === "today" ? todayDate : tomorrowDate,
      updatedAt,
      status: "published",
      queues,
      additionalQueues: [],
    };
  };

  const payload = {
    source: "outage-data-ua",
    sourceUrl: "https://github.com/uapowerguardkit/outage-data-ua",
    attention: odu.attention?.text || null,
  };
  const today = buildDay("today");
  const tomorrow = buildDay("tomorrow");
  if (today) payload.today = today;
  if (tomorrow) payload.tomorrow = tomorrow;
  return payload;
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
    return json({ schedules: rows.results });
  }

  if (request.method === "POST" && sub === "refresh") {
    const done = [];
    const failed = [];
    for (const region of REGIONS) {
      if (await refreshRegion(region, env)) done.push(region);
      else failed.push(region);
    }
    return json({ refreshed: done.length, regions: done, failed });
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
    return json({ ok: true, region: m[1], source: "odu" });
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
' .src-manual{color:#ffb74d}.src-odu{color:#81c784}.src-desvitlo{color:#8d9db0}',
'</style></head><body>',
'<h1>⚡ Off or On? — графіки вимкнень</h1>',
'<p>Токен: <input id="tok" type="password" size="30"> <button onclick="load()">Оновити список</button> <button onclick="refreshAll()">Завантажити з outage-data-ua (усі)</button></p>',
'<table id="tbl"><tr><th>Область</th><th>Джерело</th><th>Оновлено</th><th></th></tr></table>',
'<h3>Ручне завантаження графіка (Херсон — тільки так)</h3>',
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
' const j=await r.json();const rows=j.schedules||[];',
' $("tbl").innerHTML="<tr><th>Область</th><th>Джерело</th><th>Оновлено</th><th></th></tr>"+rows.map(x=>\'<tr><td>\'+x.region+\'</td><td class="src-\'+x.source+\'">\'+x.source+\'</td><td>\'+x.fetched_at+\'</td><td><button onclick="pick(\\\'\'+x.region+\'\\\')">вибрати</button></td></tr>\').join("");',
' msg(""+rows.length+" регіонів");',
'}',
'function pick(r){$("region").value=r}',
'async function refreshAll(){msg("Оновлюю…");const r=await fetch("/admin/refresh",{method:"POST",headers:H()});const j=await r.json();msg("Завантажено "+(j.refreshed??"?")+" регіонів"+(j.failed&&j.failed.length?" (не вийшло: "+j.failed.join(", ")+")":""));load();}',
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
