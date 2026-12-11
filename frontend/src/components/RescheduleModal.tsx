import { useEffect, useRef, useState, type FormEvent } from "react";
import { createPortal } from "react-dom";
import { ApiError, findMyClasses, getClassDates, rescheduleClass } from "../api";
import type { ClassDate, ClassMonth, ScheduledClass, StudentClasses } from "../types";
import { WEEKDAYS, addMonths, longDate, monthCells, monthLabel, shortDate, spotsText } from "./calendarDates";

interface RescheduleModalProps {
  onClose: () => void;
}

type MonthState = { kind: "loading" } | { kind: "ready"; data: ClassMonth } | { kind: "error"; message: string };

function messageOf(error: unknown): string {
  if (error instanceof ApiError || error instanceof Error) return error.message;
  return "Something went wrong. Please try again.";
}

/**
 * "Reschedule Classes": the student enters their email or name, sees their upcoming classes, and moves
 * one to another date of the same class: up to 30 days after registering, and up to 1 hour before it starts.
 */
export default function RescheduleModal({ onClose }: RescheduleModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [query, setQuery] = useState("");
  // The email or name the classes were found with (sent again when moving one)
  const [foundWith, setFoundWith] = useState("");
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState<string | null>(null);
  const [student, setStudent] = useState<StudentClasses | null>(null);
  // "Edit" pressed on a class that can't be changed: why, under that class
  const [lineError, setLineError] = useState<{ bookingId: number; message: string } | null>(null);
  const [editing, setEditing] = useState<ScheduledClass | null>(null);
  const [done, setDone] = useState<string | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = "";
    };
  }, []);

  async function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const wanted = query.trim();
    if (!wanted) return;
    setSearching(true);
    setSearchError(null);
    setStudent(null);
    setLineError(null);
    setDone(null);
    try {
      setStudent(await findMyClasses(wanted));
      setFoundWith(wanted);
    } catch (error) {
      setSearchError(messageOf(error));
    } finally {
      setSearching(false);
    }
  }

  function edit(c: ScheduledClass) {
    setDone(null);
    if (c.cannotChange) {
      setLineError({ bookingId: c.bookingId, message: c.cannotChange });
      return;
    }
    setLineError(null);
    setEditing(c);
  }

  return createPortal(
    <dialog
      ref={dialogRef}
      className="modal"
      aria-labelledby="reschedule-title"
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
            <p className="card__category">Your classes</p>
            <h3 id="reschedule-title">{editing ? `Change your ${editing.className} class` : "Reschedule a class"}</h3>
          </div>
          <button type="button" className="modal__close" onClick={onClose} aria-label="Close">
            ×
          </button>
        </header>

        {editing ? (
          <ChangeDate
            booked={editing}
            query={foundWith}
            onBack={() => setEditing(null)}
            onMoved={(message, updated) => {
              setStudent(updated);
              setEditing(null);
              setDone(message);
            }}
          />
        ) : (
          <>
            <form className="reschedule__search" onSubmit={search}>
              <label htmlFor="reschedule-query">Enter the email you registered with, or your first and last name</label>
              <div className="reschedule__search-row">
                <input
                  id="reschedule-query"
                  value={query}
                  onChange={(e) => setQuery(e.target.value)}
                  placeholder="you@example.com or Ana Lopez"
                  maxLength={200}
                  autoComplete="email"
                  required
                />
                <button type="submit" className="btn btn--small" disabled={searching}>
                  {searching ? "Searching…" : "Find my classes"}
                </button>
              </div>
            </form>

            {searchError && (
              <p className="notice notice--error" role="alert">
                {searchError}
              </p>
            )}
            {done && (
              <p className="notice notice--ok" role="status">
                {done}
              </p>
            )}

            {student && (
              <div className="reschedule__list">
                <p className="times__label">
                  {student.classes.length === 0
                    ? `Hi ${student.firstName}, you have no upcoming classes to change.`
                    : `Hi ${student.firstName}, here are your upcoming classes:`}
                </p>
                <ul className="booked">
                  {student.classes.map((c) => (
                    <li key={c.bookingId} className="booked__item">
                      <div className="booked__row">
                        <span>
                          <strong>{c.className}</strong>
                          <span className="booked__when">
                            {shortDate(c.date)} · {c.time}
                          </span>
                        </span>
                        <button type="button" className="btn btn--ghost btn--small" onClick={() => edit(c)}>
                          Edit
                        </button>
                      </div>
                      {lineError?.bookingId === c.bookingId && (
                        <p className="notice notice--error booked__error" role="alert">
                          {lineError.message}
                        </p>
                      )}
                    </li>
                  ))}
                </ul>
                {student.classes.length > 0 && (
                  <p className="muted reschedule__rules">
                    Classes can be moved to a date up to 30 days after you registered, and changed up to 1 hour
                    before they start.
                  </p>
                )}
              </div>
            )}
          </>
        )}
      </div>
    </dialog>,
    document.body,
  );
}

interface ChangeDateProps {
  booked: ScheduledClass;
  query: string;
  onBack: () => void;
  onMoved: (message: string, student: StudentClasses) => void;
}

