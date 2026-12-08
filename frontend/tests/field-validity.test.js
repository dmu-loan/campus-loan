import test from "node:test";
import assert from "node:assert/strict";
import { fieldValidityMessage, applyFieldValidity, clearFieldValidity } from "../src/features/student/application/fieldValidity.js";

test("필수 입력과 선택 오류는 항목별 서비스 문구로 안내한다", () => {
  const expected = {
    faculty: "학부를 선택해 주세요.", department: "학과를 선택해 주세요.",
    studentNo: "학번을 입력해 주세요.", phone: "휴대전화 번호를 입력해 주세요.",
    name: "이름을 입력해 주세요.", item: "신청 물품을 선택해 주세요.",
  };
  for (const [name, message] of Object.entries(expected)) {
    assert.equal(fieldValidityMessage(name, { valueMissing: true }), message);
  }
});

test("학번 패턴 오류·이름 길이·기타 오류·정상 입력을 구분한다", () => {
  assert.equal(fieldValidityMessage("studentNo", { patternMismatch: true }), "학번은 숫자 8자리로 입력해 주세요.");
  assert.equal(fieldValidityMessage("studentNo", { valueMissing: true, patternMismatch: true }), "학번을 입력해 주세요.");
  assert.equal(fieldValidityMessage("name", { tooLong: true }), "이름을 50자 이내로 입력해 주세요.");
  assert.equal(fieldValidityMessage("phone", { typeMismatch: true }), "입력 형식을 확인해 주세요.");
  assert.equal(fieldValidityMessage("studentNo", { valid: true }), "");
});

test("기존 customError를 제거한 뒤 native validity로 문구를 다시 계산한다", () => {
  let custom = "이전 오류";
  let missing = true;
  const field = {
    name: "studentNo",
    setCustomValidity(message) { custom = message; },
    get validity() { return { valueMissing: missing, customError: !!custom, valid: !missing && !custom }; },
  };
  applyFieldValidity(field);
  assert.equal(custom, "학번을 입력해 주세요.");
  missing = false;
  applyFieldValidity(field);
  assert.equal(custom, "");
});

test("입력 변경 및 저장 정보 삭제 시 기존 오류를 모두 초기화한다", () => {
  const calls = [];
  clearFieldValidity({ elements: [
    { setCustomValidity: value => calls.push(value) },
    {}, { setCustomValidity: value => calls.push(value) },
  ] });
  assert.deepEqual(calls, ["", ""]);
  assert.doesNotThrow(() => clearFieldValidity(null));
  assert.doesNotThrow(() => applyFieldValidity({}));
});
