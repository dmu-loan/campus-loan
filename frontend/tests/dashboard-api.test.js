import test from "node:test";
import assert from "node:assert/strict";
import { loadDashboard } from "../src/features/admin/dashboard/loadDashboard.js";

const request = new Request("https://example.org/admin");
const dashboard = { now: "2026-12-08T12:00", week: { daily: [], items: [] } };

test("대시보드는 신청 대기 목록 조회 실패와 빈 목록을 구분한다", async () => {
  const get = (pending) => (url) => url.endsWith("dashboard") ? dashboard : pending;
  assert.deepEqual((await loadDashboard({ request }, get([]))).recent, []);
  const partial = await loadDashboard({ request }, get(Promise.reject(new Error("오프라인"))));
  assert.equal(partial.dashboard, dashboard);
  assert.equal(partial.recent, null);
  await assert.rejects(loadDashboard({ request }, async () => null), /응답/);
});

test("최근 대기 신청은 접수 시각과 식별자 역순으로 5개를 표시한다", async () => {
  const rows = Array.from({ length: 7 }, (_, id) => ({ id, createdAt: "2026-12-08T11:00" }));
  const data = await loadDashboard({ request }, (url) => url.endsWith("dashboard") ? dashboard : rows);
  assert.deepEqual(data.recent.map((row) => row.id), [6, 5, 4, 3, 2]);
});


test("대시보드 전체 오류와 일부 조회 오류 이후 다시 조회하면 정상 데이터로 복구한다", async (t) => {
  globalThis.window = { location: { origin: "https://example.org" } };
  globalThis.document = { cookie: "" };
  t.after(() => { delete globalThis.window; delete globalThis.document; });
  let phase = "dashboard-error";
  const row = { id: 7, createdAt: "2026-12-08T11:00" };
  const http = t.mock.method(globalThis, "fetch", async (url) => {
    if (url.pathname === "/api/admin/dashboard") {
      return phase === "dashboard-error"
        ? Response.json({ message: "대시보드 조회 실패" }, { status: 503 })
        : Response.json(dashboard);
    }
    assert.equal(url.pathname, "/api/admin/applications");
    assert.equal(url.searchParams.get("status"), "PENDING");
    return phase === "partial-error"
      ? Response.json({ message: "신청 조회 실패" }, { status: 503 })
      : Response.json([row]);
  });
  await assert.rejects(loadDashboard({ request }), /대시보드 조회 실패/);
  phase = "partial-error";
  const partial = await loadDashboard({ request });
  assert.deepEqual(partial.dashboard, dashboard);
  assert.equal(partial.recent, null);
  phase = "recovered";
  assert.deepEqual(await loadDashboard({ request }), { dashboard, recent: [row] });
  assert.equal(http.mock.calls.length, 6);
});
