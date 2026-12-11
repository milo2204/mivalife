import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import AdminApp from "./AdminApp";
import "../index.css";
import "./admin.css";

const rootElement = document.getElementById("root");
if (!rootElement) {
  throw new Error('Missing <div id="root"> in admin.html');
}

createRoot(rootElement).render(
  <StrictMode>
    <AdminApp />
  </StrictMode>,
);
