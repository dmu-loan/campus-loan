import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";

const css = readFileSync(new URL("../public/app.css", import.meta.url), "utf8");

function luminance(hex) {
  const channels = hex.slice(1).match(/../g).map((channel) => {
    const value = parseInt(channel, 16) / 255;
    return value <= 0.04045 ? value / 12.92 : ((value + 0.055) / 1.055) ** 2.4;
  });
  return channels[0] * 0.2126 + channels[1] * 0.7152 + channels[2] * 0.0722;
}

test("흰색 입력 배경에서 placeholder 및 미선택 안내 문구의 선언 색상 대비가 4.5 이상이다", () => {
  const block = css.match(/select:required:invalid,\s*input::placeholder\s*\{([^}]+)\}/)?.[1];
  assert.ok(block);
  const color = block.match(/color:\s*(#[0-9a-f]{6})\s*;/i)?.[1];
  assert.ok(color);
  assert.match(block, /opacity:\s*1\s*;/);
  const contrast = (luminance("#ffffff") + 0.05) / (luminance(color) + 0.05);
  assert.ok(contrast >= 4.5, `declared contrast: ${contrast.toFixed(2)}:1`);
});
