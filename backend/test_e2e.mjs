import assert from "node:assert/strict";

const BASE = "http://127.0.0.1:8787";
const HEADERS = {
  "Content-Type": "application/json",
  Authorization: "Bearer arise-local-dev-token"
};

async function run() {
  // 1. Health & Unauth security check
  const health = await (await fetch(`${BASE}/health`)).json();
  assert.equal(health.status, "ok");
  assert.equal(health.mcpTools.length, 10);
  const unauth = await fetch(`${BASE}/api/recommendations`);
  assert.equal(unauth.status, 401);
  console.log("1. Auth & Health verified (10 MCP tools active)");

  // 2. Sync Android workout + profile (notice sensitive health/abstinence omitted!)
  const syncRes = await (await fetch(`${BASE}/api/sync`, {
    method: "POST",
    headers: HEADERS,
    body: JSON.stringify({
      profile: { displayName: "Challenger", currentWeightKg: 78, gradualProteinTargetG: 105, vegDaysCsv: "2,6" },
      workouts: [{ dateIso: "2026-12-28", title: "Full Body A · Upper + Squat + Calves", totalVolumeKg: 4200, totalSets: 14, perceivedEffort: 7, calfSoreness: 2 }],
      meals: [{ dateIso: "2026-12-28", slot: "breakfast", foodName: "PG: Idli + Sambar", kcal: 360, proteinG: 10 }],
      campaign: { season: 1, day: 1, level: 2, totalXp: 195, overallStreak: 1 }
    })
  })).json();
  assert.equal(syncRes.synced, true);
  assert.ok(!syncRes.receivedKeys.includes("abstinence"), "Private abstinence must NOT be synced by default");
  console.log("2. Sync & Privacy boundary verified:", syncRes.receivedKeys.join(", "));

  // 3. Remote MCP tools/list & tools/call (get_workout_history)
  const mcpList = await (await fetch(`${BASE}/mcp`, {
    method: "POST",
    headers: HEADERS,
    body: JSON.stringify({ jsonrpc: "2.0", id: 1, method: "tools/list" })
  })).json();
  assert.equal(mcpList.result.tools.length, 10);

  const mcpWorkouts = await (await fetch(`${BASE}/mcp`, {
    method: "POST",
    headers: HEADERS,
    body: JSON.stringify({ jsonrpc: "2.0", id: 2, method: "tools/call", params: { name: "get_workout_history", arguments: {} } })
  })).json();
  const parsedWorkouts = JSON.parse(mcpWorkouts.result.content[0].text);
  assert.equal(parsedWorkouts[0].totalVolumeKg, 4200);
  console.log("3. Remote MCP get_workout_history verified:", parsedWorkouts[0].title);

  // 4. Ask Coach -> structured recommendation -> Approve -> Persisted
  const coachReply = await (await fetch(`${BASE}/api/coach/ask`, {
    method: "POST",
    headers: HEADERS,
    body: JSON.stringify({ prompt: "Review my workout and suggest next session targets", mode: "chat" })
  })).json();
  assert.ok(coachReply.proposedChange?.id, "Coach must propose structured workout change");
  console.log("4. Coach structured recommendation generated:", coachReply.proposedChange.title);

  const approveRes = await (await fetch(`${BASE}/api/recommendations/${coachReply.proposedChange.id}`, {
    method: "POST",
    headers: HEADERS,
    body: JSON.stringify({ status: "approved" })
  })).json();
  assert.equal(approveRes.status, "approved");
  console.log("5. User approval persisted for recommendation #" + approveRes.id);

  // 5. Scheduled Asia/Kolkata coaching trigger
  const schedRes = await (await fetch(`${BASE}/api/scheduler/run`, {
    method: "POST",
    headers: HEADERS,
    body: JSON.stringify({ triggerType: "morning_review" })
  })).json();
  assert.equal(schedRes.scheduledRun, true);
  assert.equal(schedRes.timezone, "Asia/Kolkata");
  console.log("6. Scheduled Asia/Kolkata coaching run verified (insight #" + schedRes.insightId + ")");
  console.log("\nALL E2E COACHING BRIDGE & MCP TESTS PASSED!");
}

run().catch((e) => { console.error(e); process.exit(1); });
