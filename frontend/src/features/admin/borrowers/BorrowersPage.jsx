import { Form, useLoaderData, useRevalidator, useRouteError, useSearchParams } from "react-router-dom";
import { Dialog } from "../../../components/Dialog";
import { BorrowerDetail } from "./BorrowerDetail";
import { Record } from "../components/Record";
export { loadBorrowers, changeBorrower } from "./borrowers";

export function LoadError() {
  const error = useRouteError();
  const { revalidate } = useRevalidator();
  return <section className="panel"><p role="alert">{error.message || "학생 목록을 불러오지 못했습니다."}</p><button onClick={revalidate}>다시 조회</button></section>;
}

export function BorrowersPage() {
  const { students, detail } = useLoaderData();
  const [params, setParams] = useSearchParams();
  const { revalidate } = useRevalidator();
  function select(studentNo) {
    const next = new URLSearchParams(params);
    if (studentNo) next.set("student", studentNo);
    else next.delete("student");
    setParams(next, { replace: true });
  }
  return (
    <>
      <Form method="get" className="inline" key={[params.get("q"), params.get("suspended")].join(":")}>
        <label>이름·학번 검색<input type="search" name="q" defaultValue={params.get("q") || ""} /></label>
        <label><input type="checkbox" name="suspended" value="true" defaultChecked={params.get("suspended") === "true"} />이용 제한 학생만</label>
        <button>조회</button>
      </Form>
      {students.map((student) => (
        <Record key={student.studentNo} title={student.name + " · " + student.studentNo}
          info={"누적 지각 " + student.lateCount + "회 · " + (student.suspended ? "이용 제한" : "신청 가능")}>
          <button onClick={() => select(student.studentNo)}>상세 보기</button>
        </Record>
      ))}
      {!students.length && <p className="empty">조건에 맞는 학생이 없습니다.</p>}
      {detail?.student && <BorrowerDetail key={detail.student.studentNo} student={detail.student} onClose={() => select(null)} />}
      {detail?.error && <Dialog onClose={() => select(null)}><p role="alert">{detail.error}</p><button onClick={revalidate}>상세 다시 조회</button></Dialog>}
    </>
  );
}
