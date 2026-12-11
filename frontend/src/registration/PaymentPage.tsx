import { useEffect, useState, type ChangeEvent, type FormEvent } from "react";
import { ApiError, getQuote, registerForClass, registerMixed } from "../api";
import { money } from "../pricing";
import FreeClassAlert from "../components/FreeClassAlert";
import Footer from "../components/Footer";
import Header from "../components/Header";
import type { PaymentMethod, Quote } from "../types";
import { clearPending, loadPending, saveRegistration } from "./saved";
import SummaryColumns from "./SummaryColumns";

/** backend: Registrations.FREE_CLASS_USED */
const FREE_CLASS_USED = "FREE_CLASS_USED";

const METHODS: { value: PaymentMethod; label: string; description: string }[] = [
  { value: "IN_PERSON", label: "In person", description: "Pay at the studio before your first class." },
  {
    value: "ZELLE",
    label: "Pay through Zelle",
    description: "Scan our QR code, pay now, and upload your receipt.",
  },
];

/** Receipt images the server accepts (it checks the file's bytes too): backend ReceiptFile. */
const RECEIPT_TYPES = ["image/png", "image/jpeg", "image/webp", "image/heic", "image/heif"];
const RECEIPT_MAX_BYTES = 5 * 1024 * 1024;

/** Why this file can't be the receipt, or null when it's fine. */
function receiptProblem(file: File): string | null {
  const heic = /\.(heic|heif)$/i.test(file.name); // some browsers give HEIC photos no type
  if (!RECEIPT_TYPES.includes(file.type) && !heic) {
    return "Please choose an image of the receipt (PNG, JPEG, WEBP or HEIC).";
  }
  if (file.size > RECEIPT_MAX_BYTES) {
    return "That image is bigger than 5 MB. Please choose a smaller one (a screenshot works well).";
  }
  return null;
}

type QuoteState = { kind: "loading" } | { kind: "ready"; quote: Quote } | { kind: "error"; message: string };

type SubmitState =
  | { kind: "idle" }
  | { kind: "sending" }
  | { kind: "error"; message: string }
  // the email already used its free first class of a picked class: ask before registering as paid
  | { kind: "freeClassUsed"; message: string };

/**
 * payment.html: opened by "Yes, register". Same two columns as the registration summary (classes on
 * the left, cost on the right), then the student chooses how to pay. With Zelle they scan the studio's
 * QR code (public/MIVA_ZELLE_QR.png), pay, and upload the receipt image, which stays in this page until
 * they complete; the server emails it to the studio and never saves it. Completing books the classes,
 * emails a confirmation to the student, and opens registration.html.
 */
