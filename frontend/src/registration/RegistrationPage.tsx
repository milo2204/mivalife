import Footer from "../components/Footer";
import Header from "../components/Header";
import { money } from "../pricing";
import { loadRegistration } from "./saved";
import SummaryColumns from "./SummaryColumns";

/**
 * registration.html: shown once the student has chosen how to pay and is registered.
 * Left: the classes booked. Right: what they cost (bundles of 4 with subtotals, total at the bottom).
 */
export default function RegistrationPage() {
  const saved = loadRegistration();

  if (!saved) {
    return (
      <>
        <Header base="/" />
        <main className="container summary summary--empty">
          <h1>No registration to show</h1>
          <p className="muted">Pick your classes on the home page to register.</p>
          <a className="btn" href="/#classes">
            See the classes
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
          <p className="notice notice--ok">You're registration is being processed!</p>
          <h1>Thank you for your registration.</h1>
          {result.paymentMethod === "ZELLE" ? (
            <p className="muted">
              We have received your registration. Your receipt is on the way to {email}.
            </p>
          ) : (
            <p className="muted">
              For {name}. A confirmation is on its way to {email}. See you at the studio. Please arrive 10
              minutes early.
            </p>
          )}
        </header>

        {/* The payment message first, above the classes and cost */}
        {result.paymentMethod && (
          <section className="summary__panel payment-done" aria-labelledby="payment-done-title">
            <h2 id="payment-done-title">Payment</h2>
            {result.paymentMethod === "IN_PERSON" ? (
              <p>
                <strong>In person.</strong> Please pay{result.total === null ? "" : ` ${money(result.total)}`} at the
                studio before your first class.
              </p>
            ) : (
              <p>
                <strong>Paid through Zelle.</strong>{" "}
                {result.receiptReceived
                  ? "We will send an email to your inbox when we have verified your payment."
                  : "The studio will confirm your payment."}
              </p>
            )}
          </section>
        )}

        <SummaryColumns dates={result.dates} total={result.total} />

        <p className="summary__back">
          <a className="btn btn--ghost" href="/#classes">
            Back to classes
          </a>
        </p>
      </main>
      <Footer base="/" />
    </>
  );
}
