import { useEffect, useState, type ChangeEvent, type FormEvent } from "react";
import { ApiError, getQuote, registerForClass, registerMixed } from "../api";
import { money } from "../pricing";
import { useLang, type Dictionary } from "../i18n";
import FreeClassAlert from "../components/FreeClassAlert";
import Footer from "../components/Footer";
import Header from "../components/Header";
import type { PaymentMethod, Quote } from "../types";
import { clearPending, loadPending, saveRegistration } from "./saved";
import SummaryColumns from "./SummaryColumns";

/** backend: Registrations.FREE_CLASS_USED */
const FREE_CLASS_USED = "FREE_CLASS_USED";

/** The two ways to pay, with their words in the page's language (i18n.tsx, payment). */
function methods(t: Dictionary): { value: PaymentMethod; label: string; description: string }[] {
  return [
    { value: "IN_PERSON", label: t.payment.inPerson, description: t.payment.inPersonText },
    { value: "ZELLE", label: t.payment.zelle, description: t.payment.zelleText },
  ];
}

/** Receipt images the server accepts (it checks the file's bytes too): backend ReceiptFile. */
const RECEIPT_TYPES = ["image/png", "image/jpeg", "image/webp", "image/heic", "image/heif"];
const RECEIPT_MAX_BYTES = 5 * 1024 * 1024;

/** Why this file can't be the receipt (its message: i18n.tsx, payment), or null when it's fine. */
function receiptProblem(file: File): "type" | "size" | null {
  const heic = /\.(heic|heif)$/i.test(file.name); // some browsers give HEIC photos no type
  if (!RECEIPT_TYPES.includes(file.type) && !heic) return "type";
  if (file.size > RECEIPT_MAX_BYTES) return "size";
  return null;
}

// message null = our own generic one, in the page's language
type QuoteState = { kind: "loading" } | { kind: "ready"; quote: Quote } | { kind: "error"; message: string | null };

type SubmitState =
  | { kind: "idle" }
  | { kind: "sending" }
  | { kind: "error"; message: string | null }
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
  const { t, lang } = useLang();
  const [pending] = useState(loadPending);
  const [quote, setQuote] = useState<QuoteState>({ kind: "loading" });
  const [method, setMethod] = useState<PaymentMethod | null>(null);
  const [submit, setSubmit] = useState<SubmitState>({ kind: "idle" });
  // The Zelle receipt image: kept only in this page until the student completes the registration
  const [receipt, setReceipt] = useState<File | null>(null);
  const [receiptError, setReceiptError] = useState<"type" | "size" | null>(null);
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
        setQuote({ kind: "error", message: error instanceof Error ? error.message : null });
      });
    return () => {
      cancelled = true;
    };
    // lang: the class names come from the server in the chosen language
  }, [pending, lang]);

  if (!pending) {
    return (
      <>
        <Header base="/" />
        <main className="container summary summary--empty">
          <h1>{t.payment.emptyTitle}</h1>
          <p className="muted">{t.payment.emptyText}</p>
          <a className="btn" href="/#classes">
            {t.payment.seeClasses}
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
      privacyAccepted: pending.privacyAccepted === true,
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
      setSubmit({ kind: "error", message: error instanceof Error ? error.message : null });
    }
  }

  return (
    <>
      <Header base="/" />
      <main className="container summary">
        <header className="summary__head">
          <p className="notice notice--step">{t.payment.step}</p>
          <h1>{t.payment.title}</h1>
          <p className="muted">{t.payment.forWho(name, pending.email)}</p>
        </header>

        {quote.kind === "loading" && <p className="muted">{t.payment.working}</p>}
        {quote.kind === "error" && <p className="notice notice--error">{quote.message ?? t.payment.priceError}</p>}
        <form className="summary__panel payment" onSubmit={complete} aria-labelledby="payment-title">
                  <h2 id="payment-title">{t.payment.method}</h2>
                  {nothingToPay ? (
                    <p>{t.payment.nothingToPay}</p>
                  ) : (
                    <fieldset className="payment__methods">
                      <legend className="visually-hidden">{t.payment.howPay}</legend>
                      {methods(t).map((m) => (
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
                        <h3>{t.payment.inPersonTitle}</h3>
                        {/* Same words, in the confirmation email: backend RegistrationMailer.IN_PERSON_REMINDER */}
                        <p className="in-person__note">
                          {t.payment.inPersonNoteBefore}
                          <span className="in-person-note-alert">
                            <strong>{t.payment.inPersonNoteStrong}</strong>
                          </span>
                          {t.payment.inPersonNoteAfter}
                        </p>
                      </div>
                    </div>
                  )}

                  {zelle && (
                    <div className="zelle">
                      <img
                        className="zelle__qr"
                        src="/MIVA_ZELLE_QR.png"
                        alt={t.payment.qrAlt}
                        width={220}
                        height={222}
                      />
                      <div className="zelle__steps">
                        <h3>{t.payment.zelleTitle}</h3>
                        <ol>
                          <li>
                            {t.payment.scanBefore}
                            <strong>{total === null ? t.payment.theTotal : money(total)}</strong>
                            {t.payment.scanAfter}
                            <ul>
                              <li>{t.payment.noScan}</li>
                            </ul>
                          </li>
                          <li>{t.payment.memo}</li>
                          <li>{t.payment.screenshot}</li>
                          <li>{t.payment.upload}</li>
                        </ol>
                        <label className="zelle__upload">
                          <span>
                            {t.payment.receipt} <span className="muted">{t.payment.receiptHint}</span>
                          </span>
                          <input
                            type="file"
                            name="receipt"
                            accept="image/png,image/jpeg,image/webp,image/heic,image/heif,.heic,.heif"
                            onChange={chooseReceipt}
                            required
                          />
                        </label>
                        {receiptError && (
                          <p className="notice notice--error">
                            {receiptError === "type" ? t.payment.receiptType : t.payment.receiptSize}
                          </p>
                        )}
                        {receipt && (
                          <div className="zelle__receipt">
                            {preview && <img src={preview} alt={t.payment.receiptAlt} />}
                            <span className="notice notice--ok">{receipt.name}</span>
                          </div>
                        )}
                      </div>
                    </div>
                  )}

                  {submit.kind === "error" && (
                    <p className="notice notice--error">
                      {submit.message ?? t.payment.tryAgain} <a href="/#classes">{t.payment.otherDates}</a>
                    </p>
                  )}

                  <div className="payment__actions">
                    <a className="btn btn--ghost" href="/#classes">
                      {t.payment.back}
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
                      {submit.kind === "sending" ? t.payment.registering : t.payment.complete}
                    </button>
                  </div>
                </form>
                <br/>
        {quote.kind === "ready" && <SummaryColumns dates={quote.quote.dates} total={quote.quote.total} />}


      </main>
      <Footer base="/" />

      {submit.kind === "freeClassUsed" && (
        <FreeClassAlert
          message={submit.message}
          onContinue={() => void send(true)}
          onCancel={() => setSubmit({ kind: "idle" })}
        />
      )}
    </>
  );
}
