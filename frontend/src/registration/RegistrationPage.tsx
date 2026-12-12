import Footer from "../components/Footer";
import Header from "../components/Header";
import { money } from "../pricing";
import { useLang } from "../i18n";
import { loadRegistration } from "./saved";
import SummaryColumns from "./SummaryColumns";

/**
 * registration.html: shown once the student has chosen how to pay and is registered.
 * Left: the classes booked. Right: what they cost (bundles of 4 with subtotals, total at the bottom).
 */
export default function RegistrationPage() {
  const { t } = useLang();
  const saved = loadRegistration();

  if (!saved) {
    return (
      <>
        <Header base="/" />
        <main className="container summary summary--empty">
          <h1>{t.registration.emptyTitle}</h1>
          <p className="muted">{t.registration.emptyText}</p>
          <a className="btn" href="/#classes">
            {t.registration.seeClasses}
          </a>
        </main>
        <Footer base="/" />
      </>
    );
  }

  const { result, name, email } = saved;

  return (
    <>
      <Header base="/" />
      <main className="container summary">
        <header className="summary__head">
          <p className="notice notice--ok">{t.registration.processing}</p>
          <h1>{t.registration.title}</h1>
          {result.paymentMethod === "ZELLE" ? (
            <p className="muted">{t.registration.zelleReceived(email)}</p>
          ) : (
            <p className="muted">{t.registration.inPersonReceived(name, email)}</p>
          )}
        </header>

        {/* The payment message first, above the classes and cost */}
        {result.paymentMethod && (
          <section className="summary__panel payment-done" aria-labelledby="payment-done-title">
            <h2 id="payment-done-title">{t.registration.payment}</h2>
            {result.paymentMethod === "IN_PERSON" ? (
              <p>
                <strong>{t.registration.inPerson}</strong>{" "}
                {t.registration.payAtStudio(result.total === null ? null : money(result.total))}
              </p>
            ) : (
              <p>
                <strong>{t.registration.zelle}</strong>{" "}
                {result.receiptReceived ? t.registration.zelleVerify : t.registration.zelleConfirm}
              </p>
            )}
          </section>
        )}

        <SummaryColumns dates={result.dates} total={result.total} />

        <p className="summary__back">
          <a className="btn btn--ghost" href="/#classes">
            {t.registration.back}
          </a>
        </p>
      </main>
      <Footer base="/" />
    </>
  );
}
