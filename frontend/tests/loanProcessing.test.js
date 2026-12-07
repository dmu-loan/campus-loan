import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { createLoanDemo } from "../src/mocks/loanDemo.js";
import {
  approveApplication,
  returnLoan,
} from "../src/features/admin/loans/processing.js";

const fixture = JSON.parse(
  readFileSync(new URL("../src/mocks/admin.json", import.meta.url)),
);
test("고유번호 두 개를 배정하고 물품 반납과 학생증 반환을 따로 처리한다", () => {
  const api = createLoanDemo(fixture);
  const approval = "/api/admin/applications/1/approve";
  const fields = {
    unitIds: [11, 12],
    staffId: 1,
    depositReceived: true,
    cardReceived: true,
  };
  const { body: loan, status } = api("POST", approval, fields);
  assert.equal(status, 200);
  assert.deepEqual(
    loan.units.map((u) => u.id),
    [11, 12],
  );
  assert.equal(api("POST", approval, fields).status, 409);
  assert.ok(
    !api("GET", "/api/admin/applications").body.some((a) => a.id === 1),
  );
  const path = "/api/admin/loans/" + loan.id;
  assert.equal(
    api("POST", path + "/return", { depositReturned: true }).body.status,
    "AWAITING_SETTLEMENT",
  );
  assert.equal(api("POST", path + "/return", {}).status, 409);
  assert.equal(
    api("POST", path + "/settle", { cardReturned: true }).body.status,
    "COMPLETED",
  );
  assert.equal(api("GET", path).body.depositReturned, true);
});
test("배정할 수 없는 고유번호가 포함되면 승인 전 상태를 유지한다", () => {
  const api = createLoanDemo(fixture);
  const path = "/api/admin/applications/1";
  assert.equal(
    api("POST", path + "/approve", { unitIds: [11, 999], staffId: 1 }).status,
    409,
  );
  const { body } = api("GET", path);
  assert.equal(body.status, "PENDING");
  assert.ok(body.availableUnits.some((u) => u.id === 11));
});
test("미수령 사유 및 추가 반환 선택을 제출 전에 확인한다", () => {
  const fields = new FormData();
  fields.set("unitId", "11");
  fields.set("staffId", "1");
  assert.throws(() => approveApplication(1, fields), /미수령|사유/);
  fields.set("cardReturned", "on");
  assert.throws(
    () =>
      returnLoan(
        {
          status: "AWAITING_SETTLEMENT",
          cardReceived: false,
          depositReceived: true,
        },
        fields,
      ),
    /선택/,
  );
});

test("반납 전에 지각 정정을 거절하고 반납 후 사유가 있는 경우에만 저장한다", () => {
  const api = createLoanDemo(fixture);
  const rows = api("GET", "/api/admin/loans").body;
  const active = rows.find((record) => !record.returnedAt);
  const path = "/api/admin/loans/" + active.id;
  const correction = { late: true, reason: "실제 반납 시각 확인" };
  assert.equal(api("PATCH", path + "/late", correction).status, 409);
  api("POST", path + "/return", {});
  assert.equal(api("PATCH", path + "/late", { ...correction, reason: " " }).status, 400);
  assert.equal(api("PATCH", path + "/late", correction).status, 200);
  assert.equal(api("GET", path).body.late, true);
  const day = active.issuedAt.slice(0, 10);
  const onDay = api("GET", "/api/admin/loans?from=" + day + "&to=" + day).body;
  assert.ok(onDay.some(row => row.id === active.id));
  assert.ok(onDay.every(row => row.issuedAt.startsWith(day)));
});
