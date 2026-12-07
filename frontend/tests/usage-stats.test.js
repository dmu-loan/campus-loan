import test from "node:test";
import assert from "node:assert/strict";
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
