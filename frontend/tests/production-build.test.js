import test from "node:test";
import assert from "node:assert/strict";
import { mkdtemp, readdir, readFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join, relative } from "node:path";
import { fileURLToPath } from "node:url";
import { build, preview } from "vite";

async function filesIn(dir) {
  const entries = await readdir(dir, { withFileTypes: true });
  const nested = await Promise.all(entries.map(entry => {
    const path = join(dir, entry.name);
    return entry.isDirectory() ? filesIn(path) : [path];
  }));
  return nested.flat();
}

test("실제 production 빌드에 mock 모듈·가상 신청 식별자·소스맵이 포함되지 않는다", { timeout: 60000 }, async (t) => {
  const root = fileURLToPath(new URL("../", import.meta.url));
  const outDir = await mkdtemp(join(tmpdir(), "campus-production-qa-"));
  t.after(() => rm(outDir, { recursive: true, force: true }));
  const moduleIds = [];
  await build({
    root,
    mode: "production",
    logLevel: "silent",
    build: { outDir, emptyOutDir: true },
    plugins: [{
      name: "qa-built-modules",
      generateBundle(_options, bundle) {
        for (const artifact of Object.values(bundle)) {
          if (artifact.type === "chunk") moduleIds.push(...Object.keys(artifact.modules));
        }
      },
    }],
  });
  assert.ok(moduleIds.length > 0, "production chunk modules must exist");
  assert.ok(!moduleIds.some(id => /(?:^|\/)src\/mocks\//i.test(id.replaceAll("\\", "/"))),
    "mock modules must not enter the production bundle");
  const files = await filesIn(outDir);
  const names = files.map(path => relative(outDir, path).replaceAll("\\", "/"));
  assert.ok(names.includes("index.html"));
  assert.ok(names.some(name => name.endsWith(".js")));
  assert.ok(!names.some(name => /(?:^|\/)(?:__mocks|mocks)(?:\/|$)|(?:^|\/)(?:admin|student)\.json$|\.map$/i.test(name)),
    "mock fixture files and source maps must not be published");
  const fixtures = JSON.parse(await readFile(join(root, "src/mocks/admin.json"), "utf8"));
  const studentNumbers = new Set([...fixtures.requests, ...fixtures.loans, ...fixtures.borrowers]
    .map(row => String(row.studentNo)).filter(value => /^\d{8}$/.test(value)));
  assert.ok(studentNumbers.size > 0, "fixture student identifiers must exist");
  for (const path of files.filter(path => /\.(?:js|html|json|css|txt)$/i.test(path))) {
    const text = await readFile(path, "utf8");
    assert.ok(![...studentNumbers].some(value => text.includes(value)), "fixture student identifier must not be published");
    assert.ok(!/-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----/.test(text), "private key marker must not be published");
    assert.ok(!/sourceMappingURL\s*=/.test(text), "source map reference must not be published");
  }
  const app = await preview({
    root, mode: "demo", logLevel: "silent", build: { outDir },
    preview: { host: "127.0.0.1", port: 0, strictPort: true },
  });
  try {
    const base = "http://127.0.0.1:" + app.httpServer.address().port;
    const home = await fetch(base + "/");
    assert.equal(home.status, 200);
    const html = await home.text();
    assert.match(html, /id="root"/);
    const direct = await fetch(base + "/admin/login");
    assert.equal(direct.status, 200);
    assert.equal(await direct.text(), html);
    for (const path of ["/__mocks/admin.json", "/SRC/MOCKS/student.json"]) {
      assert.equal((await fetch(base + path)).status, 404);
    }
    const data = await fetch(base + "/api/home");
    assert.equal(data.status, 200);
    assert.ok(Array.isArray((await data.json()).items));
  } finally {
    await new Promise((resolve, reject) => {
      app.httpServer.close(error => error ? reject(error) : resolve());
      app.httpServer.closeAllConnections();
    });
  }
});
