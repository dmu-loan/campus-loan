import { useRef, useState } from "react";
import { Dialog } from "../../../components/Dialog";
import { saveStaff } from "./staffApi";

const titles = { create: "임원 등록", edit: "연락처 수정", account: "계정 관리", deactivate: "임원 비활성화" };

export function StaffEditor({ mode, staff, close, saved }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const pending = useRef(false);
  async function submit(event) {
    event.preventDefault();
    if (pending.current) return;
    pending.current = true;
    setBusy(true);
    setError("");
    try {
      await saveStaff(mode, staff, event.currentTarget);
      saved();
    } catch (cause) {
      setError(cause.message);
    } finally {
      pending.current = false;
      setBusy(false);
    }
  }
  return <Dialog onClose={() => { if (!pending.current) close(); }}>
    <h2>{titles[mode]}</h2>
    <form onSubmit={submit}>
      <fieldset disabled={busy}>
        {mode === "deactivate" ? <p>{staff.name} 임원을 비활성화할까요? 연결된 계정도 해제됩니다.</p>
          : mode === "account" ? <>
            <label>아이디<input name="username" required pattern="[a-z0-9]{4,20}" title="영문 소문자·숫자 4~20자" defaultValue={staff.username || ""} autoComplete="off" /></label>
            <label>권한<select name="role" defaultValue={staff.role || "ADMIN"}><option value="ADMIN">관리자</option><option value="MASTER">최고 관리자</option></select></label>
            <label>{staff.username ? "새 비밀번호 (유지하려면 비워 두세요)" : "비밀번호"}
              <input name="password" type="password" autoComplete="new-password" required={!staff.username} minLength={8} />
            </label>
          </> : <>
            <label>이름<input name="name" required maxLength={20} defaultValue={staff?.name || ""} /></label>
            <label>직급<input name="position" maxLength={30} defaultValue={staff?.position || ""} /></label>
            <label>전화번호<input name="phone" type="tel" required defaultValue={staff?.phone || ""} /></label>
          </>}
        {error && <p role="alert">{error}</p>}
        <button type="submit" className="primary">{busy ? "처리 중…" : mode === "deactivate" ? "비활성화" : "저장"}</button>
      </fieldset>
    </form>
  </Dialog>;
}
