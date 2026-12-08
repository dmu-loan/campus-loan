import test from "node:test";
import assert from "node:assert/strict";
import { policyFields, closureFields, loadSettings, changeSettings, validHolidayYear } from "../src/features/admin/operations/policy.js";

function form(fields) {
  const data = new FormData();
  for (const [key, value] of fields) data.append(key, value);
  return data;
}

const policy = [
  ["weekday", "1"], ["weekday", "5"], ["opens", "09:00"],
  ["closes", "17:00:00"], ["applyCutoff", "17:00"], ["useHolidays", "on"],
];

test("운영 정책은 시각을 초 단위로 통일하고 마감 경계와 중복 요일을 검증한다", () => {
  assert.deepEqual(policyFields(form(policy)), {
    weekdays: [1, 5], opens: "09:00:00", closes: "17:00:00",
    applyCutoff: "17:00:00", useHolidays: true,
  });
  const invalid = form(policy);
  invalid.set("applyCutoff", "17:00:01");
  assert.throws(() => policyFields(invalid), /시각/);
  assert.throws(() => policyFields(form([...policy, ["weekday", "1"]])), /요일/);
});

test("중단 기간은 하루 휴무를 허용하고 날짜 순서와 사유를 검증한다", () => {
  const fields = form([["startsOn", "2026-12-14"], ["endsOn", "2026-12-14"], ["reason", " 시험 "]]);
  assert.deepEqual(closureFields(fields), { startsOn: "2026-12-14", endsOn: "2026-12-14", reason: "시험" });
  fields.set("endsOn", "2026-12-13");
  assert.throws(() => closureFields(fields), /종료일/);
  fields.set("endsOn", "2026-12-14");
  fields.set("reason", " ");
  assert.throws(() => closureFields(fields), /사유/);
});

test("공휴일 조회 오류는 빈 목록과 구분하고 나머지 운영 설정을 유지한다", async () => {
  const request = new Request("http://localhost/admin/settings?year=2027&includePast=true");
  const calls = [];
  const load = (fail) => loadSettings({ request }, async (path, { signal }) => {
    assert.equal(signal, request.signal);
    calls.push(path);
    if (path.includes("holidays") && fail) throw new Error("조회 실패");
    return path.endsWith("policy") ? { weekdays: [1] } : [];
  });
  assert.deepEqual((await load(true)).holidays, { error: "조회 실패" });
  assert.deepEqual((await load(false)).holidays, { rows: [] });
  assert.ok(calls.includes("/api/admin/closures?includePast=true"));
  assert.ok(calls.includes("/api/admin/holidays?year=2027"));
});

test("운영 설정 저장은 계약에 맞게 요청하고 실패 메시지를 유지한다", async () => {
  const request = (fields) => new Request("http://localhost/admin/settings", {
    method: "POST", body: form(fields),
  });
  const saved = await changeSettings({ request: request([["intent", "policy"], ...policy]) }, async (path, options) => {
    assert.equal(path, "/api/admin/policy");
    assert.equal(options.method, "PUT");
    assert.equal(JSON.parse(options.body).applyCutoff, "17:00:00");
  });
  assert.ok(saved.message);
  const failed = await changeSettings({ request: request([["intent", "remove"], ["id", "7"]]) }, async (path, options) => {
    assert.equal(path, "/api/admin/closures/7");
    assert.equal(options.method, "DELETE");
    throw new Error("없는 기간");
  });
  assert.deepEqual(failed, { error: "없는 기간" });
});


test("공휴일 조회 연도는 서버와 같은 경계를 사용하고 잘못된 URL은 API에 전달하지 않는다", async () => {
  for (const year of ["2000", "2100"]) assert.equal(validHolidayYear(year), true);
  for (const year of ["1999", "2101", "2026.5", "2e3", "", "abc"]) {
    assert.equal(validHolidayYear(year), false);
    const calls = [];
    const result = await loadSettings({ request: new Request("http://localhost/admin/settings?year=" + encodeURIComponent(year)) }, async (path) => {
      calls.push(path);
      return [];
    });
    assert.match(result.holidays.error, /2000~2100/);
    assert.ok(validHolidayYear(result.year));
    assert.equal(calls.some(path => path.includes("holidays")), false);
    assert.equal(calls.length, 2);
  }
});
