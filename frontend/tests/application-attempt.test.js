import test from "node:test";
import assert from "node:assert/strict";
import {
  validateNewApplication,
  prepareApplicationAttempt,
  isUncertainApplicationError,
} from "../src/features/student/application/applicationAttempt.js";

const form = {
  faculty: "컴퓨터공학부", department: "컴퓨터소프트웨어공학과",
  studentNo: "20261234", name: "테스트", phone: "010-1234-5678",
  item: "7", consent: true,
};
const item = { id: 7, title: "우산", available: 1, nextDay: true, pickupNote: "수령 안내" };
const home = { open: true, now: "2026-12-08T14:00:00", policy: {}, items: [item] };

test("신규 신청에서 삭제된 물품과 재고 소진은 안내하고 제출하지 않는다", () => {
  assert.match(validateNewApplication(form, undefined, { ...home, items: [] }).error, /물품/);
  assert.match(prepareApplicationAttempt(form, { ...item, available: 0 }, home, null).error, /수량/);
});

test("재시도는 품목 삭제·운영 종료 이후에도 원래 payload와 토큰을 유지한다", () => {
  const first = prepareApplicationAttempt(form, item, home, null, () => "token-1").attempt;
  const retry = prepareApplicationAttempt(
    { ...form, name: "변경" }, undefined, { ...home, open: false, items: [] },
    first, () => { throw new Error("새 토큰 생성 금지"); },
  ).attempt;
  assert.strictEqual(retry, first);
  assert.equal(retry.payload.requestToken, "token-1");
  assert.equal(retry.payload.phone, "01012345678");
  assert.equal(retry.payload.itemId, 7);
  assert.equal(retry.item.pickupNote, "수령 안내");
});

test("서버 확정 오류와 접수 불확실 오류를 구분한다", () => {
  for (const status of [400, 404, 409, 422]) {
    assert.equal(isUncertainApplicationError({ status }), false);
  }
  for (const status of [undefined, 401, 403, 408, 429, 500, 503]) {
    assert.equal(isUncertainApplicationError({ status }), true);
  }
  // 동시 요청과 겹친 409는 같은 토큰이 이미 접수됐을 수 있다.
  assert.equal(isUncertainApplicationError({ status: 409, code: "CONCURRENT_REQUEST" }), true);
});

test("API 오류의 code를 오류 객체에 담는다", async (t) => {
  globalThis.window = { location: { origin: "https://campus.example" } };
  globalThis.document = { cookie: "XSRF-TOKEN=test" };
  t.after(() => { delete globalThis.window; delete globalThis.document; });
  t.mock.method(globalThis, "fetch", async () =>
    Response.json({ message: "다른 요청과 겹쳤습니다.", code: "CONCURRENT_REQUEST" }, { status: 409 }));
  const first = prepareApplicationAttempt(form, item, home, null, () => "token-1").attempt;
  await assert.rejects(submitApplication(first.payload), (error) =>
    error.status === 409 && error.code === "CONCURRENT_REQUEST" && isUncertainApplicationError(error));
});

import { submitApplication, validateApplicationResponse } from "../src/features/student/application/submitApplication.js";

test("같은 토큰의 재조회가 이미 승인 또는 취소된 상태라도 정상 결과로 처리한다", () => {
  for (const status of ["PENDING", "APPROVED", "CANCELED"]) {
    const response = { id: 1, status };
    assert.equal(validateApplicationResponse(response), response);
  }
  assert.throws(() => validateApplicationResponse({ id: 1, status: "UNKNOWN" }), /결과/);
  assert.throws(() => validateApplicationResponse({ status: "PENDING" }), /결과/);
});


test("응답 유실 후 실제 FE API 호출은 같은 JSON과 토큰을 다시 보내고 승인 결과를 반환한다", async (t) => {
  globalThis.window = { location: { origin: "https://campus.example" } };
  globalThis.document = { cookie: "XSRF-TOKEN=test" };
  t.after(() => { delete globalThis.window; delete globalThis.document; });
  const first = prepareApplicationAttempt(form, item, home, null, () => "token-1").attempt;
  const http = t.mock.method(globalThis, "fetch", async () => { throw new TypeError("network lost"); });
  await assert.rejects(submitApplication(first.payload), (error) => isUncertainApplicationError(error));
  const retry = prepareApplicationAttempt(form, undefined, { ...home, open: false, items: [] }, first).attempt;
  http.mock.mockImplementation(async () => Response.json({ id: 1, status: "APPROVED" }, { status: 201 }));
  const receipt = await submitApplication(retry.payload);
  assert.equal(receipt.status, "APPROVED");
  assert.equal(http.mock.calls.length, 2);
  const [initial, repeated] = http.mock.calls.map(call => call.arguments);
  assert.equal(initial[0].pathname, "/api/applications");
  assert.equal(repeated[0].pathname, initial[0].pathname);
  assert.equal(repeated[1].body, initial[1].body);
  assert.equal(JSON.parse(repeated[1].body).requestToken, "token-1");
  assert.equal(repeated[1].headers.get("X-XSRF-TOKEN"), "test");
});
