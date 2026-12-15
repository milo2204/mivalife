import { useEffect, useState, type FormEvent } from "react";
import { ApiError, checkPasswordLink, setPasswordWithLink, type PasswordLinkInfo } from "../api";
import Footer from "../components/Footer";
import Header from "../components/Header";

/** Same rules as the server (AdminBootstrap.passwordProblem) */
const MIN_LENGTH = 12;
const MAX_BYTES = 72;

function passwordProblem(password: string): string | null {
  if (password.length < MIN_LENGTH) return `Use at least ${MIN_LENGTH} characters.`;
  if (new TextEncoder().encode(password).length > MAX_BYTES) return `Use at most ${MAX_BYTES} characters.`;
  return null;
}

type State =
  | { kind: "checking" }
  | { kind: "invalid"; message: string }
  | { kind: "ready"; info: PasswordLinkInfo }
  | { kind: "done"; email: string };

/** The token from the link (?token=...), read once. The address bar is then cleaned so it doesn't linger. */
function takeToken(): string {
  const params = new URLSearchParams(window.location.search);
  const token = params.get("token") ?? "";
  if (token) window.history.replaceState(null, "", window.location.pathname);
  return token;
}

/**
 * reset-password.html: opened from the "set your password" email (sent when an admin adds a user, or with
 * "Send password link" on the Users page). The link works once, for 15 minutes.
 */
export default function ResetPasswordPage() {
  const [token] = useState(takeToken);
  const [state, setState] = useState<State>({ kind: "checking" });
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [problem, setProblem] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!token) {
      setState({ kind: "invalid", message: "This page needs the link from your email. Open the link again." });
      return;
    }
    checkPasswordLink(token)
      .then((info) => setState({ kind: "ready", info }))
      .catch((e: unknown) =>
        setState({ kind: "invalid", message: e instanceof Error ? e.message : "Something went wrong." }),
      );
  }, [token]);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (state.kind !== "ready") return;
    const tooWeak = passwordProblem(password);
    if (tooWeak) return setProblem(tooWeak);
    if (password !== confirm) return setProblem("The two passwords don't match.");
    setProblem(null);
    setSaving(true);
    try {
      await setPasswordWithLink(token, password);
      setState({ kind: "done", email: state.info.email });
    } catch (e) {
      if (e instanceof ApiError && e.status === 410) {
        setState({ kind: "invalid", message: e.message });
      } else {
        setProblem(e instanceof Error ? e.message : "Something went wrong. Please try again.");
      }
      setSaving(false);
    }
  }

  return (
    <>
      <Header base="/" />
      <main className="container reset">
        <section className="reset__card">
          {state.kind === "checking" && <p className="muted">Checking your link…</p>}

          {state.kind === "invalid" && (
            <>
              <h1>This link doesn't work</h1>
              <p className="notice notice--error">{state.message}</p>
              <p className="muted">
                Links work once, for 15 minutes. Ask the studio for a new one, then use it right away.
              </p>
            </>
          )}

          {state.kind === "ready" && (
            <>
              <p className="eyebrow">Your account</p>
              <h1>Choose your password</h1>
              <p className="muted">
                Hi {state.info.firstName}, set the password for <strong>{state.info.email}</strong>. This link works
                until{" "}
                {new Date(state.info.expiresAt).toLocaleTimeString("en-US", { hour: "numeric", minute: "2-digit" })}.
              </p>
              <form className="form reset__form" onSubmit={submit} noValidate>
                {/* For password managers: the account this password belongs to */}
                <input type="email" name="username" value={state.info.email} autoComplete="username" readOnly hidden />
                <label>
                  <span>
                    New password <span className="muted">(at least {MIN_LENGTH} characters)</span>
                  </span>
                  <input
                    type="password"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    autoComplete="new-password"
                    required
                    maxLength={MAX_BYTES}
                    autoFocus
                    aria-invalid={problem !== null}
                    aria-describedby={problem ? "reset-problem" : undefined}
                  />
                </label>
                <label>
                  Type it again
                  <input
                    type="password"
                    value={confirm}
                    onChange={(e) => setConfirm(e.target.value)}
                    autoComplete="new-password"
                    required
                    maxLength={MAX_BYTES}
                    aria-invalid={problem !== null}
                  />
                </label>
                {problem && (
                  <p id="reset-problem" className="form__full form__error" role="alert">
                    {problem}
                  </p>
                )}
                <div className="form__full form__footer">
                  <button type="submit" className="btn" disabled={saving}>
                    {saving ? "Saving…" : "Set my password"}
                  </button>
                </div>
              </form>
            </>
          )}

          {state.kind === "done" && (
            <>
              <h1>Your password is set</h1>
              <p className="notice notice--ok">
                You can now sign in as <strong>{state.email}</strong> with your new password.
              </p>
              <a className="btn" href="/admin.html">
                Sign in
              </a>
            </>
          )}
        </section>
      </main>
      <Footer base="/" />
    </>
  );
}
