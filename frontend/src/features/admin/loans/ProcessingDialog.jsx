import { useEffect, useRef, useState } from "react";
import { Dialog } from "../../../components/Dialog";
import { ApprovalFields } from "./ApprovalFields";
import { ReturnFields } from "./ReturnFields";
import {
  approveApplication,
  correctLate,
  LoanInputError,
  readDetail,
  returnLoan,
} from "./processing";

export function ProcessingDialog({ resource, id, onClose, onSaved, onCorrected }) {
  const approval = resource === "applications";
  const [record, setRecord] = useState(null);
  const [error, setError] = useState(null);
  const [revision, setRevision] = useState(0);
  const [saving, setSaving] = useState(false);
  const lock = useRef(false);
  useEffect(() => {
    const controller = new AbortController();
    readDetail(resource, id, controller.signal)
      .then((value) => {
        if (!controller.signal.aborted) setRecord(value);
      })
      .catch((err) => {
        if (!controller.signal.aborted) setError(err);
      });
    return () => controller.abort();
  }, [resource, id, revision]);

  async function submit(event) {
    event.preventDefault();
    if (lock.current || !record) return;
    lock.current = true;
    const fields = new FormData(event.currentTarget);
    setSaving(true);
    setError(null);
    try {
      if (fields.has("reason")) {
        const saved = await correctLate(record, fields);
        setRecord(saved);
        onCorrected();
        return;
      }
      if (approval) await approveApplication(id, fields);
      else await returnLoan(record, fields);
      onSaved(
        approval
          ? "대여를 승인했습니다."
          : record.status === "AWAITING_SETTLEMENT"
            ? "반환 내역을 저장했습니다."
            : "물품을 반납 처리했습니다.",
      );
    } catch (err) {
      setError(err);
    } finally {
      lock.current = false;
      setSaving(false);
    }
  }
  return (
    <Dialog
      onClose={() => {
        if (!lock.current) onClose();
      }}
    >
      <h2>{approval ? "신청 상세·승인" : "대여 상세·반납"}</h2>
      {!record && !error && <p role="status">불러오는 중입니다.</p>}
      {error && (
        <div>
          <p role="alert">{error.message}</p>
          {!(error instanceof LoanInputError) && (
            <button
              type="button"
              disabled={saving}
              onClick={() => {
                setRecord(null);
                setError(null);
                setRevision((v) => v + 1);
              }}
            >
              최신 정보 다시 조회
            </button>
          )}
        </div>
      )}
      {record?.returnedAt && !approval && (
        <form key={String(record.late)} onSubmit={submit}>
          <fieldset disabled={saving}>
            <legend>지각 여부 정정</legend>
            <p>현재 기록 · {record.late ? "지각" : "정상 반납"}</p>
            <label>정정 사유<input name="reason" required maxLength={180} /></label>
            <button>{record.late ? "정상 반납으로 정정" : "지각으로 정정"}</button>
          </fieldset>
        </form>
      )}
      {record && (
        <form onSubmit={submit}>
          <fieldset disabled={saving}>
            {approval ? (
              <ApprovalFields application={record} />
            ) : (
              <ReturnFields loan={record} />
            )}
          </fieldset>
        </form>
      )}
    </Dialog>
  );
}
