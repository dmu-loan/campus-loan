import { apiClient } from "../../../lib/apiClient.js";

const base = "/api/admin/borrowers";

export function borrowerQuery(params) {
  const query = new URLSearchParams();
  const term = params.get("q")?.trim();
  if (term) query.set("q", term);
  if (params.get("suspended") === "true") query.set("suspended", "true");
  return query.toString();
}

export async function loadBorrowers({ request }) {
  const params = new URL(request.url).searchParams;
  const studentNo = params.get("student");
  const signal = request.signal;
  const [students, detail] = await Promise.all([
    apiClient(base + "?" + borrowerQuery(params), { signal }),
    studentNo ? apiClient(base + "/" + encodeURIComponent(studentNo), { signal })
      .then((student) => ({ student }), (error) => ({ error: error.message })) : null,
  ]);
  return { students, detail };
}

export function restrictionChange(form) {
  const reason = form.get("reason")?.trim();
  if (!reason || reason.length > 180) throw new Error("사유를 1~180자로 입력해 주세요.");
  if (form.get("intent") === "suspension")
    return { path: "suspension", body: { reason, suspended: form.get("suspended") === "true" } };
  if (form.get("intent") !== "late-count") throw new Error("알 수 없는 변경 요청입니다.");
  const value = form.get("lateCount");
  if (!/^\d{1,3}$/.test(value)) throw new Error("누적 지각 횟수는 0~999로 입력해 주세요.");
  return { path: "late-count", body: { reason, lateCount: Number(value) } };
}

export async function changeBorrower({ request }) {
  const form = await request.formData();
  try {
    const { path, body } = restrictionChange(form);
    await apiClient(base + "/" + encodeURIComponent(form.get("studentNo")) + "/" + path, {
      method: "PATCH", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body),
    });
    return { message: "변경 사항을 저장했습니다." };
  } catch (error) {
    return { error: error.message };
  }
}
