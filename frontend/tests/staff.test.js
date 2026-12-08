import test from "node:test";
import assert from "node:assert/strict";
import { accountBody } from "../src/features/admin/operations/staffApi.js";

function account(password) {
  return new URLSearchParams({ username: "office", role: "ADMIN", password });
}
test("계정 변경 시 빈 암호는 유지하고 신규 발급에서는 거절한다", () => {
  assert.equal(accountBody(account(""), true).password, null);
  assert.throws(() => accountBody(account(""), false));
});
test("비밀번호의 UTF-8 바이트 제한을 적용한다", () => {
  assert.equal(accountBody(account("가".repeat(24)), false).password.length, 24);
  assert.throws(() => accountBody(account("가".repeat(25)), true));
});
