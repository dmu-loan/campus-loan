import { apiClient } from "../../../lib/apiClient.js";

const base = "/api/admin/";

export async function loadSettings({ request }) {
  const params = new URL(request.url).searchParams;
  const year = params.get("year") || new Intl.DateTimeFormat("en", { year: "numeric", timeZone: "Asia/Seoul" }).format(new Date());
  const includePast = params.get("includePast") === "true";
  const options = { signal: request.signal };
  const [policy, closures, holidays] = await Promise.all([
    apiClient(base + "policy", options),
    apiClient(base + "closures?includePast=" + includePast, options),
    apiClient(base + "holidays?year=" + encodeURIComponent(year), options)
      .then((rows) => ({ rows }), (error) => ({ error: error.message })),
  ]);
  return { policy, closures, holidays, year, includePast };
}

export function policyFields(form) {
  const weekdays = form.getAll("weekday").map(Number);
  const opens = form.get("opens");
  const closes = form.get("closes");
  const applyCutoff = form.get("applyCutoff");
  if (!weekdays.length) throw new Error("운영 요일을 하나 이상 선택해 주세요.");
  if (!opens || !closes || !applyCutoff || opens >= closes || applyCutoff < opens || applyCutoff > closes)
    throw new Error("운영 시작·종료 시각과 그 사이의 신청 마감 시각을 확인해 주세요.");
  return { weekdays, opens, closes, applyCutoff, useHolidays: form.has("useHolidays") };
}

export function closureFields(form) {
  const startsOn = form.get("startsOn");
  const endsOn = form.get("endsOn");
  const reason = form.get("reason")?.trim();
  if (!startsOn || !endsOn || endsOn < startsOn) throw new Error("종료일은 시작일과 같거나 뒤여야 합니다.");
  if (!reason || reason.length > 100) throw new Error("중단 사유를 1~100자로 입력해 주세요.");
  return { startsOn, endsOn, reason };
}

export async function changeSettings({ request }) {
  const form = await request.formData();
  const intent = form.get("intent");
  try {
    if (intent === "remove") {
      await apiClient(base + "closures/" + encodeURIComponent(form.get("id")), { method: "DELETE" });
    } else if (intent === "policy" || intent === "closure") {
      const policy = intent === "policy";
      await apiClient(base + (policy ? "policy" : "closures"), {
        method: policy ? "PUT" : "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify(policy ? policyFields(form) : closureFields(form)),
      });
    } else throw new Error("알 수 없는 운영 설정 요청입니다.");
    return { message: "변경 사항을 저장했습니다." };
  } catch (error) {
    return { error: error.message };
  }
}
