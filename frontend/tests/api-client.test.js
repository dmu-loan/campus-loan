import assert from "node:assert/strict";
import test from "node:test";
import { apiClient } from "../src/lib/apiClient.js";

test("API 요청은 세션을 포함하고 변경 요청에 CSRF 토큰을 보낸다", async (t) => {
  globalThis.window = { location: { origin: "http://localhost:5173" } };
  globalThis.document = { cookie: "other=a; XSRF-TOKEN=a%2Fb" };
  t.after(() => { delete globalThis.window; delete globalThis.document; });
  const http = t.mock.method(globalThis, "fetch", async () => new Response(null, { status: 204 }));
  await apiClient("/api/items");
  await apiClient("/logout", { method: "POST" });
  const [read, write] = http.mock.calls.map(call => call.arguments[1]);
  assert.equal(read.credentials, "include");
  assert.equal(read.headers.has("X-XSRF-TOKEN"), false);
  assert.equal(write.headers.get("X-XSRF-TOKEN"), "a/b");
  await assert.rejects(apiClient("https://example.org/api"), /다른 출처/);
  http.mock.mockImplementation(async () => Response.json({ message: "로그인이 필요합니다." }, { status: 401 }));
  await assert.rejects(apiClient("/api/items"), /로그인이 필요합니다/);
});
