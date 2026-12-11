import { useEffect, useRef, useState } from "react";
import { deleteClass, getClassUsage } from "./adminApi";
import type { AdminClass, ClassUsage } from "./adminTypes";

interface DeleteClassModalProps {
  danceClass: AdminClass;
  onDeleted: (deleted: ClassUsage) => void;
  onCancel: () => void;
  onError: (error: unknown) => string;
}

function plural(n: number, word: string) {
  return `${n} ${word}${n === 1 ? "" : "s"}`;
}

/**
 * Asks before deleting a class, showing how many registrations (and paid ones) go with it.
 * Deleting is permanent: the class, its weekly times, its dates and every booking for it.
 */
export default function DeleteClassModal({ danceClass, onDeleted, onCancel, onError }: DeleteClassModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [usage, setUsage] = useState<ClassUsage | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  useEffect(() => {
    getClassUsage(danceClass.id)
      .then(setUsage)
      .catch((e: unknown) => setError(onError(e)));
  }, [danceClass.id, onError]);

  function cancel() {
    if (!deleting) onCancel();
  }

  async function confirm() {
    setDeleting(true);
    setError(null);
    try {
      onDeleted(await deleteClass(danceClass.id));
    } catch (e) {
      setError(onError(e));
      setDeleting(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert payment-confirm"
      aria-labelledby="delete-class-title"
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
          <h3 id="delete-class-title">Delete {danceClass.name}?</h3>
          <button type="button" className="modal__close" onClick={cancel} aria-label="Close">
            ×
          </button>
        </header>

        <p>
          This permanently deletes the class, its weekly times, its dates and every registration for it.
        </p>

        {!usage && !error && <p className="muted">Checking registrations…</p>}
        {usage && (
          <p className="payment-confirm__email payment-confirm__email--not_verified">
            {usage.registrations === 0 ? (
              "No students have registered for this class."
            ) : (
              <>
                <strong>
                  {plural(usage.registrations, "registration")} ({usage.paid} paid)
                </strong>{" "}
                will be deleted, and the students' payment records for this class are lost. This can't be undone.
              </>
            )}
          </p>
        )}
        <p className="muted">To take it off the website but keep its history, use Hide instead.</p>

        {error && <p className="notice notice--error">{error}</p>}

        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={cancel} disabled={deleting} autoFocus>
            Cancel
          </button>
          <button type="button" className="btn btn--danger" onClick={confirm} disabled={!usage || deleting}>
            {deleting ? "Deleting…" : "Delete class"}
          </button>
        </div>
      </div>
    </dialog>
  );
}
