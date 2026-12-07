import { useState } from "react";
import { Rows } from "../components/Rows";
import { formatDate } from "../../../utils/formatDate";

export function ApprovalFields({ application }) {
  const [deposit, setDeposit] = useState(false);
  const [card, setCard] = useState(false);
  return (
    <>
      <Rows
        rows={[
          ["학생", application.name + " · " + application.studentNo],
          ["소속", application.faculty + " / " + application.department],
          ["연락처", application.phone],
          ["신청 물품", application.itemTitle],
          ["반납 기한", formatDate(application.dueAt)],
        ]}
      />
      {application.pickupNote && <p>{application.pickupNote}</p>}
      <fieldset>
        <legend>배정할 고유번호</legend>
        {application.availableUnits.map((unit) => (
          <label className="check" key={unit.id}>
            <input type="checkbox" name="unitId" value={unit.id} />
            {unit.code}
          </label>
        ))}
        {!application.availableUnits.length && (
          <p>현재 배정 가능한 고유번호가 없습니다.</p>
        )}
      </fieldset>
      <label>
        담당 임원
        <select name="staffId" required defaultValue="">
          <option value="">선택해 주세요</option>
          {application.staffOptions.map((s) => (
            <option value={s.id} key={s.id}>
              {s.name}
            </option>
          ))}
        </select>
      </label>
      <label className="check">
        <input
          type="checkbox"
          name="depositReceived"
          checked={deposit}
          onChange={(e) => setDeposit(e.target.checked)}
        />
        보증금 수령
      </label>
      <label className="check">
        <input
          type="checkbox"
          name="cardReceived"
          checked={card}
          onChange={(e) => setCard(e.target.checked)}
        />
        학생증 수령
      </label>
      {(!deposit || !card) && (
        <label>
          미수령 사유
          <input name="exceptionReason" required maxLength={180} />
        </label>
      )}
      <label>
        대여 비고
        <textarea name="memo" maxLength={500} />
      </label>
      <button
        className="primary"
        disabled={
          application.status !== "PENDING" ||
          !application.availableUnits.length ||
          !application.staffOptions.length
        }
      >
        승인하기
      </button>
    </>
  );
}
