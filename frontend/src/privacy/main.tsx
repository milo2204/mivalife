import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import PrivacyPage from "./PrivacyPage";
import { LanguageProvider } from "../i18n";
import "../index.css";
import "../faq/faq.css";
import "./privacy.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error('Missing <div id="root"> in privacy.html');
}

createRoot(rootElement).render(
  <StrictMode>
    {/* Same EN | ES choice as the main page */}
    <LanguageProvider title={(t) => t.privacy.pageTitle}>
      <PrivacyPage />
    </LanguageProvider>
  </StrictMode>,
);
