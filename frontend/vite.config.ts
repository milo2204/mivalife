import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In development, /api calls go to Spring Boot on localhost:8080.
// In production, Nginx does the same job (Step 5 of the hosting guide).
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      "/api": "http://localhost:8080",
    },
  },
});
