// 브라우저 기본 검증 문구 대신 신청서 항목별 안내 문구를 고른다.
const missing = {
  faculty: "학부를 선택해 주세요.",
  department: "학과를 선택해 주세요.",
  studentNo: "학번을 입력해 주세요.",
  phone: "휴대전화 번호를 입력해 주세요.",
  name: "이름을 입력해 주세요.",
  item: "신청 물품을 선택해 주세요.",
};

const mismatch = {
  studentNo: "학번은 숫자 8자리로 입력해 주세요.",
};

export function fieldMessage(name, validity) {
  if (!validity || validity.valid) return "";
  if (validity.valueMissing) return missing[name] || "";
  if (validity.patternMismatch || validity.tooShort || validity.tooLong)
    return mismatch[name] || "";
  return "";
}

// onInvalid에서 문구를 지정하고, 값이 바뀌면 지워 다시 검사하도록 한다.
export function guidedValidation(name, onChange) {
  return {
    onInvalid: (event) =>
      event.currentTarget.setCustomValidity(
        fieldMessage(name, event.currentTarget.validity),
      ),
    onChange: (event) => {
      event.currentTarget.setCustomValidity("");
      onChange(event);
    },
  };
}
