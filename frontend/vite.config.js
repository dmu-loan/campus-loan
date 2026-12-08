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
    proxy: {
      "/api": "http://localhost:8080",
    },
  },
}));
