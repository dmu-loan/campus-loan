import { randomUUID } from "node:crypto";

// Vite demo 모드 전용 세션. 쿠키에 실계정 정보나 비밀번호를 기록하지 않는다.
export function authDemo() {
  const sessions = new Set();
  const account = {
    username: "demo",
    role: "ADMIN",
    staffId: 1,
    name: "데모 임원",
  };
  return async function handle(req, res, next) {
    const path = req.url.split("?")[0];
    if (!path.startsWith("/api/auth/") && !path.startsWith("/api/admin/"))
      return next();
    const id = (req.headers.cookie || "").match(
      /(?:^|;\s*)loan-demo=([^;]+)/,
    )?.[1];
    const respond = (status, body) => {
      res.writeHead(status, {
        "Content-Type": "application/json; charset=utf-8",
        "Cache-Control": "no-store",
      });
      res.end(body === undefined ? undefined : JSON.stringify(body));
    };
    if (path === "/api/auth/login" && req.method === "POST") {
      try {
        let raw = "";
        for await (const chunk of req) raw += chunk;
        const { username, password } = JSON.parse(raw);
        if (username !== "demo" || password !== "demo")
          return respond(401, {
            message: "아이디 또는 비밀번호를 확인하세요.",
          });
        sessions.delete(id);
        const token = randomUUID();
        sessions.add(token);
        res.setHeader(
          "Set-Cookie",
          "loan-demo=" + token + "; HttpOnly; SameSite=Strict; Path=/",
        );
        return respond(200, account);
      } catch {
        return respond(400, { message: "입력 형식을 확인하세요." });
      }
    }
    if (!sessions.has(id))
      return respond(401, { message: "로그인이 필요합니다." });
    if (path === "/api/auth/me" && req.method === "GET")
      return respond(200, account);
    if (path === "/api/auth/logout" && req.method === "POST") {
      sessions.delete(id);
      res.setHeader(
        "Set-Cookie",
        "loan-demo=; Max-Age=0; HttpOnly; SameSite=Strict; Path=/",
      );
      return respond(204);
    }
    return next();
  };
}
