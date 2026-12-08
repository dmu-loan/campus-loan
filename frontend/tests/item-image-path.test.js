import test from "node:test";
import assert from "node:assert/strict";
import { itemImagePath } from "../src/utils/itemImagePath.js";

test("해당 품목의 서버 이미지 경로만 허용한다", () => {
  assert.equal(itemImagePath({ id: 12, imageUrl: "/api/items/12/image" }), "/api/items/12/image");
  assert.equal(itemImagePath({ id: "12", imageUrl: "/api/items/12/image" }), "/api/items/12/image");
});

test("다른 품목 및 외부·변조 경로를 거부한다", () => {
  for (const imageUrl of [
    "/api/items/13/image",
    "https://example.test/api/items/12/image",
    "//example.test/api/items/12/image",
    "data:image/png;base64,AA",
    "/api/items/12/image?next=https://example.test",
    "/api/items/12/image#fragment",
    "/api/items/12/../13/image",
    "/api/items/12/image/",
    "/api/items/%31%32/image",
    null, undefined, 12,
  ]) assert.equal(itemImagePath({ id: 12, imageUrl }), null);
});

test("유효하지 않은 품목 번호와 누락된 물품을 거부한다", () => {
  for (const id of [null, "", 0, -1, "12/../13", "01", "12.5"]) {
    assert.equal(itemImagePath({ id, imageUrl: "/api/items/" + id + "/image" }), null);
  }
  assert.equal(itemImagePath(null), null);
});
