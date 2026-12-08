import { Form, useFetcher, useLoaderData, useRevalidator, useRouteError } from "react-router-dom";
import { Record } from "../components/Record";
import { HOLIDAY_YEAR_MIN, HOLIDAY_YEAR_MAX } from "./policy";

function Result({ fetcher }) {
  return (
    <>
      {fetcher.data?.error && <p role="alert">{fetcher.data.error}</p>}
      {fetcher.data?.message && <p role="status">{fetcher.data.message}</p>}
    </>
  );
}

export function SettingsError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return (
    <section className="panel">
      <h2>운영 설정을 불러오지 못했어요</h2>
      <p role="alert">{error.message}</p>
      <button disabled={state === "loading"} onClick={() => revalidate()}>
        다시 조회
      </button>
    </section>
  );
}

export function SettingsPage() {
  const { policy, closures, holidays, year, includePast } = useLoaderData();
  const policySave = useFetcher();
  const closureSave = useFetcher();
  const closureRemove = useFetcher();
  const { revalidate, state } = useRevalidator();
  const busy = [policySave, closureSave, closureRemove].some((f) => f.state !== "idle");
  return (
    <>
      <section className="panel">
        <h2>정기 운영</h2>
        <policySave.Form method="post" key={JSON.stringify(policy)}>
          <input type="hidden" name="intent" value="policy" />
          <fieldset disabled={busy}>
            <legend>운영 요일</legend>
            <div className="inline">
              {[..."월화수목금토일"].map((day, i) => (
                <label key={day}>
                  <input type="checkbox" name="weekday" value={i + 1} defaultChecked={policy.weekdays.includes(i + 1)} />
                  {day}
                </label>
              ))}
            </div>
            <div className="formgrid">
              <label>
                운영 시작
                <input type="time" name="opens" step="1" defaultValue={policy.opens} required />
              </label>
              <label>
                운영 종료
                <input type="time" name="closes" step="1" defaultValue={policy.closes} required />
              </label>
              <label>
                신청 마감
                <input type="time" name="applyCutoff" step="1" defaultValue={policy.applyCutoff} required />
              </label>
              <label>
                <input type="checkbox" name="useHolidays" defaultChecked={policy.useHolidays} />
                공휴일 자동 휴무
              </label>
            </div>
            <p>변경 전 승인된 대여의 반납 기한은 유지됩니다.</p>
            <button>운영 정책 저장</button>
          </fieldset>
        </policySave.Form>
        <Result fetcher={policySave} />
      </section>
      <section className="panel">
        <h2>대여 중단 기간</h2>
        <closureSave.Form method="post" key={closures.map((c) => c.id).join(",")}>
          <input type="hidden" name="intent" value="closure" />
          <fieldset disabled={busy}>
            <div className="formgrid">
              <label>시작일<input type="date" name="startsOn" required /></label>
              <label>종료일<input type="date" name="endsOn" required /></label>
              <label>사유<input name="reason" maxLength={100} required /></label>
            </div>
            <button>중단 기간 추가</button>
          </fieldset>
        </closureSave.Form>
        <Result fetcher={closureSave} />
        <Form method="get" key={year + ":" + includePast}>
          <input type="hidden" name="year" value={year} />
          <label>
            <input type="checkbox" name="includePast" value="true" defaultChecked={includePast} />
            지난 중단 기간 포함
          </label>
          <button disabled={busy}>조회</button>
        </Form>
        {closures.map((c) => (
          <Record key={c.id} title={c.reason} info={c.startsOn + " ~ " + c.endsOn}>
            <closureRemove.Form method="post" onSubmit={(e) => {
              if (!window.confirm("이 대여 중단 기간을 삭제할까요?")) e.preventDefault();
            }}>
              <input type="hidden" name="intent" value="remove" />
              <input type="hidden" name="id" value={c.id} />
              <button disabled={busy}>삭제</button>
            </closureRemove.Form>
          </Record>
        ))}
        {!closures.length && <p className="empty">등록된 중단 기간이 없습니다.</p>}
        <Result fetcher={closureRemove} />
      </section>
      <section className="panel">
        <h2>공휴일</h2>
        <Form method="get" key={year + ":" + includePast}>
          {includePast && <input type="hidden" name="includePast" value="true" />}
          <label>조회 연도<input name="year" type="number" min={HOLIDAY_YEAR_MIN} max={HOLIDAY_YEAR_MAX} step="1" defaultValue={year} required /></label>
          <button disabled={busy}>조회</button>
        </Form>
        <p className="hint">공휴일 조회는 2000년부터 2100년까지 가능합니다.</p>
        <p>{policy.useHolidays ? "공휴일에 자동 휴무합니다." : "공휴일 자동 휴무를 사용하지 않습니다."}</p>
        {holidays.error ? (
          <>
            <p role="alert">{holidays.error}</p>
            <button disabled={state === "loading" || busy} onClick={() => revalidate()}>다시 조회</button>
          </>
        ) : (
          <>
            {holidays.rows.map((holiday) => (
              <Record key={holiday.date + holiday.name} title={holiday.name} info={holiday.date} />
            ))}
            {!holidays.rows.length && <p className="empty">등록된 공휴일 데이터가 없습니다. 아직 동기화되지 않았을 수 있습니다.</p>}
          </>
        )}
      </section>
    </>
  );
}
