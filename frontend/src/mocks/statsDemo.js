const weekdays = [..."월화수목금토일"];
const hourLabels = ["09–12시", "12–15시", "15–18시", "그 외"];
const dateKey = (date) => date.toISOString().slice(0, 10);
const asDate = (key) => new Date(key + "T00:00:00Z");
const advance = (date, days) => date.setUTCDate(date.getUTCDate() + days);
const buckets = (counts) => [...counts].map(([label, count]) => ({ label, count }));

function periodKey(key, period) {
  if (period === "month") return key.slice(0, 7);
  if (period !== "week") return key;
  const date = asDate(key);
  advance(date, -((date.getUTCDay() + 6) % 7));
  return dateKey(date);
}

// 데모 서버에서도 승인·반납 후 현재 대여 기록을 다시 집계한다.
export function statsDemo(home, loans, params) {
  const end = params.get("to") || home.now.slice(0, 10);
  const defaultStart = asDate(end);
  advance(defaultStart, -29);
  const period = params.get("period") || "day";
  const fail = (message, status = 400) => ({ status, body: { message } });
  if (!Number.isFinite(defaultStart.getTime())) return fail("종료일을 확인해 주세요.");
  const start = params.get("from") || dateKey(defaultStart);
  if (!Number.isFinite(asDate(start).getTime()) || start > end ||
      !["day", "week", "month"].includes(period)) return fail("조회 기간과 단위를 확인해 주세요.");
  const itemId = params.get("itemId");
  const catalog = new Map(home.items.map((item) => [item.id, item.name]));
  const found = loans.filter((loan) => {
    const date = loan.issuedAt.slice(0, 10);
    return date >= start && date <= end && (!itemId || String(loan.itemId) === itemId);
  });
  for (const loan of found) catalog.set(loan.itemId, loan.itemTitle);
  if (itemId && !catalog.has(Number(itemId))) return fail("없는 물품입니다.", 404);
  const items = [...catalog].filter(([id]) => !itemId || String(id) === itemId);
  const itemCounts = new Map(items.map(([id]) => [id, 0]));
  const daily = new Map();
  for (const day = asDate(start); day <= asDate(end); advance(day, 1)) {
    daily.set(periodKey(dateKey(day), period), 0);
  }
  const byWeekday = new Map(weekdays.map((label) => [label, 0]));
  const byHour = new Map(hourLabels.map((label) => [label, 0]));
  for (const loan of found) {
    const key = loan.issuedAt.slice(0, 10);
    const dayLabel = weekdays[(asDate(key).getUTCDay() + 6) % 7];
    const hour = Number(loan.issuedAt.slice(11, 13));
    const hourLabel = hourLabels[hour >= 9 && hour < 18 ? Math.floor((hour - 9) / 3) : 3];
    const periodLabel = periodKey(key, period);
    daily.set(periodLabel, daily.get(periodLabel) + 1);
    itemCounts.set(loan.itemId, itemCounts.get(loan.itemId) + 1);
    byWeekday.set(dayLabel, byWeekday.get(dayLabel) + 1);
    byHour.set(hourLabel, byHour.get(hourLabel) + 1);
  }
  const returned = found.filter((loan) => loan.returnedAt);
  const late = returned.filter((loan) => loan.late).length;
  const minutes = returned.reduce((sum, loan) =>
    sum + (Date.parse(loan.returnedAt + "+09:00") - Date.parse(loan.issuedAt + "+09:00")) / 60000, 0);
  return { status: 200, body: {
    summary: {
      approved: found.length, averageMinutes: returned.length ? Math.round(minutes / returned.length) : null,
      unreturned: found.length - returned.length,
      awaitingSettlement: found.filter((loan) => loan.status === "AWAITING_SETTLEMENT").length,
      late, lateRate: returned.length ? Math.round(late * 1000 / returned.length) / 10 : null,
    },
    byItem: items.map(([itemId, label]) => ({ itemId, label, count: itemCounts.get(itemId) })),
    trend: buckets(daily), byWeekday: buckets(byWeekday), byHour: buckets(byHour),
  } };
}
