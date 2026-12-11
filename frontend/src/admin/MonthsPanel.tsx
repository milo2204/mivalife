import { useEffect, useState } from "react";
import { closeMonth, getMonths, openMonth } from "./adminApi";
import type { MonthStatus } from "./adminTypes";
import { monthName, shortInstant } from "./format";

interface MonthsPanelProps {
  onError: (error: unknown) => string;
}

/** Which months students can register for. Closed months show no dates on the website. */
export default function MonthsPanel({ onError }: MonthsPanelProps) {
  const [months, setMonths] = useState<MonthStatus[] | null>(null);
  const [busyMonth, setBusyMonth] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [other, setOther] = useState("");

  useEffect(() => {
    getMonths()
      .then(setMonths)
      .catch((e: unknown) => setError(onError(e)));
  }, [onError]);

  async function change(month: string, open: boolean) {
    if (!open && !window.confirm(`Close ${monthName(month)}? Students won't be able to register for it. Bookings already made stay.`)) {
      return;
    }
    setBusyMonth(month);
    setError(null);
    try {
      setMonths(await (open ? openMonth(month) : closeMonth(month)));
      if (open) setOther("");
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusyMonth(null);
    }
  }

  return (
    <section className="admin-card">
      <div className="admin-card__head">
        <div>
          <h2>Registration months</h2>
          <p className="muted">
            Students can only register for dates in an open month. Closing a month stops new registrations; existing
            bookings stay.
          </p>
        </div>
      </div>

      {error && <p className="notice notice--error">{error}</p>}
      {!months && !error && <p className="muted">Loading…</p>}

      {months && (
        <ul className="months">
          {months.map((m) => (
            <li key={m.month} className={m.open ? "month month--open" : "month"}>
              <div>
                <strong>{monthName(m.month)}</strong>
                <span className="month__status">
                  {m.open
                    ? `Open${m.openedAt ? ` since ${shortInstant(m.openedAt)}` : ""}${m.openedBy ? ` by ${m.openedBy}` : ""}`
                    : "Closed"}
                </span>
              </div>
              <button
                type="button"
                className={m.open ? "btn btn--ghost btn--small" : "btn btn--small"}
                disabled={busyMonth === m.month}
                onClick={() => change(m.month, !m.open)}
              >
                {busyMonth === m.month ? "Saving…" : m.open ? "Close" : "Open"}
              </button>
            </li>
          ))}
        </ul>
      )}

      <form
        className="months__other"
        onSubmit={(e) => {
          e.preventDefault();
          if (other) void change(other, true);
        }}
      >
        <label>
          Open a later month
          <input type="month" value={other} onChange={(e) => setOther(e.target.value)} required />
        </label>
        <button type="submit" className="btn btn--small" disabled={!other || busyMonth !== null}>
          Open
        </button>
      </form>
    </section>
  );
}
