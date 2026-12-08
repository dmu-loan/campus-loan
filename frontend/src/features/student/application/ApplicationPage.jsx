import { applicationUnavailable } from "./itemAvailability";
import { Fragment, useEffect, useRef, useState } from "react";
import {
  Link,
  useLocation,
  useNavigate,
  useOutletContext,
} from "react-router-dom";
import { readProfile } from "./readProfile";
import { GuidelinesStep } from "./GuidelinesStep";
import { ApplicantFormStep } from "./ApplicantFormStep";
import { ReviewStep } from "./ReviewStep";
import { validateApplication } from "./validation";
import { submitApplication } from "./submitApplication";
export function ApplicationPage() {
  const { home, notify } = useOutletContext();
  const navigate = useNavigate();
  const { state } = useLocation();
  const [profile] = useState(readProfile);
  const [pickupNote, setPickupNote] = useState("");
  const saved = Boolean(profile);
  const token = useRef(null);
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
  const image = (name) => (
    <img alt="" src={"/img/apply/" + step + "-" + name + ".svg"} />
  );
  const move = (n) => {
    setStep(n);
    window.scrollTo(0, 0);
  };
  function change(e) {
    const { name, value } = e.target;
    token.current = null;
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
    const result = validateApplication(
      { ...form, itemId: String(form.item ?? "") },
      home.items.map((i) => ({ ...i, id: String(i.id) })),
    );
    if (Object.keys(result.errors).length) {
      notify(Object.values(result.errors)[0]);
      move(2);
      return;
    }
    const unavailable = applicationUnavailable(item, home);
    if (unavailable && !token.current) {
      notify(unavailable);
      move(2);
      return;
    }
    if (step === 2) {
      move(3);
      return;
    }
    if (submitting.current || !form.consent) return;
    submitting.current = true;
    setBusy(true);
    setError("");
    try {
      token.current ??= crypto.randomUUID();
      await submitApplication({
        ...result.data,
        faculty: form.faculty,
        itemId: Number(result.data.itemId),
        consent: true,
        requestToken: token.current,
      });
    } catch (err) {
      setError(err.message);
      return;
    } finally {
      submitting.current = false;
      setBusy(false);
    }
    try {
      if (remember) {
        const { faculty, department, name, phone, studentNo } = form;
        localStorage.setItem(
          "loan.profile",
          JSON.stringify({ faculty, department, name, phone, studentNo }),
        );
      } else localStorage.removeItem("loan.profile");
    } catch {
      notify("이 기기에 신청 정보를 저장할 수 없습니다.");
    }
    setPickupNote(item.pickupNote || "");
    setForm({});
    move(4);
  }
  function clearProfile() {
    try {
      localStorage.removeItem("loan.profile");
    } catch {
      notify("저장 정보를 삭제하지 못했습니다.");
      return;
    }
    token.current = null;
    setRemember(false);
    setForm({ item: form.item, consent: false });
  }
  if (!home.open && step !== 4 && !token.current)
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
        <h1 ref={stepTarget} tabIndex={-1}>대여 신청이 접수됐어요</h1>
        <p>운영 시간에 3호관 1층 112호 총학생회실을 방문해 주세요. 담당자가 신청 내역을 확인한 뒤 물품을 드립니다.</p>
        <p>신청 안내에서 확인한 보증금과 실물 신분증을 준비해 주세요.</p>
        {pickupNote && <p>{pickupNote}</p>}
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
          disabled={busy}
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
        {step === 2 && (
          <ApplicantFormStep
            home={home}
            form={form}
            change={change}
            remember={remember}
            setRemember={setRemember}
            onClear={clearProfile}
            advance={advance}
            arrow={arrow}
          />
        )}
        {step === 3 && item && (
          <ReviewStep
            busy={busy}
            error={error}
            item={item}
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
