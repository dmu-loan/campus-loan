import { Rows } from "../components/Rows";
import { statusLabels } from "./processing";
import { formatDate } from "../../../utils/formatDate";

export function ReturnFields({ loan }) {
  const settling = loan.status === "AWAITING_SETTLEMENT";
  const depositDue = loan.depositReceived && !loan.depositReturned;
  const cardDue = loan.cardReceived && !loan.cardReturned;
  return (
    <>
      <Rows
        rows={[
          ["상태", statusLabels[loan.status]],
          ["물품", loan.itemTitle],
          ["고유번호", loan.units.map((u) => u.code).join(", ")],
          ["학생", loan.name + " · " + loan.studentNo],
          ["전화번호", loan.phone],
          ["담당 임원", loan.staff?.name || "—"],
          ["비고", loan.memo || "—"],
          ["승인 시각", formatDate(loan.issuedAt)],
          ["반납 기한", formatDate(loan.dueAt)],
          ["실제 반납", formatDate(loan.returnedAt) || "—"],
        ]}
      />
      {loan.status !== "COMPLETED" && (
        <>
          <fieldset>
            <legend>이번에 돌려준 항목</legend>
            {!depositDue && !cardDue && <p>반환할 보증금이나 학생증이 없습니다.</p>}
            {depositDue && (
              <label className="check">
                <input type="checkbox" name="depositReturned" />
                보증금 반환
              </label>
            )}
            {cardDue && (
              <label className="check">
                <input type="checkbox" name="cardReturned" />
                학생증 반환
              </label>
            )}
          </fieldset>
          <button className="primary">
            {settling ? "반환 내역 저장" : "물품 반납 처리"}
          </button>
        </>
      )}
    </>
  );
}
