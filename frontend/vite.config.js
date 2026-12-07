import { readFile } from "node:fs/promises";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { authDemo } from "./src/mocks/authDemo.js";
import { createLoanDemo } from "./src/mocks/loanDemo.js";

// 예시 데이터는 개발·미리보기 서버에서만 제공한다.
function serveMocks(server, demo) {
  if (demo) {
    server.middlewares.use(authDemo());
    const state = readFile(
      new URL("./src/mocks/admin.json", import.meta.url),
      "utf8",
    ).then((json) => createLoanDemo(JSON.parse(json)));
    server.middlewares.use(async (req, res, next) => {
      const path = req.url.split("?")[0];
      if (
        path !== "/api/applications" &&
        path !== "/api/admin/dashboard" &&
        path !== "/api/admin/stats" &&
        !/^\/api\/admin\/(applications|loans)(\/|$)/.test(path)
      )
        return next();
      try {
        let raw = "";
        for await (const chunk of req) raw += chunk;
        const dispatch = await state;
        const result = dispatch(
          req.method,
          req.url,
          raw ? JSON.parse(raw) : {},
        );
        if (!result) return next();
        res.writeHead(result.status, {
          "Content-Type": "application/json; charset=utf-8",
        });
        res.end(JSON.stringify(result.body));
      } catch (error) {
        next(error);
      }
    });
  }
  const routes = { "/__mocks/admin.json": "admin" };
  if (demo) routes["/api/home"] = "student";
  for (const [path, name] of Object.entries(routes)) {
    const file = new URL("./src/mocks/" + name + ".json", import.meta.url);
    server.middlewares.use(path, async (_req, res, next) => {
      try {
        const data = await readFile(file);
        res.setHeader("Content-Type", "application/json; charset=utf-8");
        res.end(data);
      } catch (error) {
        next(error);
      }
    });
  }
}

export default defineConfig(({ mode }) => ({
  plugins: [
    react(),
    {
      name: "campus-mocks",
      configureServer: (server) => serveMocks(server, mode === "demo"),
      configurePreviewServer: (server) => serveMocks(server, mode === "demo"),
    },
  ],
  server: {
    proxy: {
      "/api": "http://localhost:8080",
    },
  },
}));
