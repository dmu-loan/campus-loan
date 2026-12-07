import { apiClient } from "../../../lib/apiClient.js";

export async function loadMonth({ request }) {
  const month = new URL(request.url).searchParams.get("month");
  const path = "/api/admin/duty" + (month ? "?month=" + encodeURIComponent(month) : "");
  try {
    const roster = await apiClient(path, { signal: request.signal });
    return { roster, message: monthMessage(roster) };
  } catch (error) {
    if (request.signal.aborted) throw error;
    return { error: error.message };
  }
}

export function monthMessage(roster) {
  if (typeof roster?.sheetConnected !== "boolean" || typeof roster.monthAvailable !== "boolean" ||
      !Array.isArray(roster.days)) throw new Error("당직표 응답을 확인할 수 없습니다.");
  if (!roster.sheetConnected) return "당직표 시트가 연결되지 않았습니다.";
  if (!roster.monthAvailable) return "해당 월의 당직표 탭이 없습니다.";
  if (!roster.days.some((day) => day.slots.length)) return "해당 월에 등록된 당직이 없습니다.";
  return "";
}

export async function connectSheet(sheet) {
  const result = await apiClient("/api/admin/duty/source", {
    method: "PUT", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ sheet: sheet.trim() }),
  });
  if (result?.sheetConnected !== true) throw new Error("당직표 연결 결과를 확인할 수 없습니다.");
}
