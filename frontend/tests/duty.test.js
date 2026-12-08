import test from "node:test";
import assert from "node:assert/strict";
import { monthMessage } from "../src/features/admin/duty/dutyApi.js";

test("시트 미연결·해당 월 탭 없음·빈 당직표를 구분한다", () => {
  const base = { sheetConnected: false, monthAvailable: false, days: [] };
  assert.match(monthMessage(base), /연결되지/);
  assert.match(monthMessage({ ...base, sheetConnected: true }), /탭이 없/);
  assert.match(monthMessage({ ...base, sheetConnected: true, monthAvailable: true }), /등록된 당직/);
  assert.equal(monthMessage({ sheetConnected: true, monthAvailable: true, days: [{ slots: [{ name: "임원" }] }] }), "");
  assert.throws(() => monthMessage({ days: [] }));
});
