import { readFile } from "node:fs/promises";
import { authDemo } from "./authDemo.js";
import { createLoanDemo } from "./loanDemo.js";

// Fixture URLs are not public API routes, including in demo mode.
function fixturePath(url) {
  try {
    const path = decodeURIComponent(url.split("?")[0]).replaceAll("\\", "/");
    return /(?:^|\/)__mocks(?:\/|$)|(?:^|\/)src\/mocks(?:\/|$)/i.test(path);
  } catch {
    return true;
  }
}

export function serveMocks(server, demo) {
  server.middlewares.use((req, res, next) => {
    if (!fixturePath(req.url)) return next();
    res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
    res.end("Not found");
  });
  if (!demo) return;

  server.middlewares.use(authDemo());
  const state = readFile(new URL("./admin.json", import.meta.url), "utf8")
    .then((json) => createLoanDemo(JSON.parse(json)));
  server.middlewares.use(async (req, res, next) => {
    const path = req.url.split("?")[0];
    if (path !== "/api" && !path.startsWith("/api/")) return next();
    try {
      let result;
      if (path === "/api/home" && req.method === "GET") {
        result = { status: 200, body: JSON.parse(await readFile(new URL("./student.json", import.meta.url), "utf8")) };
      } else if (path === "/api/duty/today" && req.method === "GET") {
        // No real contact information is used in the demo. Match the fixture date.
        const home = JSON.parse(await readFile(new URL("./student.json", import.meta.url), "utf8"));
        result = { status: 200, body: { date: home.now.slice(0, 10), slots: [] } };
      } else {
        let raw = "";
        for await (const chunk of req) raw += chunk;
        const dispatch = await state;
        result = dispatch(req.method, req.url, raw ? JSON.parse(raw) : {});
      }
      // Demo must never forward unsupported API requests to a real server.
      if (!result) result = { status: 501, body: { message: "데모 모드에서 지원하지 않는 기능입니다. 실제 API 모드에서 확인해 주세요." } };
      res.writeHead(result.status, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
      res.end(result.status === 204 ? undefined : JSON.stringify(result.body));
    } catch (error) {
      next(error);
    }
  });
}
