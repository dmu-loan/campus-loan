import { redirect } from "react-router-dom";
import { apiClient } from "../../lib/apiClient.js";

async function getAccount(signal) {
  const account = await apiClient("/api/auth/me", { signal });
  return validateAccount(account);
}
function validateAccount(account) {
  if (!account?.username || !["ADMIN", "MASTER"].includes(account.role))
    throw new Error("계정 정보를 확인할 수 없어요.");
  return account;
}
export async function requireSession({ request }) {
  try {
    return await getAccount(request.signal);
  } catch (error) {
    if (error.status === 401) throw redirect("/admin/login");
    throw error;
  }
}
// 직접 로그인 화면을 연 경우에도 첫 GET으로 CSRF 쿠키를 받는다.
export async function loadLogin({ request }) {
  try {
    await getAccount(request.signal);
  } catch (error) {
    if (error.status === 401) return null;
    throw error;
  }
  return redirect("/admin");
}
export async function login(username, password) {
  return validateAccount(
    await apiClient("/api/auth/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ username, password }),
    }),
  );
}
export async function logout() {
  const result = await apiClient("/api/auth/logout", { method: "POST" });
  if (result !== null) throw new Error("로그아웃 결과를 확인할 수 없어요.");
}
