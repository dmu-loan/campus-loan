import { readFile } from "node:fs/promises";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// 예시 데이터는 개발·미리보기 서버에서만 제공한다.
function serveMocks(server) {
  for (const name of ["student", "admin"]) {
    const file = new URL("./src/mocks/" + name + ".json", import.meta.url);
    server.middlewares.use(
      "/__mocks/" + name + ".json",
      async (_req, res, next) => {
        try {
          const data = await readFile(file);
          res.setHeader("Content-Type", "application/json; charset=utf-8");
          res.end(data);
        } catch (error) {
          next(error);
        }
      },
    );
  }
}

export default defineConfig({
  plugins: [
    react(),
    {
      name: "campus-mocks",
      configureServer: serveMocks,
      configurePreviewServer: serveMocks,
    },
  ],
  server: {
    proxy: {
      "/api": "http://localhost:8080",
      "^/login(?:[?]|$)": "http://localhost:8080",
      "^/logout(?:[?]|$)": "http://localhost:8080",
    },
  },
});
