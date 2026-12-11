import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import FaqPage from "./FaqPage";
import "../index.css";
import "./faq.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error('Missing <div id="root"> in faq.html');
}

createRoot(rootElement).render(
  <StrictMode>
    <FaqPage />
  </StrictMode>,
);
