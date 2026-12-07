import assert from "node:assert/strict";
import test from "node:test";
import { readFileSync } from "node:fs";
import { createLoanDemo } from "../src/mocks/loanDemo.js";
test("취소 사유를 검증하고 대기 목록에서 취소 이력으로 이동한다", () => {
  const api = createLoanDemo(
    JSON.parse(
      readFileSync(new URL("../src/mocks/admin.json", import.meta.url)),
    ),
  );
  const list = "/api/admin/applications";
  const cancel = list + "/1/cancel";
  for (const reason of ["  ", "가".repeat(181)])
    assert.equal(api("POST", cancel, { reason }).status, 400);
  assert.equal(api("POST", cancel, { reason: "일정 변경" }).status, 204);
  assert.equal(api("POST", cancel, { reason: "중복 요청" }).status, 409);
  assert.equal(
    api("GET", list + "?status=CANCELED").body.find((a) => a.id === 1)
      .cancelReason,
    "일정 변경",
  );
  assert.ok(!api("GET", list + "?status=PENDING").body.some((a) => a.id === 1));
});
