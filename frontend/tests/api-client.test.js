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


test("API 요청은 비 HTTP(S) URL을 거부하고 요청 보안 정책을 고정한다", async (t) => {
  globalThis.window = { location: { origin: "https://campus.example" } };
  globalThis.document = { cookie: "XSRF-TOKEN=test" };
  t.after(() => { delete globalThis.window; delete globalThis.document; });
  const http = t.mock.method(globalThis, "fetch", async () => new Response(null, { status: 204 }));
  for (const url of [
    "https://other.example/api",
    "//other.example/api",
    "blob:https://campus.example/test",
    "data:text/plain,test",
  ]) {
    await assert.rejects(apiClient(url), /다른 출처/);
  }
  assert.equal(http.mock.calls.length, 0);
  await apiClient("/api/auth/logout", {
    method: "POST",
    mode: "cors",
    redirect: "follow",
    credentials: "omit",
  });
  const options = http.mock.calls[0].arguments[1];
  assert.equal(options.mode, "same-origin");
  assert.equal(options.redirect, "error");
  assert.equal(options.credentials, "include");
  assert.equal(options.headers.get("X-XSRF-TOKEN"), "test");
});
