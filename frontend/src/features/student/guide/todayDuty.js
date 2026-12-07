import { apiClient } from "../../../lib/apiClient.js";

export async function loadToday(signal) {
  const data = await apiClient("/api/duty/today", { signal });
  if (!Array.isArray(data?.slots)) throw new Error("당직 연락처 응답을 확인할 수 없습니다.");
  return data.slots.map((slot, index) => {
    const phone = String(slot.phone || "").replace(/[-\s()]/g, "");
    return { label: slot.label, phone: /^\+?\d{7,15}$/.test(phone) ? phone : null, index };
  });
}
