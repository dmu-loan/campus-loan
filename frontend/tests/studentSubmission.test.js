import assert from "node:assert/strict";
import test from "node:test";
import { readFileSync } from "node:fs";
import { createLoanDemo } from "../src/mocks/loanDemo.js";
const data = JSON.parse(
  readFileSync(new URL("../src/mocks/admin.json", import.meta.url)),
);
test("같은 학번의 대기 신청과 미반납 대여는 중복 접수를 막고 취소·반납 후 재신청할 수 있다", () => {
  const api = createLoanDemo(data);
  const body = {
    studentNo: "20261111",
    name: "학생",
    itemId: 1,
    consent: true,
    requestToken: "first",
  };
  const submit = (token, itemId = 1) =>
    api("POST", "/api/applications", { ...body, requestToken: token, itemId });
  const first = submit("first");
  assert.equal(first.status, 201);
  assert.deepEqual(submit("first"), first);
  assert.equal(submit("new", 2).status, 409);
  const path = "/api/admin/applications/";
  assert.equal(
    api("POST", path + first.body.id + "/cancel", { reason: "일정 변경" })
      .status,
    204,
  );
  const second = submit("second");
  assert.equal(second.status, 201);
  const loan = api("POST", path + second.body.id + "/approve", {
    unitIds: [11],
    staffId: 1,
    depositReceived: true,
    cardReceived: true,
  });
  assert.equal(loan.status, 200);
  assert.equal(submit("third", 2).status, 409);
  assert.equal(
    api("POST", "/api/admin/loans/" + loan.body.id + "/return", {
      depositReturned: true,
      cardReturned: true,
    }).status,
    200,
  );
  assert.equal(submit("third", 2).status, 201);
});
