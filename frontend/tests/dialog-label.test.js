import test from "node:test";
import assert from "node:assert/strict";
import { createElement } from "react";
import { labelDialogChildren } from "../src/components/dialogLabel.js";

test("대화상자의 첫 직접 제목에 접근성 이름을 연결한다", () => {
  const children = [createElement("h2", null, "신청 취소"), createElement("p", null, "안내")];
  const result = labelDialogChildren(children, "dialog-title");
  assert.equal(result.labelledBy, "dialog-title");
  assert.equal(result.content[0].props.id, "dialog-title");
  assert.equal(result.content[0].props.children, "신청 취소");
  assert.equal(result.content[1].props.children, "안내");
});

test("기존 제목 ID는 유지한다", () => {
  const result = labelDialogChildren(createElement("h2", { id: "existing" }, "물품"), "generated");
  assert.equal(result.labelledBy, "existing");
  assert.equal(result.content[0].props.id, "existing");
});

test("제목 없는 모달은 대체 접근성 이름을 사용할 수 있다", () => {
  const result = labelDialogChildren(createElement("p", null, "조회 오류"), "generated");
  assert.equal(result.labelledBy, null);
  assert.equal(result.content[0].props.children, "조회 오류");
});
