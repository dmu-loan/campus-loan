// 서버의 반납 기한은 캠퍼스 현지 시각(Asia/Seoul)이다.
const koreanDate = new Intl.DateTimeFormat("sv-SE", {
  timeZone: "Asia/Seoul",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
});

export function dueDayLabel(due, now = new Date()) {
  const [year, month, day] = due.slice(0, 10).split("-").map(Number);
  const dueDay = Date.UTC(year, month - 1, day);
  const today = Date.parse(koreanDate.format(now) + "T00:00:00Z");
  const days = (dueDay - today) / 86400000;
  if (days === 0) return "오늘";
  if (days === 1) return "내일";
  const weekday = "일월화수목금토"[new Date(dueDay).getUTCDay()];
  return month + "월 " + day + "일(" + weekday + ")";
}
