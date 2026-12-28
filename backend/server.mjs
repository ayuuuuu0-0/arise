import http from "node:http";
import { DatabaseSync } from "node:sqlite";

const PORT = Number(process.env.PORT || 8787);
const PAIRING_TOKEN = process.env.PAIRING_TOKEN || "arise-local-dev-token";
const GEMINI_API_KEY = process.env.GEMINI_API_KEY || "";
const GEMINI_MODEL = process.env.GEMINI_MODEL || "gemini-2.5-flash";
const MONTHLY_TOKEN_BUDGET = Number(process.env.MONTHLY_TOKEN_BUDGET || 250000);
const DB_PATH = process.env.DB_PATH || "./apex_bridge.db";

const db = new DatabaseSync(DB_PATH);
db.exec(`
  CREATE TABLE IF NOT EXISTS snapshots (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    synced_at TEXT NOT NULL,
    payload_json TEXT NOT NULL
  );
  CREATE TABLE IF NOT EXISTS recommendations (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    created_at TEXT NOT NULL,
    category TEXT NOT NULL,
    title TEXT NOT NULL,
    what_to_change TEXT NOT NULL,
    why_change TEXT NOT NULL,
    supporting_data TEXT NOT NULL,
    expected_outcome TEXT NOT NULL,
    is_temporary INTEGER NOT NULL,
    status TEXT NOT NULL DEFAULT 'pending'
  );
  CREATE TABLE IF NOT EXISTS insights (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    created_at TEXT NOT NULL,
    trigger_type TEXT NOT NULL,
    summary TEXT NOT NULL,
    body TEXT NOT NULL
  );
  CREATE TABLE IF NOT EXISTS usage_ledger (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    created_at TEXT NOT NULL,
    provider TEXT NOT NULL,
    tokens_used INTEGER NOT NULL,
    estimated_cost_usd REAL NOT NULL
  );
`);

function getLatestSnapshot() {
  const row = db.prepare("SELECT payload_json, synced_at FROM snapshots ORDER BY id DESC LIMIT 1").get();
  if (!row) return { syncedAt: null, data: {} };
  return { syncedAt: row.synced_at, data: JSON.parse(row.payload_json) };
}

function getMonthlyTokensUsed() {
  const row = db.prepare("SELECT COALESCE(SUM(tokens_used), 0) AS total FROM usage_ledger").get();
  return Number(row?.total || 0);
}

// Narrow, controlled MCP Tools (never exposes arbitrary SQL!)
const MCP_TOOLS = {
  get_user_profile: () => getLatestSnapshot().data.profile || null,
  get_daily_summary: () => {
    const { syncedAt, data } = getLatestSnapshot();
    const meals = data.meals || [];
    return {
      syncedAt,
      workoutsLogged: (data.workouts || []).length,
      todayProteinG: meals.reduce((s, m) => s + (m.proteinG || 0), 0),
      todayKcal: meals.reduce((s, m) => s + (m.kcal || 0), 0),
      campaign: data.campaign || null
    };
  },
  get_workout_history: () => getLatestSnapshot().data.workouts || [],
  get_nutrition_history: () => getLatestSnapshot().data.meals || [],
  get_habit_history: () => getLatestSnapshot().data.habits || [],
  get_weekly_progress: () => {
    const { data } = getLatestSnapshot();
    const workouts = data.workouts || [];
    const totalVol = workouts.reduce((s, w) => s + (w.totalVolumeKg || 0), 0);
    const avgCalf = workouts.length ? workouts.reduce((s, w) => s + (w.calfSoreness || 0), 0) / workouts.length : 0;
    return { workoutsCount: workouts.length, totalVolumeKg: Math.round(totalVol), avgCalfSoreness: Number(avgCalf.toFixed(1)), campaign: data.campaign || null };
  },
  get_current_campaign: () => getLatestSnapshot().data.campaign || null,
  propose_workout_change: (args) => {
    const stmt = db.prepare(`
      INSERT INTO recommendations (created_at, category, title, what_to_change, why_change, supporting_data, expected_outcome, is_temporary, status)
      VALUES (?, 'workout', ?, ?, ?, ?, ?, ?, 'pending')
    `);
    const res = stmt.run(
      new Date().toISOString(),
      args.title || "Workout Adjustment",
      args.whatToChange || "Adjust next session load",
      args.whyChange || "Based on recent workout history",
      args.supportingData || "MCP workout history analysis",
      args.expectedOutcome || "Sustainable strength progression",
      args.isTemporary === false ? 0 : 1
    );
    return { recommendationId: Number(res.lastInsertRowid), status: "pending_user_approval" };
  },
  propose_daily_plan: (args) => {
    const stmt = db.prepare(`
      INSERT INTO recommendations (created_at, category, title, what_to_change, why_change, supporting_data, expected_outcome, is_temporary, status)
      VALUES (?, 'schedule', ?, ?, ?, ?, ?, 1, 'pending')
    `);
    const res = stmt.run(
      new Date().toISOString(),
      args.title || "Adaptive Daily Plan",
      args.whatToChange || "Prioritize core workout + PG protein top-up",
      args.whyChange || "Aligned with today's office/veg schedule",
      args.supportingData || "Schedule & nutrition snapshot",
      args.expectedOutcome || "Consistent execution without overwhelm"
    );
    return { recommendationId: Number(res.lastInsertRowid), status: "pending_user_approval" };
  },
  save_coaching_insight: (args) => {
    const stmt = db.prepare("INSERT INTO insights (created_at, trigger_type, summary, body) VALUES (?, ?, ?, ?)");
    const res = stmt.run(new Date().toISOString(), args.triggerType || "manual", args.summary || "Insight", args.body || "");
    return { insightId: Number(res.lastInsertRowid), saved: true };
  }
};

