import { apiClient } from "../../../lib/apiClient.js";

export async function loadDashboard({ request }, get = apiClient) {
  const options = { signal: request.signal };
  const [dashboard, pending] = await Promise.allSettled([
    get("/api/admin/dashboard", options),
    get("/api/admin/applications?status=PENDING", options),
  ]);
  request.signal.throwIfAborted();
  if (dashboard.status === "rejected") throw dashboard.reason;
  const data = dashboard.value;
  if (!data?.now || !Array.isArray(data.week?.daily) || !Array.isArray(data.week?.items))
    throw new Error("대시보드 응답을 확인할 수 없습니다.");
  const recent = pending.status === "fulfilled" && Array.isArray(pending.value)
    ? [...pending.value].sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id).slice(0, 5)
    : null;
  return { dashboard: data, recent };
}
