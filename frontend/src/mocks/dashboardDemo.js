export function dashboardDemo(now, applications, loans) {
  const today = now.slice(0, 10);
  const daily = new Map();
  for (let offset = 6; offset >= 0; offset--) {
    const date = new Date(today + "T00:00:00Z");
    date.setUTCDate(date.getUTCDate() - offset);
    daily.set(date.toISOString().slice(0, 10), 0);
  }
  const items = new Map();
  for (const {itemId, itemTitle, issuedAt} of loans) {
    const date = issuedAt.slice(0, 10);
    if (!daily.has(date)) continue;
    daily.set(date, daily.get(date) + 1);
    const row = items.get(itemId) || { itemId, title: itemTitle, count: 0 };
    row.count++;
    items.set(itemId, row);
  }
  const count = (status) => loans.filter((row) => row.status === status).length;
  return {
    now,
    todayApplications: applications.filter((row) => row.createdAt.startsWith(today)).length,
    pendingApplications: applications.filter((row) => row.status === "PENDING").length,
    rentedLoans: count("RENTED"), overdueLoans: count("OVERDUE"),
    awaitingSettlement: count("AWAITING_SETTLEMENT"),
    week: {
      daily: [...daily].map(([date, count]) => ({ date, count })),
      items: [...items.values()].sort((a, b) => b.count - a.count),
    },
  };
}
