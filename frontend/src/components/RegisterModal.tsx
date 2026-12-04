import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { createPortal } from "react-dom";
import { getClassDates, registerForClass } from "../api";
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

type MonthState = { kind: "loading" } | { kind: "ready"; data: ClassMonth } | { kind: "error"; message: string };

type SubmitState =
  | { kind: "idle" }
  | { kind: "sending" }
  | { kind: "done"; result: RegistrationResponse }
  | { kind: "error"; message: string };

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

function spotsText(spotsLeft: number): string {
  if (spotsLeft === 0) return "Full";
  return spotsLeft === 1 ? "1 spot left" : `${spotsLeft} spots left`;
}

export default function RegisterModal({ danceClass, onClose }: RegisterModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [month, setMonth] = useState<string | undefined>(undefined);
  const [monthState, setMonthState] = useState<MonthState>({ kind: "loading" });
  const [reload, setReload] = useState(0);
  const [selectedDate, setSelectedDate] = useState<string | null>(null);
  const [selected, setSelected] = useState<ClassDate | null>(null);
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
  const timesOnSelectedDate = selectedDate ? byDate.get(selectedDate) ?? [] : [];

  function changeMonth(delta: number) {
    if (!shownMonth) return;
    setMonth(addMonths(shownMonth, delta));
    setSelectedDate(null);
    setSelected(null);
  }

  function pickDate(date: string) {
    const times = byDate.get(date) ?? [];
    setSelectedDate(date);
    const open = times.filter((t) => t.spotsLeft > 0);
    setSelected(open.length === 1 ? (open[0] ?? null) : null);
    if (submit.kind === "error") setSubmit({ kind: "idle" });
  }

  function update(event: ChangeEvent<HTMLInputElement>) {
    setDetails({ ...details, [event.target.name]: event.target.value });
  }

  async function register(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selected) return;
    setSubmit({ kind: "sending" });
    try {
      const result = await registerForClass(danceClass.id, {
        scheduleId: selected.scheduleId,
        date: selected.date,
        ...details,
      });
      setSubmit({ kind: "done", result });
    } catch (error) {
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
              <br />
              {longDate(submit.result.date)} at {submit.result.time}
            </p>
            <p className="muted">See you at the studio. Please arrive 10 minutes early.</p>
            <button type="button" className="btn" onClick={onClose}>
              Done
            </button>
          </div>
        ) : (
          <>
            <div className="calendar">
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
                      if (date === selectedDate) classes.push("calendar__day--selected");
                      return (
                        <button
                          key={date}
                          type="button"
                          className={classes.join(" ")}
                          onClick={() => pickDate(date)}
                          aria-pressed={date === selectedDate}
                          aria-label={`${longDate(date)}${full ? ", full" : ""}`}
                        >
                          {day}
                        </button>
                      );
                    })}
                </div>
              )}

              {data && data.dates.length === 0 && (
                <p className="muted calendar__empty">No more dates this month. Try the next month.</p>
              )}
            </div>

            {selectedDate && (
              <div className="times">
                <p className="times__label">{longDate(selectedDate)}</p>
                <div className="times__list">
                  {timesOnSelectedDate.map((t) => (
                    <button
                      key={t.scheduleId}
                      type="button"
                      className={selected?.scheduleId === t.scheduleId ? "time time--selected" : "time"}
                      disabled={t.spotsLeft === 0}
                      onClick={() => setSelected(t)}
                      aria-pressed={selected?.scheduleId === t.scheduleId}
                    >
                      <strong>{t.time}</strong>
                      <span>{spotsText(t.spotsLeft)}</span>
                    </button>
                  ))}
                </div>
              </div>
            )}

            {selected ? (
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
                    {submit.kind === "sending" ? "Registering…" : `Register for ${selected.time}`}
                  </button>
                  {submit.kind === "error" && <p className="notice notice--error">{submit.message}</p>}
                </div>
              </form>
            ) : (
              !selectedDate &&
              data &&
              data.dates.length > 0 && <p className="muted modal__hint">Pick a highlighted date to register.</p>
            )}
          </>
        )}
      </div>
    </dialog>,
    document.body,
  );
}
