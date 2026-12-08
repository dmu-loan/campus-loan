import test from "node:test";
import assert from "node:assert/strict";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { LoadErrorPanel } from "../src/features/admin/components/LoadErrorPanel.js";

test("조회 오류 문구와 다시 조회 버튼을 표시한다", () => {
  const html = renderToStaticMarkup(createElement(LoadErrorPanel, {
    message: "대시보드를 조회할 수 없어요.",
    onRetry: () => {},
  }));
  assert.match(html, /<p role="alert">대시보드를 조회할 수 없어요\.<\/p>/);
  assert.match(html, /<button type="button">다시 조회<\/button>/);
  assert.doesNotMatch(html, /<h2>/);
});

test("재조회 중에는 버튼을 비활성화한다", () => {
  const html = renderToStaticMarkup(createElement(LoadErrorPanel, {
    message: "조회 오류",
    busy: true,
    onRetry: () => {},
  }));
  assert.match(html, /<button type="button" disabled="">다시 조회<\/button>/);
});

test("화면별 제목·스타일·보조 동작을 유지한다", () => {
  const html = renderToStaticMarkup(createElement(LoadErrorPanel, {
    title: "이용 통계를 불러오지 못했어요",
    message: "<script>example</script>",
    className: "panel",
    onRetry: () => {},
  }, createElement("a", { href: "/admin/stats" }, "검색 조건 초기화")));
  assert.match(html, /<section class="panel">/);
  assert.match(html, /<h2>이용 통계를 불러오지 못했어요<\/h2>/);
  assert.match(html, /&lt;script&gt;example&lt;\/script&gt;/);
  assert.doesNotMatch(html, /<script>/);
  assert.match(html, /<a href="\/admin\/stats">검색 조건 초기화<\/a>/);
});
