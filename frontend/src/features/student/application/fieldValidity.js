const requiredMessages = {
  faculty: "학부를 선택해 주세요.",
  department: "학과를 선택해 주세요.",
  studentNo: "학번을 입력해 주세요.",
  phone: "휴대전화 번호를 입력해 주세요.",
  name: "이름을 입력해 주세요.",
  item: "신청 물품을 선택해 주세요.",
};

export function fieldValidityMessage(name, validity) {
  if (validity.valueMissing && Object.hasOwn(requiredMessages, name)) return requiredMessages[name];
  if (name === "studentNo" && validity.patternMismatch) return "학번은 숫자 8자리로 입력해 주세요.";
  if (name === "name" && validity.tooLong) return "이름을 50자 이내로 입력해 주세요.";
  if (validity.valid) return "";
  return "입력 형식을 확인해 주세요.";
}

// Keep native validation, focus and submission blocking. Recompute from native
// constraints after clearing any previous custom error.
export function applyFieldValidity(field) {
  if (typeof field?.setCustomValidity !== "function") return;
  field.setCustomValidity("");
  field.setCustomValidity(fieldValidityMessage(field.name, field.validity));
}

export function clearFieldValidity(form) {
  if (!form) return;
  for (const field of form.elements) {
    if (typeof field.setCustomValidity === "function") field.setCustomValidity("");
  }
}
