import { apiClient } from "../../../lib/apiClient.js";

const base = "/api/admin";
export class LoanInputError extends Error {}

export const statusLabels = {
  RENTED: "대여 중",
  OVERDUE: "기한 경과",
  AWAITING_SETTLEMENT: "반환 대기",
  COMPLETED: "반환 완료",
};

export async function loadProcessing({ request }) {
  const options = { signal: request.signal };
  const query = new URLSearchParams();
  const route = new URL(request.url);
  for (const field of ["from", "to"]) {
    const value = route.searchParams.get(field);
    if (value) query.set(field, value);
  }
  const [applications, loans] = await Promise.all([
    apiClient(base + "/applications?status=PENDING", options),
    apiClient(base + "/loans" + (query.size ? "?" + query : ""), options),
  ]);
  if (!Array.isArray(applications) || !Array.isArray(loans))
    throw new Error("관리자 대여 목록 응답을 확인해 주세요.");
  return { applications, loans };
}

export async function readDetail(resource, id, signal) {
  const record = await apiClient(base + "/" + resource + "/" + id, { signal });
  if (record?.id !== id) throw new Error("상세 정보를 확인할 수 없습니다.");
  return record;
}

export function approveApplication(id, fields) {
  const unitIds = fields.getAll("unitId").map(Number);
  const staffId = Number(fields.get("staffId"));
  const depositReceived = fields.has("depositReceived");
  const cardReceived = fields.has("cardReceived");
  const exceptionReason =
    depositReceived && cardReceived
      ? null
      : String(fields.get("exceptionReason") || "").trim();
  if (!unitIds.length || !staffId)
    throw new LoanInputError("고유번호와 담당 임원을 선택하세요.");
  if (exceptionReason === "")
    throw new LoanInputError(
      "보증금 또는 학생증을 받지 않은 사유를 입력하세요.",
    );
  return post("/applications/" + id + "/approve", {
    unitIds,
    staffId,
    depositReceived,
    cardReceived,
    exceptionReason,
    memo: String(fields.get("memo") || "").trim() || null,
  });
}

export function returnLoan(loan, fields) {
  const settling = loan.status === "AWAITING_SETTLEMENT";
  const depositReturned =
    loan.depositReceived &&
    !loan.depositReturned &&
    fields.has("depositReturned");
  const cardReturned =
    loan.cardReceived && !loan.cardReturned && fields.has("cardReturned");
  if (settling && !depositReturned && !cardReturned)
    throw new LoanInputError("이번에 돌려준 항목을 선택하세요.");
  return post("/loans/" + loan.id + (settling ? "/settle" : "/return"), {
    depositReturned,
    cardReturned,
  });
}

export function correctLate(loan, fields) {
  const reason = String(fields.get("reason") || "").trim();
  if (!loan.returnedAt) throw new LoanInputError("반납한 대여만 정정할 수 있습니다.");
  if (!reason || reason.length > 180) throw new LoanInputError("정정 사유를 1~180자로 입력하세요.");
  return apiClient(base + "/loans/" + loan.id + "/late", {
    method: "PATCH",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ late: !loan.late, reason }),
  }).then((saved) => {
    if (saved?.id !== loan.id || saved.late !== !loan.late)
      throw new Error("정정 결과를 확인할 수 없습니다. 최신 정보를 다시 조회하세요.");
    return saved;
  });
}

async function post(path, body) {
  const result = await apiClient(base + path, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
  if (typeof result === "string")
    throw new Error("서버 응답을 확인한 뒤 최신 정보를 다시 조회해 주세요.");
  return result;
}
