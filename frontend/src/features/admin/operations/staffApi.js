import { apiClient } from "../../../lib/apiClient.js";

const path = "/api/admin/staff";

export async function loadStaff({ request }) {
  const inactive = new URL(request.url).searchParams.get("includeInactive") === "true";
  const rows = await apiClient(path + "?includeInactive=" + inactive, { signal: request.signal });
  if (!Array.isArray(rows)) throw new Error("임원 목록을 확인할 수 없습니다.");
  return rows;
}

export function accountBody(data, hasAccount) {
  const password = data.get("password");
  if ((!hasAccount || password) &&
      (password.length < 8 || new TextEncoder().encode(password).length > 72)) {
    throw new Error("비밀번호는 8자 이상, UTF-8 기준 72바이트 이하로 입력해 주세요.");
  }
  return { username: data.get("username").trim(), role: data.get("role"), password: password || null };
}

export function saveStaff(mode, staff, form) {
  if (mode === "deactivate") return apiClient(path + "/" + staff.id, { method: "DELETE" });
  const data = new FormData(form);
  const account = mode === "account";
  const target = mode === "create" ? path : path + "/" + staff.id + (account ? "/account" : "");
  const body = account ? accountBody(data, Boolean(staff.username)) : {
    name: data.get("name").trim(), position: data.get("position").trim() || null,
    phone: data.get("phone").trim(),
  };
  return apiClient(target, {
    method: mode === "create" ? "POST" : account ? "PUT" : "PATCH",
    headers: { "Content-Type": "application/json" }, body: JSON.stringify(body),
  });
}
