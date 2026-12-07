import { useRef, useState } from "react";
import { Dialog } from "../../../components/Dialog";
import { apiClient } from "../../../lib/apiClient";
export function CancelRequest({ application, onClose, onSaved }) {
  const [reason, setReason] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const lock = useRef(false);
  async function submit(e) {
    e.preventDefault();
    if (lock.current || !reason.trim() || reason.trim().length > 180) return;
    lock.current = true;
    setBusy(true);
    setError("");
    try {
      const response = await apiClient(
        "/api/admin/applications/" + application.id + "/cancel",
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ reason: reason.trim() }),
        },
      );
      if (response !== null)
        throw new Error(
          "취소 결과를 확인할 수 없어요. 목록을 다시 조회해 주세요.",
        );
      onSaved();
    } catch (err) {
      setError(err.message);
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }
  return (
    <Dialog
      onClose={() => {
        if (!lock.current) onClose();
      }}
    >
      <h2>신청 취소</h2>
      <p>
        {application.itemTitle} · {application.name} · {application.studentNo}
      </p>
      <form onSubmit={submit}>
        <label>
          취소 사유
          <textarea
            value={reason}
            required
            maxLength={180}
            disabled={busy}
            onChange={(e) => setReason(e.target.value)}
          />
        </label>
        {error && <p role="alert">{error}</p>}
        <button disabled={busy || !reason.trim()}>취소 확정</button>
      </form>
    </Dialog>
  );
}
