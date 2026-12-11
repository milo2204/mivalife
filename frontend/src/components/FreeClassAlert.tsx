import { useEffect, useRef } from "react";

interface FreeClassAlertProps {
  className: string;
  /** the server's explanation */
  message: string;
  onContinue: () => void;
  onCancel: () => void;
}

/**
 * Shown on the payment page when the student's email already has a booking for a picked class,
 * so their free first class of it can no longer be used. They can still register (as a paid class).
 */
export default function FreeClassAlert({ className, message, onContinue, onCancel }: FreeClassAlertProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
    return () => dialog?.close();
  }, []);

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert"
      role="alertdialog"
      aria-labelledby="free-class-title"
      aria-describedby="free-class-message"
      onCancel={(event) => {
        event.preventDefault();
        event.stopPropagation(); // Escape closes only this alert
        onCancel();
      }}
    >
      <div className="modal__panel">
        <h3 id="free-class-title">Free class already used</h3>
        <p id="free-class-message">{message}</p>
        <p className="muted">
          You can still register for {className}; those dates are charged at the class price (or the 4-class
          rate when you book 4 or more of them).
        </p>
        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={onCancel}>
            Cancel
          </button>
          <button type="button" className="btn" onClick={onContinue} autoFocus>
            Continue registering
          </button>
        </div>
      </div>
    </dialog>
  );
}
