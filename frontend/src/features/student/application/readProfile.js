const key = "loan.profile";

function affiliation(value) {
  if (!value || typeof value !== "object" || Array.isArray(value))
    return null;
  const { faculty, department } = value;
  if (
    typeof faculty !== "string" || !faculty.trim() ||
    typeof department !== "string" || !department.trim()
  ) return null;
  return { faculty, department };
}

export function readProfile(storage) {
  try {
    const target = storage ?? globalThis.localStorage;
    return affiliation(JSON.parse(target.getItem(key)));
  } catch {
    return null;
  }
}

export function saveProfile(value, storage) {
  const target = storage ?? globalThis.localStorage;
  const profile = affiliation(value);
  if (profile) target.setItem(key, JSON.stringify(profile));
  else target.removeItem(key);
}

export function removeProfile(storage) {
  (storage ?? globalThis.localStorage).removeItem(key);
}

// 구버전 저장값에서 학부·학과 외의 필드를 앱 시작 시 제거한다.
export function migrateProfile(storage) {
  try {
    const target = storage ?? globalThis.localStorage;
    const raw = target.getItem(key);
    if (raw === null) return;
    let profile = null;
    try {
      profile = affiliation(JSON.parse(raw));
    } catch {
      // 손상된 데이터도 삭제한다.
    }
    if (!profile) target.removeItem(key);
    else if (raw !== JSON.stringify(profile)) {
      try {
        target.setItem(key, JSON.stringify(profile));
      } catch {
        // 용량 제한으로 교체할 수 없어도 구버전 개인정보는 남기지 않는다.
        target.removeItem(key);
      }
    }
  } catch {
    // 저장소 접근이 제한된 환경에서도 앱을 사용할 수 있어야 한다.
  }
}
