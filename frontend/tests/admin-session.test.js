import assert from "node:assert/strict";
import test from "node:test";
import {
  requireSession,
  loadLogin,
  login,
  logout,
} from "../src/features/auth/session.js";
import { apiClient } from "../src/lib/apiClient.js";

test("관리자 세션·권한·CSRF 응답을 구분한다", async (t) => {
  const origin = "http://localhost:5173";
  let redirected = null;
  globalThis.window = {
    location: {
      origin,
      pathname: "/admin/loans",
      replace: (path) => {
        redirected = path;
      },
    },
  };
  globalThis.document = { cookie: "XSRF-TOKEN=first" };
  t.after(() => {
    delete globalThis.window;
    delete globalThis.document;
  });
  const http = t.mock.method(globalThis, "fetch", async () =>
    Response.json({ message: "로그인 필요" }, { status: 401 }),
  );
  const args = { request: new Request(origin) };
  await assert.rejects(
    requireSession(args),
    (e) => e.headers.get("Location") === "/admin/login",
  );
  assert.equal(await loadLogin(args), null);
  await assert.rejects(login("bad", "wrong"), /로그인 필요/);
  assert.equal(redirected, null);
  await assert.rejects(apiClient("/api/admin/loans"), /로그인 필요/);
  assert.equal(redirected, "/admin/login");
  redirected = null;
  http.mock.mockImplementation(async () =>
    Response.json({ message: "권한 없음" }, { status: 403 }),
  );
  await assert.rejects(apiClient("/api/admin/staff"), /권한 없음/);
  assert.equal(redirected, null);
  const me = { username: "master", role: "MASTER", name: null, staffId: null };
  http.mock.mockImplementation(async () => Response.json(me));
  assert.deepEqual(await requireSession(args), me);
  assert.deepEqual(await login("master", "pw"), me);
  const opts = http.mock.calls.at(-1).arguments[1];
  assert.deepEqual(JSON.parse(opts.body), {
    username: "master",
    password: "pw",
  });
  assert.equal(opts.headers.get("X-XSRF-TOKEN"), "first");
  globalThis.document.cookie = "XSRF-TOKEN=after-login";
  http.mock.mockImplementation(async () => new Response(null, { status: 204 }));
  await logout();
  assert.equal(
    http.mock.calls.at(-1).arguments[1].headers.get("X-XSRF-TOKEN"),
    "after-login",
  );
});
