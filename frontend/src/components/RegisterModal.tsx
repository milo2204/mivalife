import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { createPortal } from "react-dom";
import { ApiError, getClassDates, registerForClass } from "../api";
import FreeClassAlert from "./FreeClassAlert";
import type { ClassDate, ClassMonth, DanceClass, RegistrationResponse } from "../types";

interface RegisterModalProps {
  danceClass: DanceClass;
  onClose: () => void;
}

interface Details {
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
}

const EMPTY: Details = { firstName: "", lastName: "", email: "", phone: "" };
const WEEKDAYS = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
/** backend: Registrations.FREE_CLASS_USED */
const FREE_CLASS_USED = "FREE_CLASS_USED";

type MonthState = { kind: "loading" } | { kind: "ready"; data: ClassMonth } | { kind: "error"; message: string };

type SubmitState =
  | { kind: "idle" }
  | { kind: "sending" }
  | { kind: "done"; result: RegistrationResponse; paid: boolean }
  | { kind: "error"; message: string }
  // the email already used its free first class of this class: ask before registering as paid
  | { kind: "freeClassUsed"; message: string };

/** "2026-12" or "2026-12-08" -> [2026, 12, 8] (day 1 when missing) */
function parts(value: string): [number, number, number] {
  const [year = 1970, month = 1, day = 1] = value.split("-").map(Number);
  return [year, month, day];
}

/** "2026-12" -> "December 2026" */
function monthLabel(month: string): string {
  const [year, m] = parts(month);
  return new Date(year, m - 1, 1).toLocaleDateString("en-US", { month: "long", year: "numeric" });
}

