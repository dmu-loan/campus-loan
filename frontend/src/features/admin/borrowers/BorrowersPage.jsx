import { useEffect, useState } from "react";
import { useFetcher, useLoaderData, useLocation, useNavigate, useRevalidator, useRouteError } from "react-router-dom";
import { Dialog } from "../../../components/Dialog";
import { BorrowerDetail } from "./BorrowerDetail";
import { Record } from "../components/Record";
import { LoadErrorPanel } from "../components/LoadErrorPanel";
export { loadBorrowers, changeBorrower } from "./borrowers";

export function LoadError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return <LoadErrorPanel className="panel" message={error?.message || "학생 목록을 불러오지 못했습니다."} busy={state === "loading"} onRetry={revalidate} />;
}

export function BorrowersPage() {
  const initial = useLoaderData();
  const list = useFetcher();
  const [selected, select] = useState(null);
  const navigate = useNavigate();
  const location = useLocation();
  // 이전 버전에서 공유된 조회 주소도 현재 방문 기록에서 정리한다.
  useEffect(() => {
    if (location.search) navigate(location.pathname, { replace: true });
  }, [location.pathname, location.search, navigate]);
  const students = list.data?.students ?? initial.students;
  function search(event) {
    event.preventDefault();
    select(null);
    const fields = new FormData(event.currentTarget);
    const params = new URLSearchParams({ q: fields.get("q") || "" });
    if (fields.has("suspended")) params.set("suspended", "true");
    list.load("/admin/people?" + params);
  }
  return (
    <>
      <form className="inline" onSubmit={search}>
        <label>이름·학번 검색<input type="search" name="q" /></label>
        <label><input type="checkbox" name="suspended" value="true" />이용 제한 학생만</label>
        <button disabled={list.state !== "idle"}>조회</button>
      </form>
      {students.map((student) => (
        <Record key={student.studentNo} title={student.name + " · " + student.studentNo}
          info={"누적 지각 " + student.lateCount + "회 · " + (student.suspended ? "이용 제한" : "신청 가능")}>
          <button onClick={() => select(student.studentNo)}>상세 보기</button>
        </Record>
      ))}
      {!students.length && <p className="empty">조건에 맞는 학생이 없습니다.</p>}
      {selected && <SelectedBorrower key={selected} studentNo={selected} onClose={() => select(null)} />}
    </>
  );
}

function SelectedBorrower({ studentNo, onClose }) {
  const { load, data } = useFetcher();
  const path = "/admin/people?student=" + encodeURIComponent(studentNo);
  useEffect(() => { load(path); }, [load, path]);
  if (data?.detail?.student) return <BorrowerDetail student={data.detail.student} onClose={onClose} />;
  return <Dialog onClose={onClose}>
    {data?.detail?.error
      ? <><p role="alert">{data.detail.error}</p><button onClick={() => load(path)}>상세 다시 조회</button></>
      : <p role="status">학생 정보를 불러오는 중입니다.</p>}
  </Dialog>;
}
