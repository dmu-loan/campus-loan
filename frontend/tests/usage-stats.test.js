import test from "node:test";
import assert from "node:assert/strict";
import { statsDemo } from "../src/mocks/statsDemo.js";
import { itemLabels, loadStats } from "../src/features/admin/statistics/loadStats.js";

const rows = [
  { itemId: 4, label: "우산", count: 2 },
  { itemId: 11, label: "우산", count: 0 },
];
const response = { byItem: rows, summary: { averageMinutes: null, lateRate: null },
  trend: [], byWeekday: [], byHour: [] };

test("같은 물품명도 ID로 필터링하고 선택지와 집계가 섞이지 않는다", async () => {
  const urls = [];
  const request = new Request("https://example.org/admin/stats?from=2026-11-01&to=2026-11-30&period=month&itemId=11");
  const {data, options} = await loadStats({request}, (path, {signal}) => {
    assert.equal(signal, request.signal);
    urls.push(path);
    return path.includes("itemId=11") ? {...response, byItem:[rows[1]]} : response;
  });
  assert.equal(urls.length, 2);
  assert.ok(urls.every((url) => url.includes("from=2026-11-01&to=2026-11-30&period=month")));
  assert.equal(itemLabels(options).get(11), "우산 (#11)");
  assert.deepEqual(data.byItem, [rows[1]]);
  assert.equal(data.summary.lateRate, null);
});

test("전체 품목은 한 번만 조회하고 집계 실패를 0건으로 바꾸지 않는다", async () => {
  const request = new Request("https://example.org/admin/stats");
  let count = 0;
  await loadStats({request}, () => {count++; return response;});
  assert.equal(count, 1);
  await assert.rejects(loadStats({request}, () => ({})), /응답/);
});


test("데모는 기록 없는 구간·동명 물품을 유지하고 반납이 없으면 지각률을 비운다", () => {
  const home = { now: "2026-12-08T12:00", items: rows.map((row) => ({id: row.itemId, name: row.label})) };
  const loan = { issuedAt: "2026-12-08T12:00", itemId: 11, itemTitle: "우산", status: "RENTED" };
  const { body } = statsDemo(home, [loan], new URLSearchParams("from=2026-12-07"));
  assert.deepEqual(body.byItem.map((row) => row.count), [0, 1]);
  assert.deepEqual(body.trend.map((row) => row.count), [0, 1]);
  assert.deepEqual(body.byHour.map((row) => row.count), [0, 1, 0, 0]);
  assert.equal(body.summary.averageMinutes, null);
  assert.equal(body.summary.lateRate, null);
});
