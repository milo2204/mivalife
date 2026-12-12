import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import App from "./App";
import { LanguageProvider } from "./i18n";
import "./index.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error("Missing <div id=\"root\"> in index.html");
}

createRoot(rootElement).render(
  <StrictMode>
    {/* The EN | ES switch: only the main page is translated */}
    <LanguageProvider>
      <App />
    </LanguageProvider>
  </StrictMode>
);
