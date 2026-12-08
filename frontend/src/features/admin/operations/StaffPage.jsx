import { useState } from "react";
import { useLoaderData, useOutletContext, useRevalidator, useRouteError, useSearchParams } from "react-router-dom";
import { Record } from "../components/Record";
import { LoadErrorPanel } from "../components/LoadErrorPanel";
import { StaffEditor } from "./StaffEditor";
export { loadStaff } from "./staffApi";

export function StaffError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return <LoadErrorPanel message={error?.message || "임원 정보를 불러오지 못했어요."} busy={state === "loading"} onRetry={revalidate} />;
}

export function StaffPage() {
  const staff = useLoaderData();
  const { account } = useOutletContext();
  const master = account.role === "MASTER";
  const [dialog, setDialog] = useState(null);
  const [params, setParams] = useSearchParams();
  const { revalidate } = useRevalidator();
  return <>
    <div className="sectiontitle">
      <label><input type="checkbox" checked={params.get("includeInactive") === "true"}
        onChange={(e) => setParams(e.target.checked ? { includeInactive: "true" } : {})} /> 비활성 임원 포함</label>
      {master && <button className="primary" onClick={() => setDialog({ mode: "create" })}>임원 등록</button>}
    </div>
    {staff.length === 0 && <p>등록된 임원이 없습니다.</p>}
    {staff.map((s) => <Record key={s.id} title={s.name + (s.active ? "" : " (비활성)")}
      info={[s.position, s.phone, s.username, s.role].filter(Boolean).join(" · ")}>
      {master && s.active && <div className="inline">
        <button onClick={() => setDialog({ mode: "edit", staff: s })}>연락처 수정</button>
        <button onClick={() => setDialog({ mode: "account", staff: s })}>계정 관리</button>
        <button onClick={() => setDialog({ mode: "deactivate", staff: s })}>비활성화</button>
      </div>}
    </Record>)}
    {dialog && <StaffEditor {...dialog} close={() => setDialog(null)} saved={() => { setDialog(null); revalidate(); }} />}
  </>;
}