async function runCoachingAnalysis(prompt, mode = "chat") {
  const profile = MCP_TOOLS.get_user_profile() || {};
  const workouts = MCP_TOOLS.get_workout_history();
  const meals = MCP_TOOLS.get_nutrition_history();
  const progress = MCP_TOOLS.get_weekly_progress();
  const todayProtein = meals.reduce((s, m) => s + (m.proteinG || 0), 0);
  const targetProtein = profile.gradualProteinTargetG || 105;
  const latestWorkout = workouts[0] || null;

  // Optional live Gemini API call ONLY if user configured GEMINI_API_KEY and is within token budget
  if (GEMINI_API_KEY && getMonthlyTokensUsed() < MONTHLY_TOKEN_BUDGET) {
    try {
      const apiUrl = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent?key=${GEMINI_API_KEY}`;
      const sysPrompt = `You are Arise Personal Transformation Coach. Review ONLY the provided JSON context. Be honest, practical, non-shaming, and concise. Return valid JSON with keys: summary, observedPatterns, recommendation, confidence.`;
      const resp = await fetch(apiUrl, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ role: "user", parts: [{ text: `${sysPrompt}\nCONTEXT: ${JSON.stringify({ profile, progress, latestWorkout, todayProtein, targetProtein })}\nUSER (${mode}): ${prompt}` }] }],
          generationConfig: { responseMimeType: "application/json", maxOutputTokens: 400 }
        })
      });
      if (resp.ok) {
        const data = await resp.json();
        const text = data.candidates?.[0]?.content?.parts?.[0]?.text || "{}";
        const tokens = data.usageMetadata?.totalTokenCount || 250;
        db.prepare("INSERT INTO usage_ledger (created_at, provider, tokens_used, estimated_cost_usd) VALUES (?, ?, ?, ?)").run(
          new Date().toISOString(), GEMINI_MODEL, tokens, 0.0
        );
        const parsed = JSON.parse(text);
        return { ...parsed, usage: `${tokens} tokens (${GEMINI_MODEL})` };
      }
    } catch {
      // Fall through cleanly to deterministic engine
    }
  }

  // Deterministic pattern-analysis coaching engine (0 tokens, $0 cost, always available)
  let summary = "Structured Coaching Review";
  let recommendation = `Logged ${progress.workoutsCount} workout(s) (${progress.totalVolumeKg} kg total volume) and ${todayProtein}g / ${targetProtein}g protein today.`;
  let proposedChange = null;

  if (latestWorkout && latestWorkout.calfSoreness >= 6) {
    summary = "Calf Soreness Detected — Protective Load Adjustment";
    recommendation = `Your last workout (${latestWorkout.title}) reported calf soreness ${latestWorkout.calfSoreness}/10. Keep lower-leg work controlled (-15% load) and prioritize brisk walking over 5K running until soreness drops <= 3/10.`;
    const created = MCP_TOOLS.propose_workout_change({
      title: "Protective Calf Deload (-15% Lower-Leg Load)",
      whatToChange: "Reduce calf raise weight by 15% and swap running for 20-min brisk walk",
      whyChange: `Last session calf soreness was ${latestWorkout.calfSoreness}/10`,
      supportingData: `Latest session: ${latestWorkout.title} (${latestWorkout.dateIso})`,
      expectedOutcome: "Pain-free lower-leg recovery without breaking workout habit",
      isTemporary: true
    });
    proposedChange = {
      id: created.recommendationId,
      category: "workout",
      title: "Protective Calf Deload (-15% Lower-Leg Load)",
      whatToChange: "Reduce calf raise weight by 15% and swap running for 20-min brisk walk",
      whyChange: `Last session calf soreness was ${latestWorkout.calfSoreness}/10`,
      supportingData: `Latest session: ${latestWorkout.title} (${latestWorkout.dateIso})`,
      expectedOutcome: "Pain-free lower-leg recovery without breaking workout habit",
      isTemporary: true
    };
  } else if (latestWorkout && latestWorkout.perceivedEffort <= 8) {
    summary = "Strong Session — Ready for Gradual Progression";
    recommendation = `Great execution on ${latestWorkout.title} (${Math.round(latestWorkout.totalVolumeKg)} kg @ RPE ${latestWorkout.perceivedEffort}). Next session: aim for +1 clean rep per set or +2 kg on primary lifts while keeping calf warmups consistent.`;
    const created = MCP_TOOLS.propose_workout_change({
      title: "Next-Session Progressive Overload (+1 Rep / +2 kg)",
      whatToChange: "Add +1 rep on compound lifts or +2 kg where top rep range was met",
      whyChange: `Controlled RPE ${latestWorkout.perceivedEffort}/10 with low soreness (${latestWorkout.calfSoreness}/10)`,
      supportingData: `${latestWorkout.title}: ${latestWorkout.totalSets} sets, ${Math.round(latestWorkout.totalVolumeKg)} kg`,
      expectedOutcome: "Steady lean strength gains without burnout",
      isTemporary: true
    });
    proposedChange = {
      id: created.recommendationId,
      category: "workout",
      title: "Next-Session Progressive Overload (+1 Rep / +2 kg)",
      whatToChange: "Add +1 rep on compound lifts or +2 kg where top rep range was met",
      whyChange: `Controlled RPE ${latestWorkout.perceivedEffort}/10 with low soreness (${latestWorkout.calfSoreness}/10)`,
      supportingData: `${latestWorkout.title}: ${latestWorkout.totalSets} sets, ${Math.round(latestWorkout.totalVolumeKg)} kg`,
      expectedOutcome: "Steady lean strength gains without burnout",
      isTemporary: true
    };
  }

  if (todayProtein < targetProtein * 0.75) {
    recommendation += ` Protein gap is ${targetProtein - todayProtein}g — pair today's PG dinner with affordable eggs/chicken (non-veg days) or soya chunks/paneer/curd (Tue/Sat veg days).`;
  }

  db.prepare("INSERT INTO usage_ledger (created_at, provider, tokens_used, estimated_cost_usd) VALUES (?, 'local-deterministic', 0, 0.0)").run(new Date().toISOString());

  return {
    summary,
    observedPatterns: `Workouts: ${progress.workoutsCount} | Volume: ${progress.totalVolumeKg} kg | Avg Calf Soreness: ${progress.avgCalfSoreness}/10 | Protein: ${todayProtein}/${targetProtein}g`,
    recommendation,
    proposedChange,
    confidence: "Evidence-backed from synced snapshot (0 tokens · $0.00)",
    usage: `${getMonthlyTokensUsed()}/${MONTHLY_TOKEN_BUDGET} monthly tokens`
  };
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    let raw = "";
    req.on("data", (c) => (raw += c));
    req.on("end", () => {
      try { resolve(raw ? JSON.parse(raw) : {}); } catch (e) { reject(e); }
    });
  });
}

