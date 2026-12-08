import test from "node:test";
import assert from "node:assert/strict";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { GuideMenu } from "../src/features/student/guide/GuideMenu.js";

const tabs = ["이용 절차", "물품 안내", "유의사항", "FAQ"];

test("안내 메뉴 이름과 제어 대상이 모든 버튼에 연결된다", () => {
  const html = renderToStaticMarkup(createElement(GuideMenu, {
    tabs, selected: 0, onSelect: () => {},
  }));
  assert.match(html, /role="group" aria-label="이용 안내 메뉴"/);
  assert.equal((html.match(/type="button"/g) || []).length, tabs.length);
  assert.equal((html.match(/aria-controls="guide-content"/g) || []).length, tabs.length);
});

test("선택된 안내 메뉴만 눌림 상태와 활성 스타일을 표시한다", () => {
  for (let selected = 0; selected < tabs.length; selected++) {
    const html = renderToStaticMarkup(createElement(GuideMenu, {
      tabs, selected, onSelect: () => {},
    }));
    assert.equal((html.match(/aria-pressed="true"/g) || []).length, 1);
    assert.equal((html.match(/aria-pressed="false"/g) || []).length, tabs.length - 1);
    assert.ok(html.includes(`class="on" aria-pressed="true" aria-controls="guide-content">${tabs[selected]}</button>`));
  }
});

test("메뉴 버튼 선택 시 기존 선택 핸들러에 올바른 인덱스를 전달한다", () => {
  const calls = [];
  const group = GuideMenu({ tabs, selected: 0, onSelect: (index) => calls.push(index) });
  group.props.children[3].props.onClick();
  assert.deepEqual(calls, [3]);
});
