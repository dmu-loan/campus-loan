import { useRef, useState } from "react";
import { useLoaderData, useRevalidator, useSearchParams } from "react-router-dom";
import { Record } from "../components/Record";
import { LoadErrorPanel } from "../components/LoadErrorPanel";
import { connectSheet } from "./dutyApi";
export { loadMonth } from "./dutyApi";

export function DutyPage() {
  const { roster, message, error } = useLoaderData();
  const [params, setParams] = useSearchParams();
  const { revalidate, state } = useRevalidator();
  const [sheet, setSheet] = useState("");
  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState("");
  const pending = useRef(false);
  async function submit(event) {
    event.preventDefault();
    if (!sheet.trim() || pending.current) return;
    pending.current = true;
    setSaving(true);
    setFeedback("");
    try {
      await connectSheet(sheet);
      setSheet("");
      setFeedback("당직표 시트를 연결했습니다.");
      revalidate();
    } catch (cause) {
      setFeedback(cause.message);
    } finally {
      pending.current = false;
      setSaving(false);
    }
  }
  return <>
    <section className="panel"><h2>당직표 시트 연결</h2>
      <form onSubmit={submit}>
        <label>Google Sheets 공유 주소 또는 문서 ID<input required value={sheet} onChange={(e) => setSheet(e.target.value)} /></label>
        <button className="primary" disabled={saving || !sheet.trim()}>연결</button>
        {feedback && <p role="status">{feedback}</p>}
      </form>
    </section>
    <section className="panel"><h2>월별 당직표</h2>
      <label>조회 월<input type="month" value={params.get("month") || roster?.month || ""}
        onChange={(e) => setParams(e.target.value ? { month: e.target.value } : {})} /></label>
      {error ? <LoadErrorPanel message={error} busy={state === "loading" || saving} onRetry={revalidate} /> :
        message ? <p>{message}</p> : roster.days.map((day) =>
          <Record key={day.date} title={day.date} info={day.slots.map((slot) => slot.label + " · " + slot.name +
            (slot.staffId == null ? " (미등록 임원)" : "")).join(" / ") || "등록된 당직 없음"} />
        )}
    </section>
  </>;
}
