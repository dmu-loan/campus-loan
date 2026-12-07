import test from "node:test";
import assert from "node:assert/strict";
import {
  readProfile, saveProfile, removeProfile, migrateProfile,
} from "../src/features/student/application/readProfile.js";

const key = "loan.profile";
const affiliation = { faculty: "테스트학부", department: "테스트학과" };
const legacy = { ...affiliation, name: "테스트", phone: "01000000000", studentNo: "00000000" };

function storage(raw = null) {
  let value = raw;
  return {
    getItem(k) { assert.equal(k, key); return value; },
    setItem(k, v) { assert.equal(k, key); value = v; },
    removeItem(k) { assert.equal(k, key); value = null; },
  };
}

test("신청정보 중 학부와 학과만 저장하고 복원한다", () => {
  const target = storage();
  saveProfile(legacy, target);
  assert.deepEqual(JSON.parse(target.getItem(key)), affiliation);
  assert.deepEqual(readProfile(target), affiliation);
});

test("구버전 개인정보를 복원하지 않고 저장소에서도 제거한다", () => {
  const target = storage(JSON.stringify(legacy));
  assert.deepEqual(readProfile(target), affiliation);
  migrateProfile(target);
  assert.deepEqual(JSON.parse(target.getItem(key)), affiliation);
  migrateProfile(target);
  assert.deepEqual(readProfile(target), affiliation);
});

test("저장 해제 시 저장값을 제거한다", () => {
  const target = storage(JSON.stringify(legacy));
  removeProfile(target);
  assert.equal(target.getItem(key), null);
  assert.equal(readProfile(target), null);
});

test("손상된 데이터와 불완전한 학부·학과를 제거한다", () => {
  for (const raw of ["{", "[]", "null", JSON.stringify({ name: "테스트" }), JSON.stringify({ faculty: "학부", department: "" })]) {
    const target = storage(raw);
    assert.equal(readProfile(target), null);
    migrateProfile(target);
    assert.equal(target.getItem(key), null);
  }
});

test("저장소 접근 오류가 있어도 초기화와 복원을 계속한다", () => {
  const blocked = { getItem() { throw new Error("blocked"); } };
  assert.equal(readProfile(blocked), null);
  assert.doesNotThrow(() => migrateProfile(blocked));
});

test("기존 프로필 교체가 실패하면 개인정보가 담긴 원본을 삭제한다", () => {
  let raw = JSON.stringify({ faculty: "학부", department: "학과", phone: "가상 번호" });
  migrateProfile({
    getItem: () => raw,
    setItem: () => { throw new Error("저장 용량 부족"); },
    removeItem: () => { raw = null; },
  });
  assert.equal(raw, null);
});
