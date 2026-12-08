import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
import { serveMocks } from "./src/mocks/serveMocks.js";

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
    // Demo must not have a backend proxy, even if a request skips the mock middleware.
    proxy: mode === "demo" ? {} : { "/api": "http://localhost:8080" },
  },
  preview: {
    proxy: mode === "demo" ? {} : { "/api": "http://localhost:8080" },
  },
}));
