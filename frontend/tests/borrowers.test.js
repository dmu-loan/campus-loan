import test from "node:test";
import assert from "node:assert/strict";
import { borrowerQuery, restrictionChange } from "../src/features/admin/borrowers/borrowers.js";

test("목록 검색에 상세 학생 번호를 섞지 않는다", () => {
  const params = new URLSearchParams({ q: " 202601 ", suspended: "true", student: "20260101" });
  assert.equal(borrowerQuery(params), "q=202601&suspended=true");
});

test("제한 해제는 lateCount를 전송하지 않고 사유만 보존한다", () => {
  const form = new URLSearchParams({ intent: "suspension", suspended: "false", reason: "  검토 완료 ", lateCount: "0" });
  assert.deepEqual(restrictionChange(form), { path: "suspension", body: { reason: "검토 완료", suspended: false } });
});

test("지각 횟수 정정 시 범위와 사유를 검증한다", () => {
  const form = new URLSearchParams({ intent: "late-count", lateCount: "0", reason: "기록 정정" });
  assert.equal(restrictionChange(form).body.lateCount, 0);
  form.set("lateCount", "1000");
  assert.throws(() => restrictionChange(form));
  form.set("lateCount", "3");
  form.set("reason", " ");
  assert.throws(() => restrictionChange(form));
});
