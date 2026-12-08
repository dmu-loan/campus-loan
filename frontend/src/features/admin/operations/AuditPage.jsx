import { useLoaderData, useRevalidator, useRouteError } from "react-router-dom";
import { Record } from "../components/Record";
import { LoadErrorPanel } from "../components/LoadErrorPanel";
import { formatDate as fmt } from "../../../utils/formatDate";

export function AuditError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return (
    <LoadErrorPanel className="panel" title="작업 이력을 불러오지 못했어요"
      message={error?.message || "작업 이력을 불러오지 못했어요"} busy={state === "loading"} onRetry={revalidate} />
  );
}

export function AuditPage() {
  const rows = useLoaderData();
  const { revalidate, state } = useRevalidator();
  return (
    <>
      <section className="panel">
        <h2>최근 작업 이력</h2>
        <p>최근 200건을 최신순으로 표시합니다.</p>
        <button disabled={state === "loading"} onClick={() => revalidate()}>
          다시 조회
        </button>
      </section>
      {rows.map((a) => (
        <Record
          key={a.id}
          title={a.detail}
          info={fmt(a.happenedAt) + " · " + (a.actor ?? "시스템")}
        />
      ))}
      {!rows.length && <p className="empty">작업 이력이 없습니다.</p>}
    </>
  );
}
