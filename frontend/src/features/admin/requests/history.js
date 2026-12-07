import { apiClient } from "../../../lib/apiClient.js";

export const requestStatuses = {
  APPROVED: "승인",
  CANCELED: "취소",
  PENDING: "대기",
};
export async function loadHistory({ request }) {
  const selected = new URL(request.url).searchParams.get("status");
  const status = Object.hasOwn(requestStatuses, selected)
    ? selected
    : "APPROVED";
  try {
    const rows = await apiClient("/api/admin/applications?status=" + status, {
      signal: request.signal,
    });
    if (!Array.isArray(rows)) throw new Error("신청 목록 응답 오류");
    return { status, rows };
  } catch (error) {
    if (request.signal.aborted) throw error;
    return { status, rows: null, message: error.status === 403 ? error.message : null };
  }
}
