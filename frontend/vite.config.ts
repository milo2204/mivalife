import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In development, /api calls go to Spring Boot on localhost:8080.
// In production, Nginx does the same job (Step 5 of the hosting guide).
//
// Seven pages: the public website (index.html), the payment page opened by "Yes, register"
// (payment.html), the registration summary shown after paying (registration.html), the
// frequently asked questions (faq.html), the privacy policy (privacy.html), the staff admin page
// (admin.html, at /admin.html) and the page an emailed "set your password" link opens
// (reset-password.html).
// They are built separately, so visitors never download the admin code.
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      "/api": "http://localhost:8080",
    },
    host: true,
    port: 5173,
  },
  build: {
    rollupOptions: {
      // Relative to the frontend folder, where npm run build runs
      input: {
        main: "index.html",
        payment: "payment.html",
        registration: "registration.html",
        faq: "faq.html",
        admin: "admin.html",
        resetPassword: "reset-password.html",
        privacy: "privacy.html",
      },
    },
  },
});
