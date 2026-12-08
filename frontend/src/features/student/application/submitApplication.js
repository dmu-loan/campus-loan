import { apiClient } from "../../../lib/apiClient.js";
export function validateApplicationResponse(result) {
  if (!Number.isInteger(result?.id) || result.id <= 0 || !["PENDING", "APPROVED", "CANCELED"].includes(result.status)) {
    throw new Error("신청 결과를 확인할 수 없어요. 같은 신청서로 다시 시도해 주세요.");
  }
  return result;
}

export async function submitApplication(payload) {
  const result = await apiClient("/api/applications", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  });
  return validateApplicationResponse(result);
}
