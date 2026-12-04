import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In development, /api calls go to Spring Boot on localhost:8080.
// In production, Nginx does the same job (Step 5 of the hosting guide).
//
// Two pages: the public website (index.html) and the staff admin page (admin.html, at /admin.html).
// They are built separately, so visitors never download the admin code.
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      "/api": "http://localhost:8080",
    },
  },
  build: {
    rollupOptions: {
      // Relative to the frontend folder, where npm run build runs
      input: {
        main: "index.html",
        admin: "admin.html",
      },
    },
  },
});
