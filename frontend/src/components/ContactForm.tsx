import { useState, type ChangeEvent, type FormEvent } from "react";
import { sendInquiry } from "../api";
import type { DanceClass, Inquiry } from "../types";
import Location from "./Location";

const EMPTY: Inquiry = { name: "", email: "", phone: "", interestedIn: "", message: "" };

type FormState =
  | { kind: "idle" }
  | { kind: "sending" }
  | { kind: "sent"; message: string }
  | { kind: "error"; message: string };

type FieldElement = HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement;

interface ContactFormProps {
  classes: DanceClass[];
}

export default function ContactForm({ classes }: ContactFormProps) {
  const [form, setForm] = useState<Inquiry>(EMPTY);
  const [state, setState] = useState<FormState>({ kind: "idle" });

  function update(event: ChangeEvent<FieldElement>) {
    const field = event.target.name as keyof Inquiry;
    setForm({ ...form, [field]: event.target.value });
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setState({ kind: "sending" });
    try {
      await sendInquiry(form);
      setForm(EMPTY);
      setState({ kind: "sent", message: "Thanks! We'll get back to you within a day." });
    } catch (error) {
      const message = error instanceof Error ? error.message : "Something went wrong. Please try again.";
      setState({ kind: "error", message });
    }
  }

  return (
    <section className="section section--tinted" id="contact">
      <div className="container contact">
        <div>
          <h2>Try your first class FREE!</h2>
          <p className="muted">Register for your first class <b>FREE!</b> If you have any questions please write to us with
                            any inquiries and we'll reply back to your email as soon as possible. </p>
          <Location />
        </div>

        <form className="form" onSubmit={submit}>
          <label>
            Name
            <input name="name" value={form.name} onChange={update} required maxLength={100} autoComplete="name" />
          </label>
          <label>
            Email
            <input
              name="email"
              type="email"
              value={form.email}
              onChange={update}
              required
              maxLength={200}
              autoComplete="email"
            />
          </label>
          <label>
            <span>
              Phone <span className="muted">(optional)</span>
            </span>
            <input name="phone" type="tel" value={form.phone} onChange={update} maxLength={30} autoComplete="tel" />
          </label>
          <label>
            Interested in
            <select name="interestedIn" value={form.interestedIn} onChange={update}>
              <option value="">Not sure yet</option>
              {classes.map((c) => (
                <option key={c.id} value={c.name}>
                  {c.name}
                </option>
              ))}
            </select>
          </label>
          <label className="form__full">
            Message
            <textarea name="message" rows={4} value={form.message} onChange={update} required maxLength={2000} />
          </label>

          <div className="form__full form__footer">
            <button type="submit" className="btn" disabled={state.kind === "sending"}>
              {state.kind === "sending" ? "Sending…" : "Send"}
            </button>
            {state.kind === "sent" && <p className="notice notice--ok">{state.message}</p>}
            {state.kind === "error" && <p className="notice notice--error">{state.message}</p>}
          </div>
        </form>
      </div>
    </section>
  );
}
