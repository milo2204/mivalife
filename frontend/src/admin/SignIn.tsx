import { useState, type FormEvent } from "react";
import { signIn } from "./adminApi";
import type { UserInfo } from "./adminTypes";

interface SignInProps {
  notice?: string;
  onSignedIn: (user: UserInfo) => void;
}

export default function SignIn({ notice, onSignedIn }: SignInProps) {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const session = await signIn(email, password);
      if (session.user) onSignedIn(session.user);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong.");
      setPassword("");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="admin-signin">
      <form className="admin-card form admin-signin__form" onSubmit={submit}>
        <h1>MIVA LIFE admin</h1>
        {notice && <p className="notice">{notice}</p>}
        <label className="form__full">
          Email
          <input
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            autoComplete="username"
            autoFocus
          />
        </label>
        <label className="form__full">
          Password
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            required
            autoComplete="current-password"
          />
        </label>
        <div className="form__full">
          <button type="submit" className="btn" disabled={busy}>
            {busy ? "Signing in…" : "Sign in"}
          </button>
        </div>
        {error && <p className="notice notice--error form__full">{error}</p>}
      </form>
    </div>
  );
}
