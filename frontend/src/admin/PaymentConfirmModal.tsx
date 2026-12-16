import { useEffect, useRef } from "react";
import type { PaymentStatus, RegisteredBooking, RegisteredStudent } from "./adminTypes";
import { shortDay } from "./format";

/** What the admin is about to mark: a student's class, or a whole 4-class bundle. */
export interface PaymentChange {
  student: RegisteredStudent;
  /** class name, e.g. "Bachata" */
  className: string;
  bundle: boolean;
  /** the bookings that will be marked, soonest first */
  bookings: RegisteredBooking[];
  /** "$64.00", "Free" or "To be confirmed" */
  price: string;
  /** how the student chose to pay */
  payment: string;
  next: PaymentStatus;
}

interface PaymentConfirmModalProps {
  change: PaymentChange;
  onConfirm: () => void;
  onCancel: () => void;
}

const TITLE: Record<PaymentStatus, string> = {
  VERIFIED: "Mark as paid?",
  NOT_VERIFIED: "Mark as not paid?",
  PENDING: "Undo the payment check?",
};

const CONFIRM: Record<PaymentStatus, string> = {
  VERIFIED: "Mark paid and email",
  NOT_VERIFIED: "Mark not paid and email",
  PENDING: "Mark not checked",
};

/** Asks before a Paid / Not paid change, showing what will be marked and which email goes out. */
export default function PaymentConfirmModal({ change, onConfirm, onCancel }: PaymentConfirmModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const { student, next } = change;

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert payment-confirm"
      aria-labelledby="payment-confirm-title"
      onCancel={(event) => {
        event.preventDefault(); // Esc
        onCancel();
      }}
      onClick={(event) => {
        if (event.target === dialogRef.current) onCancel(); // click on the backdrop
      }}
    >
      <div className="modal__panel">
        <header className="modal__head">
          <h3 id="payment-confirm-title">{TITLE[next]}</h3>
          <button type="button" className="modal__close" onClick={onCancel} aria-label="Close">
            ×
          </button>
        </header>

        <dl className="payment-confirm__details">
          <div>
            <dt>Student</dt>
            <dd>
              {student.name}
              <div className="muted">{student.email}</div>
            </dd>
          </div>
          <div>
            <dt>{change.bundle ? "Bundle" : "Class"}</dt>
            <dd>
              {change.className}
              {change.bundle && <span className="bundle-tag">4-class bundle</span>}
              <ul className="bundle-dates">
                {change.bookings.map((b) => (
                  <li key={b.id}>
                    {new Set(change.bookings.map((x) => x.className)).size > 1 && `${b.className} · `}
                    {shortDay(b.date)} · {b.time}
                  </li>
                ))}
              </ul>
            </dd>
          </div>
          <div>
            <dt>Amount</dt>
            <dd>{change.price}</dd>
          </div>
          <div>
            <dt>Payment</dt>
            <dd>{change.payment}</dd>
          </div>
        </dl>

        <p className={`payment-confirm__email payment-confirm__email--${next.toLowerCase()}`}>
          {next === "VERIFIED" &&
            `We'll email ${student.email} that the studio verified their payment` +
              (change.bundle ? " for all 4 classes of the bundle." : ".")}
          {next === "NOT_VERIFIED" &&
            `We'll email ${student.email} that we could not verify their payment and that they need to pay.`}
          {next === "PENDING" && "This goes back to “not checked”. No email is sent."}
        </p>

        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={onCancel}>
            Cancel
          </button>
          <button type="button" className="btn" onClick={onConfirm} autoFocus>
            {CONFIRM[next]}
          </button>
        </div>
      </div>
    </dialog>
  );
}