/** "2026-12" + 1 -> "2027-01" */
function addMonths(month: string, delta: number): string {
  const [year, m] = parts(month);
  const d = new Date(year, m - 1 + delta, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
}

/** "2026-12-08" -> "Tuesday, December 8" */
function longDate(date: string): string {
  const [year, m, day] = parts(date);
  return new Date(year, m - 1, day).toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric" });
}

/** Day cells for a month grid: leading blanks (null) so the 1st lands on its weekday, then "YYYY-MM-DD". */
function monthCells(month: string): (string | null)[] {
  const [year, m] = parts(month);
  const firstWeekday = new Date(year, m - 1, 1).getDay();
  const days = new Date(year, m, 0).getDate();
  const cells: (string | null)[] = Array.from({ length: firstWeekday }, () => null);
  for (let day = 1; day <= days; day++) {
    cells.push(`${month}-${String(day).padStart(2, "0")}`);
  }
  return cells;
}

/** "2026-12-08" -> "Tue, Dec 8" */
function shortDate(date: string): string {
  const [year, m, day] = parts(date);
  return new Date(year, m - 1, day).toLocaleDateString("en-US", { weekday: "short", month: "short", day: "numeric" });
}

/** Identifies one picked date + time. */
function pickKey(d: ClassDate): string {
  return `${d.scheduleId}@${d.date}`;
}

function spotsText(spotsLeft: number): string {
  if (spotsLeft === 0) return "Full";
  return spotsLeft === 1 ? "1 spot left" : `${spotsLeft} spots left`;
}

export default function RegisterModal({ danceClass, onClose }: RegisterModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  // undefined = let the server pick (the first month open for registration)
  const [month, setMonth] = useState<string | undefined>(undefined);
  const [monthState, setMonthState] = useState<MonthState>({ kind: "loading" });
  const [reload, setReload] = useState(0);
  // The day whose times are listed (days with more than one time)
  const [focusedDate, setFocusedDate] = useState<string | null>(null);
  // Every date + time picked so far, in any open month
  const [picks, setPicks] = useState<Map<string, ClassDate>>(() => new Map());
  const [details, setDetails] = useState<Details>(EMPTY);
  const [submit, setSubmit] = useState<SubmitState>({ kind: "idle" });

  // Open as a real modal: focus moves inside, Escape closes, the page behind can't be clicked
  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = "";
    };
  }, []);

  useEffect(() => {
    let cancelled = false;
    setMonthState({ kind: "loading" });
    getClassDates(danceClass.id, month)
      .then((data) => {
        if (cancelled) return;
        setMonthState({ kind: "ready", data });
        if (month === undefined) setMonth(data.month);
        // Drop picks in this month that are no longer bookable (e.g. filled up, or the month was closed)
        const open = new Set(data.dates.filter((d) => d.spotsLeft > 0).map(pickKey));
        setPicks((prev) => {
          const kept = [...prev].filter(([key, d]) => !d.date.startsWith(`${data.month}-`) || open.has(key));
          return kept.length === prev.size ? prev : new Map(kept);
        });
      })
      .catch((error: unknown) => {
        if (cancelled) return;
        const message = error instanceof Error ? error.message : "Something went wrong.";
        setMonthState({ kind: "error", message });
      });
    return () => {
      cancelled = true;
    };
  }, [danceClass.id, month, reload]);

  const data = monthState.kind === "ready" ? monthState.data : null;
  const shownMonth = data?.month ?? month;
  const byDate = new Map<string, ClassDate[]>();
  for (const d of data?.dates ?? []) {
    byDate.set(d.date, [...(byDate.get(d.date) ?? []), d]);
  }
  const timesOnFocusedDate = focusedDate ? byDate.get(focusedDate) ?? [] : [];
  const pickedDates = new Set([...picks.values()].map((p) => p.date));
  const sortedPicks = [...picks.values()].sort((a, b) => a.startsAt.localeCompare(b.startsAt));

  function changeMonth(delta: number) {
    if (!shownMonth) return;
    setMonth(addMonths(shownMonth, delta));
    setFocusedDate(null); // picks are kept across months
  }

  function togglePick(d: ClassDate) {
    setPicks((prev) => {
      const next = new Map(prev);
      if (next.has(pickKey(d))) next.delete(pickKey(d));
      else next.set(pickKey(d), d);
      return next;
    });
    if (submit.kind === "error") setSubmit({ kind: "idle" });
  }

  /** One time that day: toggle it. Several: list them so the student picks which. */
  function clickDay(date: string) {
    const times = byDate.get(date) ?? [];
    const only = times.length === 1 ? times[0] : undefined;
    if (only) {
      setFocusedDate(null);
      if (only.spotsLeft > 0) togglePick(only);
    } else {
      setFocusedDate(focusedDate === date ? null : date);
    }
  }

  function update(event: ChangeEvent<HTMLInputElement>) {
    setDetails({ ...details, [event.target.name]: event.target.value });
  }

  function register(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void send(false);
  }

  /** paidOk: the student confirmed they know their free first class of this class is used */
  async function send(paidOk: boolean) {
    if (picks.size === 0) return;
    setSubmit({ kind: "sending" });
    try {
      const result = await registerForClass(danceClass.id, {
        picks: sortedPicks.map(({ scheduleId, date }) => ({ scheduleId, date })),
        ...details,
        paidOk,
      });
      setSubmit({ kind: "done", result, paid: paidOk });
    } catch (error) {
      if (error instanceof ApiError && error.code === FREE_CLASS_USED) {
        setSubmit({ kind: "freeClassUsed", message: error.message });
        return;
      }
      const message = error instanceof Error ? error.message : "Something went wrong. Please try again.";
      setSubmit({ kind: "error", message });
      setReload((n) => n + 1); // spots may have changed (e.g. the class just filled up)
    }
  }

  // Rendered at the end of <body>, so the card's and the dark section's styles don't leak in
  return createPortal(
    <dialog
      ref={dialogRef}
      className="modal"
      aria-labelledby="register-title"
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onClick={(event) => {
        if (event.target === dialogRef.current) onClose(); // click on the backdrop
      }}
    >
      <div className="modal__panel">
        <header className="modal__head">
          <div>
            <p className="card__category">{danceClass.category}</p>
            <h3 id="register-title">Register for {danceClass.name}</h3>
          </div>
          <button type="button" className="modal__close" onClick={onClose} aria-label="Close">
            ×
          </button>
        </header>

        {submit.kind === "done" ? (
          <div className="modal__done">
            <p className="notice notice--ok">You're registered!</p>
            <p>
              <strong>{submit.result.className}</strong>
            </p>
            <ul className="modal__dates">
              {submit.result.dates.map((d) => (
                <li key={d.startsAt}>
                  {longDate(d.date)} at {d.time}
                </li>
              ))}
            </ul>
            {submit.paid && <p className="muted">These classes are charged at the regular price.</p>}
            <p className="muted">See you at the studio. Please arrive 10 minutes early.</p>
            <button type="button" className="btn" onClick={onClose}>
              Done
            </button>
          </div>
        ) : (
          <>
            <div className="calendar">
              {/* From this month to the last month an admin opened for registration */}
              <div className="calendar__nav">
                <button
                  type="button"
                  className="calendar__arrow"
                  onClick={() => changeMonth(-1)}
                  disabled={!data || !shownMonth || shownMonth <= data.firstMonth}
                  aria-label="Previous month"
                >
                  ‹
                </button>
                <p className="calendar__month" aria-live="polite">
                  {shownMonth ? monthLabel(shownMonth) : "Loading…"}
                </p>
                <button
                  type="button"
                  className="calendar__arrow"
                  onClick={() => changeMonth(1)}
                  disabled={!data || !shownMonth || shownMonth >= data.lastMonth}
                  aria-label="Next month"
                >
                  ›
                </button>
              </div>

              {monthState.kind === "error" ? (
                <p className="notice notice--error">{monthState.message}</p>
              ) : (
                <div className="calendar__grid" role="grid" aria-busy={monthState.kind === "loading"}>
                  {WEEKDAYS.map((w) => (
                    <span key={w} className="calendar__weekday" role="columnheader">
                      {w}
                    </span>
                  ))}
                  {shownMonth &&
                    monthCells(shownMonth).map((date, i) => {
                      if (!date) return <span key={`blank-${i}`} />;
                      const day = Number(date.slice(8));
                      const times = byDate.get(date);
                      if (!times) {
                        return (
                          <span key={date} className="calendar__day calendar__day--off">
                            {day}
                          </span>
                        );
                      }
                      const full = times.every((t) => t.spotsLeft === 0);
                      const classes = ["calendar__day", "calendar__day--open"];
                      if (full) classes.push("calendar__day--full");
                      const picked = pickedDates.has(date);
                      if (picked) classes.push("calendar__day--selected");
                      if (date === focusedDate) classes.push("calendar__day--focused");
                      return (
                        <button
                          key={date}
                          type="button"
                          className={classes.join(" ")}
                          onClick={() => clickDay(date)}
                          aria-pressed={picked}
                          aria-label={`${longDate(date)}${full ? ", full" : ""}`}
                        >
                          {day}
                        </button>
                      );
                    })}
                </div>
              )}

              {data && !data.open && (
                <p className="muted calendar__empty">
                  Registration for {monthLabel(data.month)} isn't open yet. Please check back soon.
                </p>
              )}
              {data && data.open && data.dates.length === 0 && (
                <p className="muted calendar__empty">No more dates this month.</p>
              )}
            </div>

            {focusedDate && timesOnFocusedDate.length > 0 && (
              <div className="times">
                <p className="times__label">{longDate(focusedDate)}: pick one or more times</p>
                <div className="times__list">
                  {timesOnFocusedDate.map((t) => {
                    const picked = picks.has(pickKey(t));
                    return (
                      <button
                        key={t.scheduleId}
                        type="button"
                        className={picked ? "time time--selected" : "time"}
                        disabled={t.spotsLeft === 0}
                        onClick={() => togglePick(t)}
                        aria-pressed={picked}
                      >
                        <strong>{t.time}</strong>
                        <span>{spotsText(t.spotsLeft)}</span>
                      </button>
                    );
                  })}
                </div>
              </div>
            )}

            {sortedPicks.length > 0 && (
              <div className="picks">
                <p className="times__label">
                  {sortedPicks.length === 1 ? "1 date selected" : `${sortedPicks.length} dates selected`}
                </p>
                <ul className="picks__list">
                  {sortedPicks.map((p) => (
                    <li key={pickKey(p)} className="pick">
                      <span>
                        {shortDate(p.date)} · {p.time}
                      </span>
                      <button
                        type="button"
                        className="pick__remove"
                        onClick={() => togglePick(p)}
                        aria-label={`Remove ${longDate(p.date)} at ${p.time}`}
                      >
                        ×
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            )}

            {sortedPicks.length > 0 ? (
              <form className="form modal__form" onSubmit={register}>
                <label>
                  First name
                  <input
                    name="firstName"
                    value={details.firstName}
                    onChange={update}
                    required
                    maxLength={60}
                    autoComplete="given-name"
                  />
                </label>
                <label>
                  Last name
                  <input
                    name="lastName"
                    value={details.lastName}
                    onChange={update}
                    required
                    maxLength={60}
                    autoComplete="family-name"
                  />
                </label>
                <label>
                  Email
                  <input
                    name="email"
                    type="email"
                    value={details.email}
                    onChange={update}
                    required
                    maxLength={200}
                    autoComplete="email"
                  />
                </label>
                <label>
                  <span>
                    Phone <span className="muted">(optional)</span>
                  </span>
                  <input
                    name="phone"
                    type="tel"
                    value={details.phone}
                    onChange={update}
                    maxLength={30}
                    autoComplete="tel"
                  />
                </label>
                <div className="form__full form__footer">
                  <button type="submit" className="btn" disabled={submit.kind === "sending"}>
                    {submit.kind === "sending"
                      ? "Registering…"
                      : sortedPicks.length === 1
                        ? "Register for 1 class"
                        : `Register for ${sortedPicks.length} classes`}
                  </button>
                  {submit.kind === "error" && <p className="notice notice--error">{submit.message}</p>}
                </div>
              </form>
            ) : (
              !focusedDate &&
              data &&
              data.dates.length > 0 && (
                <p className="muted modal__hint">Pick one or more highlighted dates to register.</p>
              )
            )}
          </>
        )}
      </div>

      {submit.kind === "freeClassUsed" && (
        <FreeClassAlert
          className={danceClass.name}
          message={submit.message}
          onContinue={() => void send(true)}
          onCancel={() => setSubmit({ kind: "idle" })}
        />
      )}
    </dialog>,
    document.body,
  );
}
