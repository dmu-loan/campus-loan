import { dueDayLabel } from "./dueDayLabel";

export function ReviewStep({
  item,
  form,
  image,
  arrow,
  onConsentChange,
  busy,
  retrying,
  error,
  onEdit,
  advance,
}) {
  const due = item.dueAt?.slice(11, 16).split(":").map(Number);
  return (
    <>
      <h2>반납 기한을 확인해 주세요.</h2>
      <p className="hint">
        지정된 기한까지 반납해 주세요. 기한을 넘기면 지각으로 기록됩니다.
      </p>
      <section className="due-card">
        {image("Group")}
        <div>
          <b>반납 기한</b>
          <strong>
            {due ? `${dueDayLabel(item.dueAt)} ${due[0]}시${due[1] ? ` ${due[1]}분` : ""}까지` : "반납 기한 확인 필요"}
          </strong>
          <small>{due ? `${item.dueAt.replace("T", " ")}까지 반납 예정입니다.` : "수령 전 총학생회실에서 반납 일시를 확인해 주세요."}</small>
        </div>
      </section>
      <section className="confirm-card">
        <div className="confirm-title">
          <b>신청 정보 확인</b>
          <button type="button" disabled={busy || retrying} onClick={onEdit}>
            수정하기 {image("PhBracketsAngle")}
          </button>
        </div>
        {[
          ["학부", form.faculty],
          ["학과", form.department],
          ["학번", form.studentNo],
          ["전화번호", form.phone],
          ["이름", form.name],
          ["신청 물품", item.title],
        ].map(([k, v]) => (
          <div className="pair" key={k}>
            <span>{k}</span>
            <strong>{v}</strong>
          </div>
        ))}
      </section>
      <form id="consent-form" onSubmit={advance}>
        <div className="consent-note">
          <strong>개인정보 수집·이용</strong>
          <p>
            총학생회는 대여 신청, 본인 확인, 반납 안내와 대여 이력 관리를 위해
            학부·학과·학번·이름·전화번호를 수집합니다. 동의를 거부하면 온라인
            신청이 제한됩니다.
          </p>
          <label className="check">
            <input
              type="checkbox"
              name="consent"
              disabled={busy || retrying}
              required
              checked={form.consent}
              onChange={(e) => onConsentChange(e.target.checked)}
            />
            개인정보 수집·이용에 동의합니다 (필수)
          </label>
        </div>
        {error && <p role="alert">{error}</p>}
        {retrying && !busy && (
          <p>중복 신청을 방지하기 위해 접수 결과를 확인할 때까지 신청 정보는 변경할 수 없어요.</p>
        )}
        <p>
          같은 학번으로 대기 중인 신청이나 미반납 물품이 있으면 새로 신청할 수
          없어요.
        </p>
        <button disabled={busy} className="primary advance">
          {busy ? "접수 중…" : retrying ? "같은 신청서로 다시 시도" : "신청하기"}
          {arrow}
        </button>
      </form>
    </>
  );
}
