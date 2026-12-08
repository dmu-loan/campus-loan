import { applicationUnavailable } from "./itemAvailability";
import { applyFieldValidity, clearFieldValidity } from "./fieldValidity";

export function ApplicantFormStep({
  home,
  form,
  change,
  remember,
  setRemember,
  onClear,
  advance,
  arrow,
}) {
  function clearAndChange(event) {
    clearFieldValidity(event.currentTarget.form);
    change(event);
  }
  function clearSaved(event) {
    clearFieldValidity(event.currentTarget.form);
    onClear();
  }
  function select(name, label, options) {
    return (
      <label>
        {label}
        <select name={name} required value={form[name] || ""} onChange={clearAndChange}>
          <option value="">
            {label}
            {name === "item" ? "을" : "를"} 선택해 주세요.
          </option>
          {options.map(([id, title, reason]) => (
            <option key={id} value={id} disabled={Boolean(reason)}>
              {reason ? `${title} · ${reason}` : title}
            </option>
          ))}
        </select>
      </label>
    );
  }
  function field(name, label, props) {
    return (
      <label>
        {label}
        <input
          name={name}
          required
          value={form[name] || ""}
          onChange={clearAndChange}
          {...props}
        />
      </label>
    );
  }
  return (
    <>
      <h2>신청 정보를 입력해 주세요.</h2>
      <p className="hint">정확한 정보 입력은 원활한 대여에 도움이 됩니다.</p>
      <form id="requestForm" onSubmit={advance} onInvalid={(event) => applyFieldValidity(event.target)}>
        {select(
          "faculty",
          "학부",
          Object.keys(home.departments).map((n) => [n, n]),
        )}
        {select(
          "department",
          "학과",
          (home.departments[form.faculty] || []).map((n) => [n, n]),
        )}
        {field("studentNo", "학번", {
          type: "text",
          inputMode: "numeric",
          pattern: "[0-9]{8}",
          maxLength: 8,
          placeholder: "학번을 입력해 주세요.",
        })}
        {field("phone", "휴대전화 번호", {
          type: "tel",
          placeholder: "전화번호를 입력해 주세요.",
        })}
        {field("name", "이름", {
          type: "text",
          maxLength: 50,
          placeholder: "이름을 입력해 주세요.",
        })}
        {select(
          "item",
          "신청 물품",
          home.items.map((i) => [i.id, i.title, applicationUnavailable(i, home)]),
        )}
        <label className="check">
          <input
            type="checkbox"
            checked={remember}
            onChange={(e) => setRemember(e.target.checked)}
          />
          이 기기에 학부·학과 저장
        </label>
        <p className="hint">
          학번, 이름, 전화번호는 저장하지 않습니다. 공용 기기에서는 선택하지 마세요.
        </p>
        {remember && (
          <button type="button" onClick={clearSaved}>
            저장 정보 삭제
          </button>
        )}
        <button className="primary advance">다음으로{arrow}</button>
      </form>
    </>
  );
}
