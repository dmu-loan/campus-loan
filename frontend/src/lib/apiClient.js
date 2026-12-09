// 같은 출처의 Spring 엔드포인트에 세션 쿠키와 CSRF 토큰을 전달한다.
export async function apiClient(path, options = {}) {
  const url = new URL(path, window.location.origin);
  if (!["http:", "https:"].includes(url.protocol) || url.origin !== window.location.origin)
    throw new Error("다른 출처의 API 주소입니다.");
  const headers = new Headers(options.headers);
  if (
    !["GET", "HEAD", "OPTIONS"].includes(
      (options.method || "GET").toUpperCase(),
    )
  ) {
    const token = document.cookie
      .split(/;\s*/)
      .find((part) => part.startsWith("XSRF-TOKEN="));
    if (token)
      headers.set(
        "X-XSRF-TOKEN",
        decodeURIComponent(token.slice("XSRF-TOKEN=".length)),
      );
  }
  const response = await fetch(url, {
    ...options,
    headers,
    credentials: "include",
    mode: "same-origin",
    redirect: "error",
  });
  const type = response.headers.get("content-type") || "";
  const body =
    response.status === 204
      ? null
      : type.includes("application/json")
        ? await response.json()
        : await response.text();
  if (!response.ok) {
    const error = new Error(
      body?.message || "요청에 실패했습니다 (" + response.status + ").",
    );
    error.status = response.status;
    error.code = body?.code;
    if (
      response.status === 401 &&
      url.pathname.startsWith("/api/admin/") &&
      window.location.pathname.startsWith("/admin") &&
      window.location.pathname !== "/admin/login"
    ) {
      window.location.replace("/admin/login");
    }
    throw error;
  }
  return body;
}
