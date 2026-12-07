import { createElement } from "react";

// Keep the screen-specific message, layout and retry action at the call site.
export function LoadErrorPanel({ title, message, busy = false, onRetry, className, children }) {
  return createElement(
    "section",
    { className },
    title ? createElement("h2", null, title) : null,
    createElement("p", { role: "alert" }, message),
    createElement("button", { type: "button", disabled: busy, onClick: () => { if (!busy) onRetry(); } }, "다시 조회"),
    children,
  );
}
