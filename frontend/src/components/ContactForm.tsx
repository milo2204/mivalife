import { useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { sendInquiry } from "../api";
import { useLang } from "../i18n";
import type { DanceClass, Inquiry } from "../types";
import Location from "./Location";
import PrivacyConsent from "./PrivacyConsent";

const EMPTY: Inquiry = { name: "", email: "", phone: "", interestedIn: "", message: "", privacyAccepted: false };

/**
 * name@domain.tld: stricter than the browser's type="email", which accepts "ana@gmail" (no dot).
 * No spaces, one @, and a dot in the part after it.
 */
const EMAIL_FORMAT = /^[^\s@]+@[^\s@.]+(\.[^\s@.]+)+$/;

/** What's wrong with the email (its message is in i18n.tsx, contact), or null when it's fine. */
type EmailProblem = "missing" | "invalid" | null;

function emailProblemOf(email: string): EmailProblem {
  const value = email.trim();
  if (value === "") return "missing";
  return EMAIL_FORMAT.test(value) ? null : "invalid";
}

type FormState =
  | { kind: "idle" }
  | { kind: "sending" }
  | { kind: "sent" }
  // message: the server's (already in the page's language), or null = our generic one
  | { kind: "error"; message: string | null };

type FieldElement = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement;

interface ContactFormProps {
  classes: DanceClass[];
}

export default function ContactForm({ classes }: ContactFormProps) {
  const { t } = useLang();
  const [form, setForm] = useState<Inquiry>(EMPTY);
  const [state, setState] = useState<FormState>({ kind: "idle" });
  /** shown under the email field once the visitor leaves it or presses Send */
  const [emailProblem, setEmailProblem] = useState<EmailProblem>(null);
  const emailRef = useRef<HTMLInputElement>(null);
  const emailMessage =
    emailProblem === "missing" ? t.contact.emailMissing : emailProblem === "invalid" ? t.contact.emailInvalid : null;

  function update(event: ChangeEvent<FieldElement>) {
    const field = event.target.name as keyof Inquiry;
    setForm({ ...form, [field]: event.target.value });
    // Once the error shows, clear it as soon as the address is fixed
    if (field === "email" && emailProblem) {
      setEmailProblem(emailProblemOf(event.target.value));
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const problem = emailProblemOf(form.email);
    if (problem) {
      setEmailProblem(problem);
      emailRef.current?.focus();
      return;
    }
    setState({ kind: "sending" });
    try {
      await sendInquiry({ ...form, email: form.email.trim() });
      setForm(EMPTY);
      setEmailProblem(null);
      setState({ kind: "sent" });
    } catch (error) {
      setState({ kind: "error", message: error instanceof Error ? error.message : null });
    }
  }

  return (
    <section className="section section--tinted" id="contact">
      <div className="container contact">
        <div>
          <h2>{t.contact.title}</h2>
          <p className="muted">{t.contact.intro}</p>
          <Location />
        </div>

        <form className="form" onSubmit={submit}>
          <label>
            {t.contact.name}
            <input name="name" value={form.name} onChange={update} required maxLength={100} autoComplete="name" />
          </label>
          <label>
            {t.contact.email}
            <input
              ref={emailRef}
              name="email"
              // type="text" + inputMode: the email keyboard on phones, but our own format check and message
              // (shown under the field) instead of the browser's popup
              type="text"
              inputMode="email"
              spellCheck={false}
              autoCapitalize="off"
              value={form.email}
              onChange={update}
              onBlur={() => form.email.trim() !== "" && setEmailProblem(emailProblemOf(form.email))}
              required
              maxLength={200}
              autoComplete="email"
              aria-invalid={emailProblem !== null}
              aria-describedby={emailProblem ? "contact-email-error" : undefined}
            />
            {emailMessage && (
              <span id="contact-email-error" className="form__error" role="alert">
                {emailMessage}
              </span>
            )}
          </label>
          <label>
            <span>
              {t.contact.phone} <span className="muted">{t.contact.optional}</span>
            </span>
            <input name="phone" type="tel" value={form.phone} onChange={update} maxLength={30} autoComplete="tel" />
          </label>
          <label>
            {t.contact.interested}
            {/* The values stay English (the studio's email shows them); only the labels change */}
            <select name="interestedIn" value={form.interestedIn} onChange={update}>
              <option value="generalquestions">{t.contact.general}</option>
              <option value="cancellation">{t.contact.cancellation}</option>
              <option value="rescheduling">{t.contact.rescheduling}</option>
              {classes.map((c) => (
                <option key={c.id} value={c.name}>
                  {c.name}
                </option>
              ))}
            </select>
          </label>
          <label className="form__full">
            {t.contact.message}
            <textarea name="message" rows={4} value={form.message} onChange={update} required maxLength={2000} />
          </label>
          <PrivacyConsent
            purpose="contact"
            checked={form.privacyAccepted}
            onChange={(privacyAccepted) => setForm({ ...form, privacyAccepted })}
          />

          <div className="form__full form__footer">
            <button type="submit" className="btn" disabled={state.kind === "sending"}>
              {state.kind === "sending" ? t.contact.sending : t.contact.send}
            </button>
            {state.kind === "sent" && <p className="notice notice--ok">{t.contact.thanks}</p>}
            {state.kind === "error" && <p className="notice notice--error">{state.message ?? t.contact.error}</p>}
          </div>
        </form>
      </div>
    </section>
  );
}
