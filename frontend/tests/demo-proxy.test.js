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
