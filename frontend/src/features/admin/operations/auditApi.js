import { apiClient } from "../../../lib/apiClient.js";

// 서버에서 최근 200건을 최신순으로 반환한다.
export async function loadAudit({ request }) {
  const rows = await apiClient("/api/admin/audit", { signal: request.signal });
  if (!Array.isArray(rows)) throw new Error("작업 이력 응답을 확인할 수 없습니다.");
  return rows;
}
