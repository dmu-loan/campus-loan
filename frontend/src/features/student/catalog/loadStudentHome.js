import { apiClient } from "../../../lib/apiClient.js";

export async function loadStudentHome({ request }) {
  const data = await apiClient("/api/home", { signal: request.signal });
  return {
    ...data,
    closed: data.open ? "" : data.closedReason || "현재 신청할 수 없습니다.",
    items: data.items.map((item) => ({
      ...item,
      name: item.title,
      due: item.dueAt,
      returnPolicy: item.nextDay ? "NEXT_BUSINESS_DAY" : "SAME_DAY",
    })),
    closures: data.closures.map((period) => ({
      ...period,
      starts: period.startsOn,
      ends: period.endsOn,
    })),
  };
}
