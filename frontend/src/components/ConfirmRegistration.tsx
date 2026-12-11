import { useEffect, useRef } from "react";
import { priceText, totalText } from "../pricing";
import type { ClassDate, Quote } from "../types";

/** The price of the picks, asked from the server when the dialog opens. */
export type QuoteState = { kind: "loading" } | { kind: "ready"; quote: Quote } | { kind: "error"; message: string };

interface ConfirmRegistrationProps {
  /** the picked dates, soonest first */
  picks: ClassDate[];
  quote: QuoteState;
  /** show each date's class name (the mixed-classes calendar) */
  showClassNames: boolean;
  name: string;
  email: string;
  /** "2026-12-08" -> "Tuesday, December 8" */
  formatDate: (date: string) => string;
  onConfirm: () => void;
  onCancel: () => void;
}

/**
 * Shown over the Register modal when the student presses Register: lists what they picked with its
 * price (free first class, 4-class rate) and asks them to confirm before anything is booked.
 */
export default function ConfirmRegistration({
  picks,
  quote,
  showClassNames,
  name,
  email,
  formatDate,
  onConfirm,
  onCancel,
}: ConfirmRegistrationProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
    return () => dialog?.close();
  }, []);

  const priced = quote.kind === "ready" ? quote.quote.dates : null;
  const hasFourClassRate = priced?.some((d) => d.rate === "FOUR_CLASS_RATE") ?? false;

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert"
      role="alertdialog"
      aria-labelledby="confirm-title"
      aria-describedby="confirm-summary"
      onCancel={(event) => {
        event.preventDefault();
        event.stopPropagation(); // Escape closes only this question, not the Register modal
        onCancel();
      }}
    >
      <div className="modal__panel">
        <h3 id="confirm-title">Confirm your registration</h3>
        <p id="confirm-summary">
          Are you sure you want to register for {picks.length === 1 ? "this class" : `these ${picks.length} classes`}?
        </p>
        <ul className="modal__dates price-list">
          {(priced ?? picks).map((p) => (
            <li key={`${p.startsAt}-${p.className}`}>
              <span>
                {showClassNames && <strong>{p.className}: </strong>}
                {formatDate(p.date)} at {p.time}
              </span>
              {"rate" in p && <span className="price-list__price">{priceText(p)}</span>}
            </li>
          ))}
        </ul>
        {quote.kind === "loading" && <p className="muted">Working out the price…</p>}
        {quote.kind === "error" && <p className="notice notice--error">{quote.message}</p>}
        {quote.kind === "ready" && (
          <>
            <p className="price-total">
              <span>Total</span>
              <strong>{totalText(quote.quote.total)}</strong>
            </p>
            {hasFourClassRate && (
              <p className="muted">Each full group of 4 dates of a class is a bundle at the 4-class rate.</p>
            )}
          </>
        )}
        <p className="muted">
          For {name} ({email})
        </p>
        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={onCancel}>
            Go back
          </button>
          <button type="button" className="btn" onClick={onConfirm} disabled={quote.kind === "error"} autoFocus>
            Yes, register
          </button>
        </div>
      </div>
    </dialog>
  );
}