function sendJson(res, status, obj) {
  res.writeHead(status, { "Content-Type": "application/json" });
  res.end(JSON.stringify(obj));
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url || "/", `http://${req.headers.host}`);

  if (url.pathname === "/health") {
    return sendJson(res, 200, {
      status: "ok",
      timezone: process.env.TZ || "Asia/Kolkata",
      geminiConfigured: Boolean(GEMINI_API_KEY),
      monthlyTokensUsed: getMonthlyTokensUsed(),
      monthlyTokenBudget: MONTHLY_TOKEN_BUDGET,
      mcpTools: Object.keys(MCP_TOOLS)
    });
  }

  // Authenticate all API & MCP routes
  const auth = req.headers.authorization || "";
  if (auth !== `Bearer ${PAIRING_TOKEN}`) {
    return sendJson(res, 401, { error: "Unauthorized: invalid device pairing token" });
  }

  try {
    if (req.method === "POST" && url.pathname === "/api/sync") {
      const body = await readJsonBody(req);
      db.prepare("INSERT INTO snapshots (synced_at, payload_json) VALUES (?, ?)").run(new Date().toISOString(), JSON.stringify(body));
      return sendJson(res, 200, { synced: true, receivedKeys: Object.keys(body) });
    }

    if (req.method === "POST" && url.pathname === "/api/coach/ask") {
      const { prompt = "", mode = "chat" } = await readJsonBody(req);
      const reply = await runCoachingAnalysis(prompt, mode);
      return sendJson(res, 200, reply);
    }

    if (req.method === "GET" && url.pathname === "/api/recommendations") {
      const rows = db.prepare("SELECT * FROM recommendations ORDER BY id DESC LIMIT 20").all();
      return sendJson(res, 200, { recommendations: rows });
    }

    if (req.method === "POST" && url.pathname.startsWith("/api/recommendations/")) {
      const id = Number(url.pathname.split("/").pop());
      const { status } = await readJsonBody(req);
      if (!["approved", "rejected"].includes(status)) return sendJson(res, 400, { error: "Invalid status" });
      db.prepare("UPDATE recommendations SET status = ? WHERE id = ?").run(status, id);
      return sendJson(res, 200, { id, status });
    }

    // Scheduled Coaching Trigger (Asia/Kolkata: morning | evening | weekly)
    if (req.method === "POST" && url.pathname === "/api/scheduler/run") {
      const { triggerType = "morning_review" } = await readJsonBody(req);
      const reply = await runCoachingAnalysis(`Run scheduled ${triggerType} in Asia/Kolkata`, triggerType);
      const saved = MCP_TOOLS.save_coaching_insight({ triggerType, summary: reply.summary, body: reply.recommendation });
      return sendJson(res, 200, { scheduledRun: true, triggerType, timezone: "Asia/Kolkata", ...saved, reply });
    }

    // Remote MCP Endpoint (JSON-RPC 2.0: tools/list & tools/call)
    if (req.method === "POST" && url.pathname === "/mcp") {
      const rpc = await readJsonBody(req);
      if (rpc.method === "tools/list") {
        return sendJson(res, 200, {
          jsonrpc: "2.0",
          id: rpc.id ?? 1,
          result: { tools: Object.keys(MCP_TOOLS).map((name) => ({ name })) }
        });
      }
      if (rpc.method === "tools/call") {
        const name = rpc.params?.name;
        const fn = MCP_TOOLS[name];
        if (!fn) return sendJson(res, 404, { jsonrpc: "2.0", id: rpc.id ?? 1, error: { code: -32601, message: `Unknown MCP tool: ${name}` } });
        const out = fn(rpc.params?.arguments || {});
        return sendJson(res, 200, { jsonrpc: "2.0", id: rpc.id ?? 1, result: { content: [{ type: "text", text: JSON.stringify(out) }] } });
      }
      return sendJson(res, 400, { jsonrpc: "2.0", id: rpc.id ?? 1, error: { code: -32600, message: "Unsupported MCP method" } });
    }

    sendJson(res, 404, { error: "Not found" });
  } catch (err) {
    sendJson(res, 500, { error: String(err?.message || err) });
  }
});

// Asia/Kolkata lightweight in-process scheduler check every 15 min
setInterval(() => {
  const ist = new Date().toLocaleTimeString("en-GB", { timeZone: "Asia/Kolkata", hour12: false });
  if (ist.startsWith("07:3") || ist.startsWith("21:3")) {
    runCoachingAnalysis("Scheduled IST check-in", ist.startsWith("07") ? "morning_review" : "evening_review").catch(() => {});
  }
}, 15 * 60 * 1000).unref();

server.listen(PORT, () => {
  console.log(`Arise Coaching Bridge + Remote MCP listening on :${PORT} (TZ=${process.env.TZ || "Asia/Kolkata"})`);
});
