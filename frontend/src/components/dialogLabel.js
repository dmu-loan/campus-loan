import { Children, cloneElement, isValidElement } from "react";

// 직접 배치된 제목을 대화상자의 접근성 이름으로 연결한다.
export function labelDialogChildren(children, titleId) {
  const content = Children.toArray(children);
  const index = content.findIndex(
    (child) => isValidElement(child) && /^h[1-6]$/.test(typeof child.type === "string" ? child.type : ""),
  );
  if (index < 0) return { labelledBy: null, content };
  const heading = content[index];
  const labelledBy = heading.props.id || titleId;
  content[index] = cloneElement(heading, { id: labelledBy });
  return { labelledBy, content };
}
