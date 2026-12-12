import { useEffect, useRef } from "react";
import { useLang } from "../i18n";

interface FreeClassAlertProps {
  /** the server's explanation (in the page's language) */
  message: string;
  onContinue: () => void;
  onCancel: () => void;
}

/**
 * Shown on the payment page when the student's email already has a booking for a picked class,
 * so their free first class of it can no longer be used. They can still register (as a paid class).
 */
export default function FreeClassAlert({ message, onContinue, onCancel }: FreeClassAlertProps) {
  const { t } = useLang();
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
        <h3 id="free-class-title">{t.freeClass.title}</h3>
        <p id="free-class-message">{message}</p>
        <p className="muted">{t.freeClass.text}</p>
        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={onCancel}>
            {t.freeClass.cancel}
          </button>
          <button type="button" className="btn" onClick={onContinue} autoFocus>
            {t.freeClass.continue}
          </button>
        </div>
      </div>
    </dialog>
  );
}
