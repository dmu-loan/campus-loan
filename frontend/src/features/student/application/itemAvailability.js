export function applicationUnavailable(item, home) {
  if (!home.open) return home.closedReason || "운영이 종료됐어요.";
  if (item.available <= 0) return "남은 수량이 없어요.";
  const cutoff = home.policy.applyCutoff;
  if (!item.nextDay && cutoff && home.now.slice(11, 16) >= cutoff.slice(0, 5)) {
    return `당일 반납 물품 신청이 ${cutoff.slice(0, 5)}에 마감됐어요.`;
  }
  return "";
}
