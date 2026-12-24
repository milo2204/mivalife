import { useEffect, useRef, useState, type FormEvent } from "react";
import { erasePerson, lookupPerson } from "./adminApi";
import type { Erased, PersonData } from "./adminTypes";
import { money, shortInstant } from "./format";

interface PrivacyPanelProps {
  onError: (error: unknown) => string;
}

/**
 * The Privacy page (/admin.html#privacy, needs privacy.manage): answers GDPR requests. Look a person up by
 * email, download everything stored about them as a file to send them (right of access), or erase them
 * (right to be forgotten). The privacy policy promises an answer within one month.
 */
export default function PrivacyPanel({ onError }: PrivacyPanelProps) {
  const [email, setEmail] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [found, setFound] = useState<PersonData | null>(null);
  const [erasing, setErasing] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  async function lookUp(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setNotice(null);
    setFound(null);
    try {
      setFound(await lookupPerson(email.trim()));
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(false);
    }
  }

  /** Saves the lookup as a JSON file, to attach to the reply to the person. */
  function download(data: PersonData) {
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `miva-life-data-${data.email.replace(/[^a-z0-9]+/gi, "-")}-${data.exportedAt.slice(0, 10)}.json`;
    link.click();
    URL.revokeObjectURL(url);
  }

  function erased(result: Erased, who: string) {
    setErasing(false);
    setFound(null);
    setEmail("");
    const done = [
      result.student &&
        `student record emptied (${result.bookingsKept} booking${result.bookingsKept === 1 ? "" : "s"} kept without their details` +
          (result.upcomingCancelled > 0 ? `, ${result.upcomingCancelled} upcoming cancelled` : "") +
          ")",
      result.messagesDeleted > 0 && `${result.messagesDeleted} message${result.messagesDeleted === 1 ? "" : "s"} deleted`,
      result.accountDeleted && "sign-in account deleted",
    ].filter(Boolean);
    setNotice(`Erased ${who}: ${done.join("; ")}.`);
  }

  const s = found?.student;
  return (
    <section className="admin-card">
      <div className="admin-card__head">
        <div>
          <h2>Privacy requests</h2>
          <p className="muted">
            When someone asks what we store about them, or asks to be forgotten, look them up by the email they used.
            The privacy policy promises an answer within one month.
          </p>
        </div>
      </div>

      <form className="form admin-form privacy-lookup" onSubmit={lookUp}>
        <label>
          Email
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            maxLength={200}
            autoComplete="off"
            spellCheck={false}
          />
        </label>
        <div className="admin-form__actions">
          <button type="submit" className="btn btn--small" disabled={busy}>
            {busy ? "Looking…" : "Look up"}
          </button>
        </div>
      </form>

      {error && <p className="notice notice--error">{error}</p>}
      {notice && <p className="notice notice--ok">{notice}</p>}

      {found && (
        <div className="privacy-result">
          <h3>What we store about {found.email}</h3>
          <dl className="privacy-result__list">
            <dt>Student record</dt>
            <dd>
              {s ? (
                <>
                  {s.firstName} {s.lastName}
                  {s.phone && `, ${s.phone}`}. Since {shortInstant(s.createdAt)}.{" "}
                  {s.privacyAcceptedAt
                    ? `Accepted the privacy policy (version ${s.privacyVersion}) on ${shortInstant(s.privacyAcceptedAt)}.`
                    : "No privacy policy acceptance saved (registered before it was asked)."}
                </>
              ) : (
                "None"
              )}
            </dd>
            <dt>Bookings</dt>
            <dd>{found.bookings.length === 0 ? "None" : found.bookings.length}</dd>
            <dt>Contact messages</dt>
            <dd>{found.messages.length === 0 ? "None" : found.messages.length}</dd>
            <dt>Sign-in account</dt>
            <dd>
              {found.account
                ? `${found.account.firstName} ${found.account.lastName}, ${found.account.type.toLowerCase()} · ${found.account.role}`
                : "None"}
            </dd>
          </dl>

          {found.bookings.length > 0 && (
            <table className="slot-table stack-table">
              <thead>
                <tr>
                  <th>Class</th>
                  <th>Date</th>
                  <th>Status</th>
                  <th>Price</th>
                  <th>Payment</th>
                </tr>
              </thead>
              <tbody>
                {found.bookings.map((b) => (
                  <tr key={b.id}>
                    <td className="stack-table__title">{b.className}</td>
                    <td data-label="Date">{shortInstant(b.classStartsAt)}</td>
                    <td data-label="Status">{b.status.toLowerCase()}</td>
                    <td data-label="Price">{b.price === null ? "-" : money(b.price)}</td>
                    <td data-label="Payment">
                      {b.paymentMethod ? b.paymentMethod.replace("_", " ").toLowerCase() : "-"}
                      {b.paymentStatus && b.paymentMethod ? `, ${b.paymentStatus.replace("_", " ").toLowerCase()}` : ""}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <div className="admin-form__actions">
            <button type="button" className="btn btn--small" onClick={() => download(found)}>
              Download data (JSON)
            </button>
            <button type="button" className="btn btn--small btn--danger" onClick={() => setErasing(true)}>
              Erase this person…
            </button>
          </div>
          <p className="muted privacy-result__hint">
            Send the downloaded file to the person to answer a request for their data. It has everything listed here,
            including their messages.
          </p>
        </div>
      )}

      {erasing && found && (
        <ErasePersonModal
          person={found}
          onErased={(result) => erased(result, found.email)}
          onCancel={() => setErasing(false)}
          onError={onError}
        />
      )}
    </section>
  );
}

interface ErasePersonModalProps {
  person: PersonData;
  onErased: (result: Erased) => void;
  onCancel: () => void;
  onError: (error: unknown) => string;
}

function ErasePersonModal({ person, onErased, onCancel, onError }: ErasePersonModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const now = Date.now();
  const upcoming = person.bookings.filter(
    (b) => new Date(b.classStartsAt).getTime() > now && (b.status === "BOOKED" || b.status === "WAITLISTED"),
  ).length;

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
      onErased(await erasePerson(person.email));
    } catch (e) {
      setError(onError(e));
      setBusy(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert payment-confirm"
      aria-labelledby="erase-person-title"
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
          <h3 id="erase-person-title">Erase {person.email}?</h3>
          <button type="button" className="modal__close" onClick={cancel} aria-label="Close">
            ×
          </button>
        </header>
        <p>This permanently forgets them. It can't be undone:</p>
        <ul>
          {person.student && (
            <li>
              Their name, email, phone and other details are removed from their student record. Their{" "}
              {person.bookings.length} booking{person.bookings.length === 1 ? "" : "s"} stay for the accounts, with
              amounts and payment status, as "Erased student #{person.student.id}".
            </li>
          )}
          {upcoming > 0 && (
            <li>
              <strong>
                {upcoming} upcoming class{upcoming === 1 ? " is" : "es are"} cancelled
              </strong>
              , freeing the spot{upcoming === 1 ? "" : "s"}. No email is sent.
            </li>
          )}
          {person.messages.length > 0 && (
            <li>
              Their {person.messages.length} contact message{person.messages.length === 1 ? " is" : "s are"} deleted.
            </li>
          )}
          {person.account && <li>Their sign-in account is deleted.</li>}
        </ul>
        <p className="muted">Download their data first if they also asked for a copy.</p>
        {error && <p className="notice notice--error">{error}</p>}
        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={cancel} disabled={busy} autoFocus>
            Cancel
          </button>
          <button type="button" className="btn btn--danger" onClick={confirm} disabled={busy}>
            {busy ? "Erasing…" : "Erase"}
          </button>
        </div>
      </div>
    </dialog>
  );
}
