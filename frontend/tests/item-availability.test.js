import test from "node:test";
import assert from "node:assert/strict";
import { applicationUnavailable, nextPolicyRefresh } from "../src/features/student/application/itemAvailability.js";

test("서버 시각 기준으로 마감 정각부터 당일 반납 물품만 막는다", () => {
  const home = { open: true, now: "2026-12-04T16:29:59", policy: { applyCutoff: "16:30:00" } };
  const item = { available: 1, nextDay: false };
  assert.equal(applicationUnavailable(item, home), "");
  home.now = "2026-12-04T16:30:00";
  assert.match(applicationUnavailable(item, home), /16:30/);
  assert.equal(applicationUnavailable({ ...item, nextDay: true }, home), "");
  assert.match(applicationUnavailable({ ...item, nextDay: true, available: 0 }, home), /수량/);
  assert.match(applicationUnavailable(item, { ...home, open: false, closedReason: "공휴일" }), /공휴일/);
});

test("마감 직전부터 서버의 초 단위 경계와 다음 운영 상태 조회 시각을 따른다", () => {
  const home = { open: true, now: "2026-12-07T16:30:01", policy: { applyCutoff: "16:30:30", closes: "17:00:00" } };
  const item = { available: 1, nextDay: false };
  assert.equal(applicationUnavailable(item, home), "");
  assert.equal(nextPolicyRefresh(home), 29100);
  home.now = "2026-12-07T16:30:30";
  assert.match(applicationUnavailable(item, home), /마감/);
  assert.equal(nextPolicyRefresh(home), 1770100);
});
