import { useEffect, useId, useRef } from "react";
import { labelDialogChildren } from "./dialogLabel";
export function Dialog({ id = "detail", label = "상세 정보", onClose, children }) {
  const ref = useRef(null);
  const titleId = useId();
  const { labelledBy, content } = labelDialogChildren(children, titleId);
  useEffect(() => {
    const el = ref.current;
    el.showModal();
    return () => el.close();
  }, []);
  return (
    <dialog
      ref={ref}
      id={id}
      aria-labelledby={labelledBy || undefined}
      aria-label={labelledBy ? undefined : label}
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onClick={(e) => {
        if (e.target === ref.current) onClose();
      }}
    >
      <button type="button" className="close" aria-label="닫기" onClick={onClose}>
        ×
      </button>
      {content}
    </dialog>
  );
}
