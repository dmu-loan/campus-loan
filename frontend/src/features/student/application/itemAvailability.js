export function applicationUnavailable(item, home) {
  if (!home.open) return home.closedReason || "운영이 종료됐어요.";
  if (!item) return "선택한 물품을 더 이상 신청할 수 없어요.";
  if (item.available <= 0) return "남은 수량이 없어요.";
  const cutoff = home.policy.applyCutoff;
  if (!item.nextDay && cutoff && home.now.slice(11, 19).padEnd(8, ":00") >= cutoff.padEnd(8, ":00")) {
    return `당일 반납 물품 신청이 ${cutoff.slice(0, 5)}에 마감됐어요.`;
  }
  return "";
}

// 운영일·공휴일을 클라이언트에서 계산하지 않고 경계 시각에 홈 API를 다시 읽는다.
export function nextPolicyRefresh(home) {
  const now = Date.parse(home.now + "+09:00");
  if (!Number.isFinite(now)) return null;
  const day = home.now.slice(0, 10);
  const midnight = Date.parse(day + "T00:00:00+09:00") + 86400000;
  const boundaries = [home.policy.opens, home.policy.applyCutoff, home.policy.closes]
    .filter(Boolean)
    .map(time => Date.parse(day + "T" + time + "+09:00"));
  return Math.min(midnight, ...boundaries.filter(time => time > now)) - now + 100;
}
