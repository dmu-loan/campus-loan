import { useFetcher } from "react-router-dom";
import { Dialog } from "../../../components/Dialog";
import { formatDate } from "../../../utils/formatDate";
import { Record } from "../components/Record";

const actions = { SUSPEND: "이용 제한", RELEASE: "제한 해제", LATE_FIX: "지각 정정", LATE_COUNT: "누적 지각 변경" };

export function BorrowerDetail({ student, onClose }) {
  const fetcher = useFetcher();
  const busy = fetcher.state !== "idle";
  const Form = fetcher.Form;
  return (
    <Dialog onClose={() => { if (!busy) onClose(); }}>
      <h2>{student.name} · {student.studentNo}</h2>
      <p>누적 지각 {student.lateCount}회 · {student.suspended ? "이용 제한" : "신청 가능"}</p>
      <h3>대여 이력</h3>
      {student.loans.map((loan) => (
        <Record key={loan.id} title={loan.itemTitle + " · " + loan.unitCodes.join(", ")}
          info={`대여 ${formatDate(loan.issuedAt)} · 기한 ${formatDate(loan.dueAt)} · ${loan.returnedAt ? "반납 " + formatDate(loan.returnedAt) : "대여 중"}${loan.late ? " · 지각" : ""}`} />
      ))}
      {!student.loans.length && <p>대여 기록이 없습니다.</p>}
      <h3>이용 제한 이력</h3>
      {student.suspensionHistory.map((entry, index) => (
        <Record key={entry.happenedAt + ":" + index} title={actions[entry.action] || entry.action}
          info={[formatDate(entry.happenedAt), entry.actor || "자동 처리", entry.reason].join(" · ")} />
      ))}
      {!student.suspensionHistory.length && <p>제한 기록이 없습니다.</p>}
      <fieldset disabled={busy}>
        <Form method="post" key={String(student.suspended)}>
          <input type="hidden" name="studentNo" value={student.studentNo} />
          <input type="hidden" name="suspended" value={String(!student.suspended)} />
          <label>{student.suspended ? "해제" : "제한"} 사유<input name="reason" maxLength={180} required /></label>
          <button name="intent" value="suspension">{student.suspended ? "제한 해제" : "이용 제한"}</button>
        </Form>
        <Form method="post" key={"late-" + student.lateCount}>
          <input type="hidden" name="studentNo" value={student.studentNo} />
          <label>누적 지각 횟수<input type="number" name="lateCount" min="0" max="999" required defaultValue={student.lateCount} /></label>
          <label>정정 사유<input name="reason" maxLength={180} required /></label>
          <button name="intent" value="late-count">횟수 정정</button>
        </Form>
      </fieldset>
      {fetcher.data?.error && <p role="alert">{fetcher.data.error}</p>}
      {fetcher.data?.message && <p role="status">{fetcher.data.message}</p>}
    </Dialog>
  );
}
