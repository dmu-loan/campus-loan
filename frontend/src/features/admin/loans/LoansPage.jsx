import { useState } from "react";
import { useSearchParams, useLoaderData, useRevalidator, useRouteError } from "react-router-dom";
import { Record } from "../components/Record";
import { LoadErrorPanel } from "../components/LoadErrorPanel";
import { SearchBox } from "../components/SearchBox";
import { formatDate } from "../../../utils/formatDate";
import { ProcessingDialog } from "./ProcessingDialog";
import { statusLabels } from "./processing";

export function ProcessingError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return (
    <LoadErrorPanel className="panel" title="대여 정보를 불러오지 못했어요"
      message={error?.message || "대여 정보를 불러오지 못했어요"} busy={state === "loading"} onRetry={revalidate} />
  );
}

export function LoansPage() {
  const { applications, loans } = useLoaderData();
  const { revalidate, state } = useRevalidator();
  const [query, setQuery] = useState("");
  const [filter, setFilter] = useState("");
  const [lateOnly, setLateOnly] = useState(false);
  const [dates, setDates] = useSearchParams();
  const [selection, setSelection] = useState(null);
  const [notice, setNotice] = useState("");
  const matches = (values) =>
    values.some((value) => String(value ?? "").includes(query.trim()));
  const pending = applications.filter((a) =>
    matches([a.name, a.studentNo, a.itemTitle]),
  );
  const records = loans.filter(
    (l) =>
      (!filter || l.status === filter) && (!lateOnly || l.late) &&
      matches([
        l.name,
        l.studentNo,
        l.phone,
        l.itemTitle,
        l.staff?.name,
        ...l.units.map((u) => u.code),
      ]),
  );
  return (
    <>
      <SearchBox query={query} setQuery={setQuery} />
      <p role="status">{notice}</p>
      <h2>승인 대기</h2>
      {pending.map((a) => (
        <Record
          key={a.id}
          title={a.itemTitle + " · " + a.name}
          info={a.studentNo + " · " + formatDate(a.createdAt)}
        >
          <button
            disabled={state === "loading"}
            onClick={() => setSelection({ resource: "applications", id: a.id })}
          >
            신청 상세·승인
          </button>
        </Record>
      ))}
      {!pending.length && <p className="empty">표시할 대기 신청이 없습니다.</p>}
      <h2>대여 기록</h2>
      <form key={dates.toString()} onSubmit={(event) => {
        event.preventDefault();
        const fields = new FormData(event.currentTarget);
        const from = fields.get("from");
        const to = fields.get("to");
        if (from && to && from > to) {
          setNotice("종료일은 시작일 이후로 선택하세요.");
          return;
        }
        setNotice("");
        const next = new URLSearchParams();
        if (from) next.set("from", from);
        if (to) next.set("to", to);
        setDates(next);
      }}>
        <label>승인 시작일<input type="date" name="from" defaultValue={dates.get("from") || ""} /></label>
        <label>승인 종료일<input type="date" name="to" defaultValue={dates.get("to") || ""} /></label>
        <button>기간 적용</button>
      </form>
      <label><input type="checkbox" checked={lateOnly} onChange={e => setLateOnly(e.target.checked)} /> 지각만 보기</label>
      <fieldset className="status-filter">
        <legend>처리 상태</legend>
        <div>
          {Object.entries({ "": "전체", ...statusLabels }).map(
            ([key, label]) => (
              <label key={key}>
                <input
                  type="radio"
                  checked={filter === key}
                  name="status"
                  onChange={() => setFilter(key)}
                />
                <span>{label}</span>
              </label>
            ),
          )}
        </div>
      </fieldset>
      {records.map((l) => (
        <Record
          key={l.id}
          title={l.itemTitle + " · " + l.name}
          info={
            statusLabels[l.status] +
            " · " +
            l.units.map((u) => u.code).join(", ") +
            " · 반납 기한 " +
            formatDate(l.dueAt)
          }
        >
          <button
            disabled={state === "loading"}
            onClick={() => setSelection({ resource: "loans", id: l.id })}
          >
            상세 보기
          </button>
        </Record>
      ))}
      {!records.length && <p className="empty">표시할 대여 기록이 없습니다.</p>}
      {selection && (
        <ProcessingDialog
          {...selection}
          onClose={() => setSelection(null)}
          onCorrected={() => { setNotice("지각 여부를 정정했습니다."); revalidate(); }}
          onSaved={(message) => {
            setSelection(null);
            setNotice(message);
            revalidate();
          }}
        />
      )}
    </>
  );
}