/** The class's calendar, limited to dates up to booked.lastDate; pick one and move the class there. */
function ChangeDate({ booked, query, onBack, onMoved }: ChangeDateProps) {
  const [month, setMonth] = useState<string | undefined>(undefined);
  const [monthState, setMonthState] = useState<MonthState>({ kind: "loading" });
  const [focusedDate, setFocusedDate] = useState<string | null>(null);
  const [picked, setPicked] = useState<ClassDate | null>(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const lastMonth = booked.lastDate.slice(0, 7);

  useEffect(() => {
    let cancelled = false;
    setMonthState({ kind: "loading" });
    getClassDates(booked.classId, month)
      .then((data) => {
        if (cancelled) return;
        setMonthState({ kind: "ready", data });
        if (month === undefined) setMonth(data.month);
      })
      .catch((e: unknown) => {
        if (!cancelled) setMonthState({ kind: "error", message: messageOf(e) });
      });
    return () => {
      cancelled = true;
    };
  }, [booked.classId, month]);

  const data = monthState.kind === "ready" ? monthState.data : null;
  const shownMonth = data?.month ?? month;
  // Bookable dates up to the last allowed day, without the class's current date and time
  const byDate = new Map<string, ClassDate[]>();
  for (const d of data?.dates ?? []) {
    if (d.date > booked.lastDate) continue;
    if (d.date === booked.date && d.scheduleId === booked.scheduleId) continue;
    byDate.set(d.date, [...(byDate.get(d.date) ?? []), d]);
  }
  const timesOnFocusedDate = focusedDate ? byDate.get(focusedDate) ?? [] : [];
  const maxMonth = data ? (data.lastMonth < lastMonth ? data.lastMonth : lastMonth) : lastMonth;

  function changeMonth(delta: number) {
    if (!shownMonth) return;
    setMonth(addMonths(shownMonth, delta));
    setFocusedDate(null);
  }

  function clickDay(date: string) {
    const times = byDate.get(date) ?? [];
    const only = times.length === 1 ? times[0] : undefined;
    setError(null);
    if (only) {
      setFocusedDate(null);
      if (only.spotsLeft > 0) setPicked(only);
    } else {
      setFocusedDate(focusedDate === date ? null : date);
    }
  }

  async function move() {
    if (!picked) return;
    setSaving(true);
    setError(null);
    try {
      const result = await rescheduleClass({
        query,
        bookingId: booked.bookingId,
        scheduleId: picked.scheduleId,
        date: picked.date,
      });
      onMoved(
        `Done! Your ${result.className} class moved from ${shortDate(result.fromDate)} at ${result.fromTime} to ` +
          `${longDate(result.toDate)} at ${result.toTime}. We've emailed you the new date.`,
        result.student,
      );
    } catch (e) {
      setError(messageOf(e));
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <p className="reschedule__current">
        Now: <strong>{longDate(booked.date)}</strong> at <strong>{booked.time}</strong>. Pick a new date up to{" "}
        <strong>{longDate(booked.lastDate)}</strong>.
      </p>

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
            disabled={!data || !shownMonth || shownMonth >= maxMonth}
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
                  const current = date === booked.date;
                  return (
                    <span
                      key={date}
                      className={`calendar__day calendar__day--off${current ? " calendar__day--current" : ""}`}
                      title={current ? "Your class now" : undefined}
                    >
                      {day}
                    </span>
                  );
                }
                const full = times.every((t) => t.spotsLeft === 0);
                const classes = ["calendar__day", "calendar__day--open"];
                if (full) classes.push("calendar__day--full");
                const isPicked = picked?.date === date;
                if (isPicked) classes.push("calendar__day--selected");
                if (date === focusedDate) classes.push("calendar__day--focused");
                return (
                  <button
                    key={date}
                    type="button"
                    className={classes.join(" ")}
                    onClick={() => clickDay(date)}
                    aria-pressed={isPicked}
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
        {data && data.open && byDate.size === 0 && (
          <p className="muted calendar__empty">No other dates available this month.</p>
        )}
      </div>

      {focusedDate && timesOnFocusedDate.length > 0 && (
        <div className="times">
          <p className="times__label">{longDate(focusedDate)}: pick a time</p>
          <div className="times__list">
            {timesOnFocusedDate.map((t) => {
              const isPicked = picked?.scheduleId === t.scheduleId && picked.date === t.date;
              return (
                <button
                  key={t.scheduleId}
                  type="button"
                  className={isPicked ? "time time--selected" : "time"}
                  disabled={t.spotsLeft === 0}
                  onClick={() => setPicked(t)}
                  aria-pressed={isPicked}
                >
                  <strong>{t.time}</strong>
                  <span>{spotsText(t.spotsLeft)}</span>
                </button>
              );
            })}
          </div>
        </div>
      )}

      {error && (
        <p className="notice notice--error" role="alert">
          {error}
        </p>
      )}

      <div className="modal__actions">
        <button type="button" className="btn btn--ghost" onClick={onBack} disabled={saving}>
          Back
        </button>
        <button type="button" className="btn" onClick={() => void move()} disabled={!picked || saving}>
          {saving
            ? "Changing…"
            : picked
              ? `Move to ${shortDate(picked.date)} · ${picked.time}`
              : "Pick a new date"}
        </button>
      </div>
    </>
  );
}
