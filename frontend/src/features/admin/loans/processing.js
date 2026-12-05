import { apiClient } from "../../../lib/apiClient.js";

const base = "/api/admin";
export const statusLabels = {
  RENTED: "대여 중",
  OVERDUE: "기한 경과",
  AWAITING_SETTLEMENT: "반환 대기",
  COMPLETED: "반환 완료",
};

export async function loadProcessing({ request }) {
  const options = { signal: request.signal };
  const [applications, loans] = await Promise.all([
    apiClient(base + "/applications?status=PENDING", options),
    apiClient(base + "/loans", options),
  ]);
  return { applications, loans };
}

export function readDetail(resource, id, signal) {
  return apiClient(base + "/" + resource + "/" + id, { signal });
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
    throw new Error("고유번호와 담당 임원을 선택하세요.");
  if (exceptionReason === "")
    throw new Error("보증금 또는 학생증을 받지 않은 사유를 입력하세요.");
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
    throw new Error("이번에 돌려준 항목을 선택하세요.");
  return post("/loans/" + loan.id + (settling ? "/settle" : "/return"), {
    depositReturned,
    cardReturned,
  });
}

function post(path, body) {
  return apiClient(base + path, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
}
