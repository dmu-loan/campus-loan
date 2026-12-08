import test from "node:test";
import assert from "node:assert/strict";
import { createServer } from "node:http";
import { once } from "node:events";
import { serveMocks } from "../src/mocks/serveMocks.js";

async function start(t, demo) {
  const handlers = [];
  serveMocks({ middlewares: { use: (handler) => handlers.push(handler) } }, demo);
  const server = createServer((req, res) => {
    let i = 0;
    function next(error) {
      if (error) {
        res.writeHead(500);
        res.end("test middleware error");
        return;
      }
      const handler = handlers[i++];
      if (handler) handler(req, res, next);
      else {
        res.writeHead(418);
        res.end("downstream");
      }
    }
    next();
  });
  server.listen(0, "127.0.0.1");
  await once(server, "listening");
  t.after(() => new Promise(resolve => server.close(resolve)));
  return "http://127.0.0.1:" + server.address().port;
}

test("기본 모드는 mock 파일 요청을 차단하고 실제 API 요청을 후속 서버로 전달한다", async (t) => {
  const base = await start(t, false);
  for (const path of ["/__mocks/admin.json", "/src/mocks/admin.json", "/@fs/project/frontend/src/mocks/admin.json", "/src/%6docks/student.json", "/SRC/MOCKS/admin.json", "/__MOCKS/admin.json"]) {
    assert.equal((await fetch(base + path)).status, 404);
  }
  assert.equal((await fetch(base + "/api/home")).status, 418);
  assert.equal((await fetch(base + "/api/duty/today")).status, 418);
  assert.equal((await fetch(base + "/api/admin/staff", { method: "POST", body: "{}" })).status, 418);
});

test("데모 모드는 로그인·홈·대시보드를 유지하고 미지원 API는 실제 서버에 넘기지 않는다", async (t) => {
  const base = await start(t, true);
  assert.equal((await fetch(base + "/__mocks/admin.json")).status, 404);
  const home = await fetch(base + "/api/home");
  assert.equal(home.status, 200);
  const homeData = await home.json();
  assert.ok(Array.isArray(homeData.items));
  const duty = await fetch(base + "/api/duty/today");
  assert.equal(duty.status, 200);
  assert.equal(duty.headers.get("cache-control"), "no-store");
  assert.deepEqual(await duty.json(), { date: homeData.now.slice(0, 10), slots: [] });
  assert.equal((await fetch(base + "/api/admin/dashboard")).status, 401);
  const login = await fetch(base + "/api/auth/login", {
    method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ username: "demo", password: "demo" }),
  });
  assert.equal(login.status, 200);
  const cookie = login.headers.get("set-cookie").split(";")[0];
  const headers = { cookie };
  const dashboard = await fetch(base + "/api/admin/dashboard", { headers });
  assert.equal(dashboard.status, 200);
  assert.ok((await dashboard.json()).week);
  const unsupported = await fetch(base + "/api/admin/staff", { method: "POST", headers, body: "{}" });
  assert.equal(unsupported.status, 501);
  assert.match((await unsupported.json()).message, /데모/);
  assert.equal((await fetch(base + "/admin/staff")).status, 418);
});
