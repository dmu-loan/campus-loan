import assert from "node:assert/strict";
import test from "node:test";
import { dueDayLabel } from "../src/features/student/application/dueDayLabel.js";

test("한국 자정 기준으로 오늘과 내일을 구분한다", () => {
  const now = new Date("2026-11-26T15:00:00Z");
  assert.equal(dueDayLabel("2026-11-27T18:00", now), "오늘");
  assert.equal(dueDayLabel("2026-11-28T18:00", now), "내일");
});
test("금요일 대여의 월요일 반납은 날짜와 요일로 표시한다", () => {
  assert.equal(
    dueDayLabel("2026-11-30T18:00", new Date("2026-11-27T14:00:00+09:00")),
    "11월 30일(월)",
  );
});
