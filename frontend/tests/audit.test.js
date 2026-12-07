import test from "node:test";
import assert from "node:assert/strict";
import { loadAudit } from "../src/features/admin/operations/auditApi.js";

test("작업 이력은 서버 기본 제한과 정렬을 유지하고 실패 응답을 빈 목록과 구분한다", async (t) => {
  t.mock.method(globalThis, "fetch", () => {});
  globalThis.window = { location: { origin: "http://localhost" } };
  t.after(() => { delete globalThis.window; });
  const rows = [{ id: 3, actor: null }, { id: 1, actor: "admin" }];
  fetch.mock.mockImplementation(async (url) => {
    assert.equal(url.pathname + url.search, "/api/admin/audit");
    return Response.json(rows);
  });
  const request = new Request("http://localhost/admin/audit");
  assert.deepEqual(await loadAudit({ request }), rows);
  fetch.mock.mockImplementation(async () => Response.json([]));
  assert.deepEqual(await loadAudit({ request }), []);
  fetch.mock.mockImplementation(async () => Response.json({ message: "조회 실패" }, { status: 503 }));
  await assert.rejects(loadAudit({ request }), /조회 실패/);
});
