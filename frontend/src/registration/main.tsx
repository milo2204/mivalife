import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import RegistrationPage from "./RegistrationPage";
import "../index.css";
import "./registration.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error('Missing <div id="root"> in registration.html');
}

createRoot(rootElement).render(
  <StrictMode>
    <RegistrationPage />
  </StrictMode>,
);
