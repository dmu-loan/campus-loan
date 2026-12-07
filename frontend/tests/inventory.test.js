import test from "node:test";
import assert from "node:assert/strict";
import { imageBody, itemFields } from "../src/features/admin/inventory/inventory.js";

test("품목 수정은 기존 고유번호 수량을 전송하지 않는다", () => {
  const form = new URLSearchParams({ title: " 우산 ", nextDay: "true", pickupNote: " ", displayOrder: "2" });
  assert.deepEqual(itemFields(form), { title: "우산", nextDay: true, pickupNote: null, displayOrder: 2 });
  form.set("quantity", "0");
  assert.equal(itemFields(form).quantity, 0);
});

test("사진은 지원하는 형식과 크기를 검증하고 file 파트로 보낸다", () => {
  assert.throws(() => imageBody(new File(["body"], "text.txt", { type: "text/plain" })));
  assert.throws(() => imageBody({ size: 5 * 1024 * 1024 + 1, type: "image/png" }));
  const photo = new File(["image"], "photo.webp", { type: "image/webp" });
  assert.equal(imageBody(photo).get("file").name, "photo.webp");
});
