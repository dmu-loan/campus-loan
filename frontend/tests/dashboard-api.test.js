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
