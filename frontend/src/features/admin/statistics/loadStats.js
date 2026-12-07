import { apiClient } from "../../../lib/apiClient.js";

export function itemLabels(items) {
  const names = new Set();
  const duplicates = new Set();
  for (const { label } of items) {
    if (names.has(label)) duplicates.add(label);
    names.add(label);
  }
  return new Map(items.map(({ itemId, label }) => [
    itemId, duplicates.has(label) ? label + " (#" + itemId + ")" : label,
  ]));
}

export async function loadStats({ request }, get = apiClient) {
  const input = new URL(request.url).searchParams;
  const query = new URLSearchParams();
  for (const key of ["from", "to", "period"]) {
    if (input.get(key)) query.set(key, input.get(key));
  }
  const load = (params) => get("/api/admin/stats?" + params, { signal: request.signal });
  const allItems = load(query);
  const itemId = input.get("itemId");
  if (itemId) query.set("itemId", itemId);
  // 물품으로 좁힌 응답에는 한 품목만 남으므로 같은 기간의 전체 목록에서 선택지를 가져온다.
  const [totals, data] = await Promise.all([allItems, itemId ? load(query) : allItems]);
  if (!Array.isArray(totals?.byItem) || !data?.summary ||
      ![data.trend, data.byItem, data.byWeekday, data.byHour].every(Array.isArray)) {
    throw new Error("통계 응답을 확인할 수 없어요.");
  }
  const options = [...totals.byItem];
  // 조회 기간에 기록이 없는 숨김 물품도 직접 지정한 경우 선택을 유지한다.
  for (const row of data.byItem) {
    if (!options.some((option) => option.itemId === row.itemId)) options.push(row);
  }
  return { data, options };
}
