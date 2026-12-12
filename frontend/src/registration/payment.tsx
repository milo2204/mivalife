import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import PaymentPage from "./PaymentPage";
import { LanguageProvider } from "../i18n";
import "../index.css";
import "./registration.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error('Missing <div id="root"> in payment.html');
}

createRoot(rootElement).render(
  <StrictMode>
    {/* Same EN | ES choice as the main page */}
    <LanguageProvider title={(t) => t.payment.pageTitle}>
      <PaymentPage />
    </LanguageProvider>
  </StrictMode>,
);
