import { useEffect, useRef, useState, type ReactNode } from "react";

interface DeleteRegistrationModalProps {
  title: string;
  /** what will be deleted */
  children: ReactNode;
  confirmLabel: string;
  /** does the delete; a thrown error is shown in the modal */
  onConfirm: () => Promise<void>;
  onCancel: () => void;
}

/** Asks before deleting a student's registration, or a student. Deleting can't be undone. */
export default function DeleteRegistrationModal({
  title,
  children,
  confirmLabel,
  onConfirm,
  onCancel,
}: DeleteRegistrationModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  function cancel() {
    if (!busy) onCancel();
  }

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      await onConfirm();
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong.");
      setBusy(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert payment-confirm"
      aria-labelledby="delete-registration-title"
      onCancel={(event) => {
        event.preventDefault(); // Esc
        cancel();
      }}
      onClick={(event) => {
        if (event.target === dialogRef.current) cancel(); // click on the backdrop
      }}
    >
      <div className="modal__panel">
        <header className="modal__head">
          <h3 id="delete-registration-title">{title}</h3>
          <button type="button" className="modal__close" onClick={cancel} aria-label="Close">
            ×
          </button>
        </header>

        {children}
        <p className="payment-confirm__email payment-confirm__email--not_verified">
          This can't be undone. No email is sent to the student.
        </p>

        {error && <p className="notice notice--error">{error}</p>}

        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={cancel} disabled={busy} autoFocus>
            Cancel
          </button>
          <button type="button" className="btn btn--danger" onClick={() => void confirm()} disabled={busy}>
            {busy ? "Deleting…" : confirmLabel}
          </button>
        </div>
      </div>
    </dialog>
  );
}
