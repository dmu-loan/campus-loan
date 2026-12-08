import { applicationUnavailable } from "./itemAvailability";
import { Fragment, useEffect, useRef, useState } from "react";
import {
  Link,
  useLocation,
  useNavigate,
  useOutletContext,
} from "react-router-dom";
import { readProfile, saveProfile, removeProfile } from "./readProfile";
import { GuidelinesStep } from "./GuidelinesStep";
import { ApplicantFormStep } from "./ApplicantFormStep";
import { ReviewStep } from "./ReviewStep";
import { validateNewApplication, prepareApplicationAttempt, isUncertainApplicationError } from "./applicationAttempt";
import { submitApplication } from "./submitApplication";
export function ApplicationPage() {
  const { home, notify } = useOutletContext();
  const navigate = useNavigate();
  const { state } = useLocation();
  const [profile] = useState(readProfile);
  const [pickupNote, setPickupNote] = useState("");
  const [receiptStatus, setReceiptStatus] = useState("PENDING");
  const saved = Boolean(profile);
  const [attempt, setAttempt] = useState(null);
  const submitting = useRef(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [step, setStep] = useState(1);
  const stepTarget = useRef(null);
  const previousStep = useRef(step);
  useEffect(() => {
    if (previousStep.current !== step) {
      stepTarget.current?.focus({ preventScroll: true });
      previousStep.current = step;
    }
  }, [step]);
  const [form, setForm] = useState(() => ({
    ...profile,
    item: state?.itemId ?? "",
    consent: false,
  }));
  const [remember, setRemember] = useState(saved);
  const item = home.items.find((i) => String(i.id) === String(form.item));
  const unavailable = applicationUnavailable(item, home);
  const reviewItem = attempt?.item ?? item;
  const image = (name) => (
    <img alt="" src={"/img/apply/" + step + "-" + name + ".svg"} />
  );
  const move = (n) => {
    setStep(n);
    window.scrollTo(0, 0);
  };
  function change(e) {
    const { name, value } = e.target;
    if (attempt || submitting.current) return;
    setError("");
    setForm((old) => ({
      ...old,
      consent: false,
      ...(name === "faculty" ? { department: "" } : {}),
      [name]: value,
    }));
  }
  async function advance(e) {
    e.preventDefault();
    if (submitting.current) return;
    if (step === 2) {
      const result = validateNewApplication(form, item, home);
      if (result.error) {
        notify(result.error);
        return;
      }
      move(3);
      return;
    }
    if (!attempt && !form.consent) return;
    const prepared = prepareApplicationAttempt(form, item, home, attempt);
    if (prepared.error) {
      setError(prepared.error);
      return;
    }
    const currentAttempt = prepared.attempt;
    submitting.current = true;
    setAttempt(currentAttempt);
    setBusy(true);
    setError("");
    try {
      const receipt = await submitApplication(currentAttempt.payload);
      setReceiptStatus(receipt.status);
    } catch (err) {
      const uncertain = isUncertainApplicationError(err);
      if (!uncertain) setAttempt(null);
      setError(
        uncertain
          ? "접수 결과를 확인할 수 없어요. 같은 신청서로 다시 시도해 주세요."
          : err.message,
      );
      return;
    } finally {
      submitting.current = false;
      setBusy(false);
    }
    try {
      if (remember) saveProfile(form);
      else removeProfile();
    } catch {
      notify("이 기기에 신청 정보를 저장할 수 없습니다.");
    }
    setPickupNote(currentAttempt.item.pickupNote || "");
    setAttempt(null);
    setForm({});
    move(4);
  }
  function changeRemember(checked) {
    if (!checked) {
      try {
        removeProfile();
      } catch {
        notify("저장 정보를 삭제하지 못했습니다.");
      }
    }
    setRemember(checked);
  }
  function clearProfile() {
    try {
      removeProfile();
    } catch {
      notify("저장 정보를 삭제하지 못했습니다.");
      return;
    }
    setError("");
    setRemember(false);
    setForm({ item: form.item, consent: false });
  }
  if (!home.open && step === 1)
    return (
      <section className="panel">
        <h1>대여 신청이 마감됐어요</h1>
        <p>{home.closedReason || "지금은 대여를 신청할 수 없습니다."}</p>
        <Link to="/" className="btn primary wide">
          홈으로
        </Link>
      </section>
    );
  if (step === 4)
    return (
      <section className="panel receipt">
        <h1 ref={stepTarget} tabIndex={-1}>{receiptStatus === "CANCELED" ? "이미 취소된 신청이에요" : receiptStatus === "APPROVED" ? "이미 승인된 신청이에요" : "대여 신청이 접수됐어요"}</h1>
        {receiptStatus === "PENDING" ? (
          <>
            <p>운영 시간에 3호관 1층 112호 총학생회실을 방문해 주세요. 담당자가 신청 내역을 확인한 뒤 물품을 드립니다.</p>
            <p>신청 안내에서 확인한 보증금과 실물 신분증을 준비해 주세요.</p>
            {pickupNote && <p>{pickupNote}</p>}
          </>
        ) : (
          <p>같은 신청서가 이미 처리됐어요. 자세한 내용은 총학생회실에 문의해 주세요.</p>
        )}
        <Link to="/" className="btn primary wide">
          홈으로
        </Link>
      </section>
    );
  const arrow = image(
    step === 3 ? "DashiconsArrowRightAlt3" : "DashiconsArrowRightAlt2",
  );
  return (
    <>
      <div className="wizard-bar">
        <button
          disabled={busy || Boolean(attempt)}
          aria-label="이전"
          onClick={() => (step === 1 ? navigate("/") : move(step - 1))}
        >
          {image(
            step === 3 ? "DashiconsArrowRightAlt2" : "DashiconsArrowRightAlt3",
          )}
        </button>
        <h1>대여하기</h1>
      </div>
      <div
        className="progress-dots"
        role="group"
        ref={stepTarget}
        tabIndex={-1}
        aria-label={"총 3단계 중 " + step + "단계"}
      >
        {[1, 2, 3].map((n) => (
          <Fragment key={n}>
            {n > 1 && image("Line" + (step === 2 && n === 3 ? 2 : 1))}
            <span className={n <= step ? "done" : ""}>
              {image(
                "Ellipse" +
                  (step === 3
                    ? 3
                    : step === 2
                      ? n <= 2
                        ? 2
                        : 3
                      : n === 1
                        ? 1
                        : 2),
              )}
              <b>{n}</b>
            </span>
          </Fragment>
        ))}
      </div>
      <section className="wizard-body">
        {step === 1 && (
          <GuidelinesStep image={image} arrow={arrow} onNext={() => move(2)} />
        )}
        {step === 2 && !home.open && <p role="alert">{unavailable}</p>}
        {step === 2 && (
          <ApplicantFormStep
            home={home}
            form={form}
            change={change}
            remember={remember}
            setRemember={changeRemember}
            onClear={clearProfile}
            advance={advance}
            arrow={arrow}
          />
        )}
        {step === 3 && !attempt && unavailable && (
          <section className="panel">
            <h2>신청 물품을 다시 확인해 주세요.</h2>
            <p role="alert">{error || unavailable}</p>
            <button type="button" onClick={() => { setError(""); move(2); }}>
              신청 정보 수정하기
            </button>
          </section>
        )}
        {step === 3 && reviewItem && (attempt || !unavailable) && (
          <ReviewStep
            busy={busy}
            error={error}
            item={reviewItem}
            retrying={Boolean(attempt)}
            form={form}
            image={image}
            arrow={arrow}
            onConsentChange={(checked) =>
              setForm((old) => ({
                ...old,
                consent: checked,
              }))
            }
            onEdit={() => move(2)}
            advance={advance}
          />
        )}
      </section>
    </>
  );
}