export default function PaymentPage() {
  const [pending] = useState(loadPending);
  const [quote, setQuote] = useState<QuoteState>({ kind: "loading" });
  const [method, setMethod] = useState<PaymentMethod | null>(null);
  const [submit, setSubmit] = useState<SubmitState>({ kind: "idle" });
  // The Zelle receipt image: kept only in this page until the student completes the registration
  const [receipt, setReceipt] = useState<File | null>(null);
  const [receiptError, setReceiptError] = useState<string | null>(null);
  const [preview, setPreview] = useState<string | null>(null);

  // A thumbnail of the chosen receipt (freed when it changes or the page closes)
  useEffect(() => {
    if (!receipt) {
      setPreview(null);
      return;
    }
    const url = URL.createObjectURL(receipt);
    setPreview(url);
    return () => URL.revokeObjectURL(url);
  }, [receipt]);

  useEffect(() => {
    if (!pending) return;
    let cancelled = false;
    getQuote({ picks: pending.picks, email: pending.email })
      .then((q) => {
        if (!cancelled) setQuote({ kind: "ready", quote: q });
      })
      .catch((error: unknown) => {
        if (cancelled) return;
        const message = error instanceof Error ? error.message : "Couldn't work out the price. Please try again.";
        setQuote({ kind: "error", message });
      });
    return () => {
      cancelled = true;
    };
  }, [pending]);

  if (!pending) {
    return (
      <>
        <Header base="/" />
        <main className="container summary summary--empty">
          <h1>Nothing to pay for yet</h1>
          <p className="muted">Pick your classes on the home page to register.</p>
          <a className="btn" href="/#classes">
            See the classes
          </a>
        </main>
        <Footer base="/" />
      </>
    );
  }

  const nothingToPay = quote.kind === "ready" && quote.quote.total === 0;
  const name = `${pending.firstName} ${pending.lastName}`;
  const zelle = !nothingToPay && method === "ZELLE";
  const inPerson = !nothingToPay && method === "IN_PERSON";
  const total = quote.kind === "ready" ? quote.quote.total : null;

  function chooseReceipt(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0] ?? null;
    if (!file) {
      setReceipt(null);
      setReceiptError(null);
      return;
    }
    const problem = receiptProblem(file);
    setReceiptError(problem);
    setReceipt(problem ? null : file);
    if (problem) event.target.value = ""; // so choosing the same file again re-checks it
  }

  function complete(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void send(false);
  }

  /** paidOk: the student confirmed they know their free first class of the class(es) is used */
  async function send(paidOk: boolean) {
    if (!pending) return;
    setSubmit({ kind: "sending" });
    const registration = {
      picks: pending.picks,
      firstName: pending.firstName,
      lastName: pending.lastName,
      email: pending.email,
      phone: pending.phone,
      paidOk,
      paymentMethod: nothingToPay ? null : method,
    };
    const receiptToSend = zelle ? receipt : null;
    try {
      const result =
        pending.classId === null
          ? await registerMixed(registration, receiptToSend)
          : await registerForClass(pending.classId, registration, receiptToSend);
      saveRegistration({ result, name, email: pending.email });
      clearPending();
      // replace: the browser's Back button shouldn't return to a payment page that's already done
      window.location.replace("/registration.html");
    } catch (error) {
      if (error instanceof ApiError && error.code === FREE_CLASS_USED) {
        setSubmit({ kind: "freeClassUsed", message: error.message });
        return;
      }
      const message = error instanceof Error ? error.message : "Something went wrong. Please try again.";
      setSubmit({ kind: "error", message });
    }
  }

  return (
    <>
      <Header base="/" />
      <main className="container summary">
        <header className="summary__head">
          <p className="notice notice--step">Almost done</p>
          <h1>Choose how to pay</h1>
          <p className="muted">
            For {name} ({pending.email}). Your classes are booked once you complete your registration.
          </p>
        </header>

        {quote.kind === "loading" && <p className="muted">Working out the price…</p>}
        {quote.kind === "error" && <p className="notice notice--error">{quote.message}</p>}
        {quote.kind === "ready" && <SummaryColumns dates={quote.quote.dates} total={quote.quote.total} />}

        <form className="summary__panel payment" onSubmit={complete} aria-labelledby="payment-title">
          <h2 id="payment-title">Payment method</h2>
          {nothingToPay ? (
            <p>Nothing to pay: these are free first classes.</p>
          ) : (
            <fieldset className="payment__methods">
              <legend className="visually-hidden">How will you pay?</legend>
              {METHODS.map((m) => (
                <label key={m.value} className={method === m.value ? "payment__method payment__method--on" : "payment__method"}>
                  <input
                    type="radio"
                    name="paymentMethod"
                    value={m.value}
                    checked={method === m.value}
                    onChange={() => setMethod(m.value)}
                    required
                  />
                  <span>
                    <strong>{m.label}</strong>
                    <span className="muted">{m.description}</span>
                  </span>
                </label>
              ))}
            </fieldset>
          )}

          {inPerson && (
            <div className="zelle in-person">
              <div className="zelle__steps">
                <h3>Pay in person</h3>
                {/* Same words, in the confirmation email: backend RegistrationMailer.IN_PERSON_REMINDER */}
                <p className="in-person__note">
                  When selecting in-person payment, <span className="in-person-note-alert"><strong>your reservation is subject to availability</strong></span>, as spots are
                  confirmed in the order payments are received.
                </p>
              </div>
            </div>
          )}

          {zelle && (
            <div className="zelle">
              <img
                className="zelle__qr"
                src="/MIVA_ZELLE_QR.png"
                alt="MIVA LIFE Zelle QR code"
                width={220}
                height={222}
              />
              <div className="zelle__steps">
                <h3>Pay through Zelle</h3>
                <ol>
                  <li>
                    Scan this QR code with your bank's app and send{" "}
                    <strong>{total === null ? "the total" : money(total)}</strong> to MIVA LIFE through Zelle.
                    <ul>
                        <li>If you can't scan the QR code just use the identifier MIVALIFE. The company name should appear as MIVA LIFE LLC.</li>
                    </ul>
                  </li>
                  <li>Add a memo with your name to the payment.</li>
                  <li>When the payment is done, take a screenshot or photo of the receipt.</li>
                  <li>Upload it below, then complete your registration.</li>
                </ol>
                <label className="zelle__upload">
                  <span>
                    Zelle receipt <span className="muted">(PNG, JPEG, WEBP or HEIC, up to 5 MB)</span>
                  </span>
                  <input
                    type="file"
                    name="receipt"
                    accept="image/png,image/jpeg,image/webp,image/heic,image/heif,.heic,.heif"
                    onChange={chooseReceipt}
                    required
                  />
                </label>
                {receiptError && <p className="notice notice--error">{receiptError}</p>}
                {receipt && (
                  <div className="zelle__receipt">
                    {preview && <img src={preview} alt="Your Zelle receipt" />}
                    <span className="notice notice--ok">{receipt.name}</span>
                  </div>
                )}
              </div>
            </div>
          )}

          {submit.kind === "error" && (
            <p className="notice notice--error">
              {submit.message}{" "}
              <a href="/#classes">Pick other dates</a>
            </p>
          )}

          <div className="payment__actions">
            <a className="btn btn--ghost" href="/#classes">
              Back to classes
            </a>
            <button
              type="submit"
              className="btn"
              disabled={
                quote.kind !== "ready" ||
                submit.kind === "sending" ||
                (!nothingToPay && method === null) ||
                (zelle && receipt === null)
              }
            >
              {submit.kind === "sending" ? "Registering…" : "Complete registration"}
            </button>
          </div>
        </form>
      </main>
      <Footer base="/" />

      {submit.kind === "freeClassUsed" && (
        <FreeClassAlert
          className="these classes"
          message={submit.message}
          onContinue={() => void send(true)}
          onCancel={() => setSubmit({ kind: "idle" })}
        />
      )}
    </>
  );
}
