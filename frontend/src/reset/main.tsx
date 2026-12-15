import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import ResetPasswordPage from "./ResetPasswordPage";
import "../index.css";
import "./reset.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error('Missing <div id="root"> in reset-password.html');
}

createRoot(rootElement).render(
  <StrictMode>
    <ResetPasswordPage />
  </StrictMode>,
);
