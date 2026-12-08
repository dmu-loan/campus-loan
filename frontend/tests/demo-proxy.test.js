import test from "node:test";
import assert from "node:assert/strict";
import config from "../vite.config.js";

test("일반 dev 및 preview만 실제 백엔드 프록시를 사용한다", () => {
  for (const mode of ["development", "production"]) {
    const resolved = config({ mode });
    assert.equal(resolved.server.proxy["/api"], "http://localhost:8080");
    assert.equal(resolved.preview.proxy["/api"], "http://localhost:8080");
  }
});

test("데모 dev 및 preview는 미들웨어 미처리 요청에도 백엔드 프록시가 없다", () => {
  const resolved = config({ mode: "demo" });
  assert.deepEqual(resolved.server.proxy, {});
  assert.deepEqual(resolved.preview.proxy, {});
});

import { createServer as createHttpServer } from "node:http";
import { once } from "node:events";
import { mkdtemp, mkdir, writeFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createServer, preview } from "vite";

function closeHttp(server) {
  return new Promise((resolve, reject) => {
    server.close(error => error ? reject(error) : resolve());
    server.closeAllConnections();
  });
}

test("실제 Vite dev/preview HTTP 모드에서 일반 API 전달과 데모 격리를 확인한다", async (t) => {
  // A disposable HTTP sentinel, not Spring or any operational data.
  let backendRequests = 0;
  const backend = createHttpServer((_req, res) => {
    backendRequests++;
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ sentinel: true }));
  });
  backend.listen(0, "127.0.0.1");
  await once(backend, "listening");
  t.after(() => closeHttp(backend));
  const target = "http://127.0.0.1:" + backend.address().port;
  const root = await mkdtemp(join(tmpdir(), "campus-vite-qa-"));
  t.after(() => rm(root, { recursive: true, force: true }));
  const html = "<!doctype html><html lang='ko'><title>QA</title></html>";
  await writeFile(join(root, "index.html"), html);
  await mkdir(join(root, "dist"));
  await writeFile(join(root, "dist", "index.html"), html);

  for (const kind of ["dev", "preview"]) {
    for (const demo of [false, true]) {
      const mode = demo ? "demo" : kind === "dev" ? "development" : "production";
      const options = config({ mode });
      const listener = { host: "127.0.0.1", port: 0, strictPort: true };
      const inline = {
        ...options, configFile: false, root, mode, logLevel: "silent",
        optimizeDeps: { noDiscovery: true, include: [] },
        server: { ...options.server, ...listener, ...(demo ? {} : { proxy: { "/api": target } }) },
        preview: { ...options.preview, ...listener, ...(demo ? {} : { proxy: { "/api": target } }) },
      };
      const app = kind === "dev" ? await createServer(inline) : await preview(inline);
      try {
        if (kind === "dev") await app.listen();
        const base = "http://127.0.0.1:" + app.httpServer.address().port;
        const before = backendRequests;
        for (const path of ["/__mocks/admin.json", "/SRC/MOCKS/student.json"]) {
          assert.equal((await fetch(base + path)).status, 404);
        }
        const home = await fetch(base + "/api/home");
        assert.equal(home.status, 200);
        const body = await home.json();
        if (demo) {
          assert.ok(Array.isArray(body.items));
          const duty = await fetch(base + "/api/duty/today");
          assert.equal(duty.status, 200);
          assert.deepEqual(await duty.json(), { date: body.now.slice(0, 10), slots: [] });
          const unsupported = await fetch(base + "/api/unsupported");
          assert.equal(unsupported.status, 501);
          await unsupported.text();
          // This path is outside serveMocks but would match a prefix proxy.
          const near = await fetch(base + "/api-other");
          assert.notEqual(await near.text(), '{"sentinel":true}');
          assert.equal(backendRequests, before);
        } else {
          assert.deepEqual(body, { sentinel: true });
          const duty = await fetch(base + "/api/duty/today");
          assert.deepEqual(await duty.json(), { sentinel: true });
          assert.equal(backendRequests, before + 2);
        }
      } finally {
        if (kind === "dev") await app.close();
        else await closeHttp(app.httpServer);
      }
    }
  }
});
