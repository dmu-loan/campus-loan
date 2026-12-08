import test from "node:test";
import assert from "node:assert/strict";
import { fieldMessage, guidedValidation } from "../src/features/student/application/fieldMessage.js";

const validity = (state) => ({ valid: false, valueMissing: false, patternMismatch: false, ...state });

test("빈 칸과 미선택 항목에 항목별 안내 문구를 고른다", () => {
  assert.equal(fieldMessage("studentNo", validity({ valueMissing: true })), "학번을 입력해 주세요.");
  assert.equal(fieldMessage("faculty", validity({ valueMissing: true })), "학부를 선택해 주세요.");
  assert.equal(fieldMessage("item", validity({ valueMissing: true })), "신청 물품을 선택해 주세요.");
});

test("학번 형식 오류는 서버·제출 검증과 같은 문구를 쓰고, 정상 값은 문구를 비운다", () => {
  assert.equal(fieldMessage("studentNo", validity({ patternMismatch: true })), "학번은 숫자 8자리로 입력해 주세요.");
  assert.equal(fieldMessage("studentNo", { valid: true }), "");
  assert.equal(fieldMessage("unknown", validity({ valueMissing: true })), "");
});

test("값이 바뀌면 지정한 문구를 지우고 원래 변경 처리를 호출한다", () => {
  const calls = [];
  const target = { validity: validity({ patternMismatch: true }), message: null, setCustomValidity(m) { this.message = m; } };
  const handlers = guidedValidation("studentNo", (event) => calls.push(event));
  handlers.onInvalid({ currentTarget: target });
  assert.equal(target.message, "학번은 숫자 8자리로 입력해 주세요.");
  const event = { currentTarget: target };
  handlers.onChange(event);
  assert.equal(target.message, "");
  assert.deepEqual(calls, [event]);
});
