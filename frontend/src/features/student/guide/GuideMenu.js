import { createElement } from "react";

// Native buttons keep the existing Tab/Enter/Space interaction.
export function GuideMenu({ tabs, selected, onSelect }) {
  return createElement(
    "div",
    { className: "tabbar", role: "group", "aria-label": "이용 안내 메뉴" },
    tabs.map((title, index) => createElement(
      "button",
      {
        key: title,
        type: "button",
        className: index === selected ? "on" : "",
        "aria-pressed": index === selected,
        "aria-controls": "guide-content",
        onClick: () => onSelect(index),
      },
      title,
    )),
  );
}
