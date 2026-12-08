import {
  Form, useLoaderData, useSearchParams, useNavigation, useRevalidator, useRouteError,
} from "react-router-dom";
import "chart.js/auto";
import { Chart as ReactChart } from "react-chartjs-2";
import { Pair } from "../../../components/Pair";
import { LoadErrorPanel } from "../components/LoadErrorPanel";
import { itemLabels } from "./loadStats";

function Chart({ title, values }) {
  const series = {
    labels: values.map(([key]) => key),
    datasets: [
      {
        label: title,
        data: values.map(([, count]) => count),
        borderColor: "#536986",
        backgroundColor: "#7088a9",
      },
    ],
  };
  const options = {
    animation: false,
    maintainAspectRatio: false,
    indexAxis: title === "물품별 대여 횟수" ? "y" : "x",
    scales: {
      x: { ticks: { maxRotation: 0, maxTicksLimit: 8 } },
      y: { ticks: { precision: 0 } },
    },
    plugins: { legend: { display: false } },
  };
  return (
    <section className="card">
      <h3>{title}</h3>
      <div className="plot-area">
        <ReactChart
          type={title === "대여 추이" ? "line" : "bar"}
          data={series}
          options={options}
          aria-label={title}
        />
      </div>
      <details>
        <summary>수치 보기</summary>
        {values.map(([key, count]) => (
          <Pair key={key} label={key} value={count + "건"} />
        ))}
      </details>
    </section>
  );
}
export function StatsError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return (
    <LoadErrorPanel className="panel" title="이용 통계를 불러오지 못했어요"
      message={error?.message || "이용 통계를 불러오지 못했어요"} busy={state === "loading"} onRetry={revalidate}>
      <a href="/admin/stats">검색 조건 초기화</a>
    </LoadErrorPanel>
  );
}

export function StatsPage() {
  const { data, options } = useLoaderData();
  const [params] = useSearchParams();
  const { state } = useNavigation();
  const names = itemLabels(options);
  const { summary } = data;
  const buckets = (rows) => rows.map(({ label, count }) => [label, count]);
  return (
    <>
      <section className="panel">
        <Form method="get" key={params.toString()}>
          <div className="formgrid">
            <label>
              시작일
              <input type="date" name="from" defaultValue={params.get("from") || ""} />
            </label>
            <label>
              종료일
              <input type="date" name="to" defaultValue={params.get("to") || ""} />
            </label>
            <label>
              물품
              <select name="itemId" defaultValue={params.get("itemId") || ""}>
                <option value="">전체</option>
                {options.map((item) => (
                  <option key={item.itemId} value={item.itemId}>
                    {names.get(item.itemId)}
                  </option>
                ))}
              </select>
            </label>
            <label>
              집계 단위
              <select name="period" defaultValue={params.get("period") || "day"}>
                {Object.entries({ day: "일별", week: "주별", month: "월별" }).map(
                  ([key, label]) => <option value={key} key={key}>{label}</option>,
                )}
              </select>
            </label>
          </div>
          <button disabled={state !== "idle"}>조회</button>
        </Form>
      </section>
      <div className="metrics">
        {[
          ["승인 건수", summary.approved],
          ["평균 이용 시간", summary.averageMinutes == null ? "–" : summary.averageMinutes + "분"],
          ["미반납", summary.unreturned],
          ["반환 대기", summary.awaitingSettlement],
        ].map(([key, value]) => (
          <div className="card metric" key={key}>
            <small>{key}</small>
            <strong>{value}</strong>
          </div>
        ))}
      </div>
      <Pair
        label="지각 건수 / 반납 대비 비율"
        value={summary.late + "건 / " + (summary.lateRate == null ? "–" : summary.lateRate.toFixed(1) + "%")}
      />
      <div className="charts">
        <Chart title="대여 추이" values={buckets(data.trend)} />
        <Chart title="물품별 대여 횟수" values={data.byItem.map(({ itemId, label, count }) => [names.get(itemId) ?? label, count])} />
        <Chart title="요일별 이용" values={buckets(data.byWeekday)} />
        <Chart title="시간대별 이용" values={buckets(data.byHour)} />
      </div>
    </>
  );
}
