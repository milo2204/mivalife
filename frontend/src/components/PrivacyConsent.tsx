import { useLang } from "../i18n";

interface PrivacyConsentProps {
  checked: boolean;
  onChange: (checked: boolean) => void;
  /** what the details are used for: the Register form or the contact form */
  purpose: "register" | "contact";
}

/**
 * The required "I have read the privacy policy" box (GDPR) for a form inside .form. The server refuses
 * the form without it and saves when it was ticked, with the policy's version. The link opens in a new
 * tab, so what's typed in the form isn't lost.
 */
export default function PrivacyConsent({ checked, onChange, purpose }: PrivacyConsentProps) {
  const { t } = useLang();
  return (
    <label className="consent form__full">
      <input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} required />
      <span>
        {t.consent.read}{" "}
        <a href="/privacy.html" target="_blank" rel="noopener">
          {t.consent.link}
        </a>
        . {purpose === "register" ? t.consent.register : t.consent.contact}
      </span>
    </label>
  );
}
