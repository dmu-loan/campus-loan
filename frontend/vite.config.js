import { readFile } from "node:fs/promises";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// 예시 데이터는 개발·미리보기 서버에서만 제공한다.
function serveMocks(server, demo) {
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
