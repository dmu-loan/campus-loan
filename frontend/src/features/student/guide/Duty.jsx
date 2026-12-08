import { useEffect, useState } from "react";
import { loadToday } from "./todayDuty";

export function Duty() {
  const [slots, setSlots] = useState(null);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    loadToday(controller.signal).then((result) => {
      if (!controller.signal.aborted) setSlots(result);
    }).catch((cause) => { if (!controller.signal.aborted) setError(cause.message); });
    return () => controller.abort();
  }, [attempt]);
  return <section className="callbox">
    <img src="/img/call.svg" alt="" />
    <div>
      <h3>오늘의 당직자에게 전화하기</h3>
      <p>총학생회실에 관계자가 없으면 연락해 주세요.</p>
      <div className="chips duty">
        {error ? <><span role="alert">{error}</span><button onClick={() => { setError(""); setAttempt(attempt + 1); }}>다시 조회</button></> :
          slots === null ? <small>당직자를 불러오는 중입니다.</small> :
          !slots.length ? <small>오늘 등록된 당직자가 없습니다.</small> :
          slots.map(({ label, phone, index }) => phone
            ? <a key={index} href={"tel:" + phone}>{label}에게 전화</a>
            : <small key={index}>{label} 연락처 미등록</small>)}
      </div>
    </div>
  </section>;
}
