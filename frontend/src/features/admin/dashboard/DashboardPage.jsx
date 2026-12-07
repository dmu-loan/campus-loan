import { Link, useLoaderData, useOutletContext, useRevalidator, useRouteError } from "react-router-dom";
import { Pair } from "../../../components/Pair";
import { formatDate } from "../../../utils/formatDate";
import { Record } from "../components/Record";
import { pages, adminPath } from "../navigation";
export { loadDashboard } from "./loadDashboard";

export function DashboardError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return <section>
    <p role="alert">{error?.message || "대시보드를 조회할 수 없어요."}</p>
    <button disabled={state === "loading"} onClick={revalidate}>다시 조회</button>
  </section>;
}

export function DashboardPage() {
  const { dashboard, recent } = useLoaderData();
  const { setDetail } = useOutletContext();
  const { revalidate, state } = useRevalidator();
  const { week, now } = dashboard;
  const today = week.daily.find(({ date }) => date === now.slice(0, 10));
  const most = week.items[0];
  return (
    <>
      <small>{formatDate(now)} 기준</small>
      <div className="metrics">
        {[
          ["오늘 신청", dashboard.todayApplications], ["신청 대기", dashboard.pendingApplications],
          ["반환 대기", dashboard.awaitingSettlement], ["현재 대여 중", dashboard.rentedLoans],
          ["오늘 승인", today?.count ?? "—"], ["기한 경과", dashboard.overdueLoans],
        ].map(([label, count]) => <div className="card metric" key={label}>
          <small>{label}</small><strong>{count}</strong>
        </div>)}
      </div>
      <h2>최근 대기 신청</h2>
      {recent === null ? <section>
        <p role="alert">대기 신청을 조회할 수 없어요.</p>
        <button onClick={revalidate} disabled={state === "loading"}>다시 조회</button>
      </section> : recent.length === 0 ? <p className="empty">대기 중인 신청이 없습니다.</p> :
        recent.map((row) => <Record key={row.id} title={row.itemTitle + " · " + row.name}
          info={row.studentNo + " · " + formatDate(row.createdAt)}>
          <button onClick={() => setDetail({title: "신청 상세", rows: [
            ["물품", row.itemTitle], ["신청자", row.name], ["학번", row.studentNo],
            ["소속", [row.faculty, row.department].filter(Boolean).join(" / ")],
            ["전화번호", row.phone], ["신청 시각", formatDate(row.createdAt)],
          ]})}>신청 상세</button>
        </Record>)}
      <section className="panel week-report">
        <h2>최근 7일 대여 현황</h2>
        <Pair label="최다 대여 물품" value={most?.count ? most.title + " · " + most.count + "건" : "대여 기록 없음"} />
        <div className="week">
          {week.daily.map(({date, count}) => <div key={date}><strong>{count}</strong><small>{date.slice(5)}</small></div>)}
        </div>
        <details>
          <summary>물품별 승인 건수</summary>
          {week.items.map(({itemId, title, count}) => <Pair key={itemId} label={title} value={count + "건"} />)}
        </details>
      </section>
      <h2>업무 바로가기</h2>
      <div className="chips">{["requests", "loans", "stock", "stats"].map((key) =>
        <Link key={key} className="btn" to={adminPath(key)}>{pages[key]}</Link>)}</div>
    </>
  );
}
