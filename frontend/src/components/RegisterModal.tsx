import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { createPortal } from "react-dom";
import { getCalendar, getClassDates, getQuote } from "../api";
import { savePending } from "../registration/saved";
import ConfirmRegistration, { type QuoteState } from "./ConfirmRegistration";
import type { ClassDate, ClassMonth, DanceClass } from "../types";
import { addMonths, longDate, monthCells, monthLabel, shortDate } from "./calendarDates";
import { useLang } from "../i18n";
import PrivacyConsent from "./PrivacyConsent";

interface RegisterModalProps {
  /** the class to register for; undefined = every class in one calendar ("Register mixed classes") */
  danceClass?: DanceClass;
  onClose: () => void;
}

interface Details {
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  /** the "I have read the privacy policy" box */
  privacyAccepted: boolean;
}

const EMPTY: Details = { firstName: "", lastName: "", email: "", phone: "", privacyAccepted: false };

type MonthState = { kind: "loading" } | { kind: "ready"; data: ClassMonth } | { kind: "error"; message: string };

type SubmitState =
  | { kind: "idle" }
  // Register was pressed: asking "are you sure?" before going to the payment page
  | { kind: "confirming" }
  // "Yes, register" was pressed: opening the payment page
  | { kind: "leaving" };

/** Identifies one picked date + time. */
function pickKey(d: ClassDate): string {
  return `${d.scheduleId}@${d.date}`;
}

export default function RegisterModal({ danceClass, onClose }: RegisterModalProps) {
  const { t: text } = useLang();
  const locale = text.locale;
  const mixed = danceClass === undefined;
  const classId = danceClass?.id;
  const dialogRef = useRef<HTMLDialogElement>(null);
  // undefined = let the server pick (the first month open for registration)
  const [month, setMonth] = useState<string | undefined>(undefined);
  const [monthState, setMonthState] = useState<MonthState>({ kind: "loading" });
  // The day whose times are listed (days with more than one time)
  const [focusedDate, setFocusedDate] = useState<string | null>(null);
  // Every date + time picked so far, in any open month
  const [picks, setPicks] = useState<Map<string, ClassDate>>(() => new Map());
  const [details, setDetails] = useState<Details>(EMPTY);
  const [submit, setSubmit] = useState<SubmitState>({ kind: "idle" });
  // The price shown in the confirmation; quoteRequest ignores answers to an earlier confirmation
  const [quote, setQuote] = useState<QuoteState>({ kind: "loading" });
  const quoteRequest = useRef(0);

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
    (classId === undefined ? getCalendar(month) : getClassDates(classId, month))
      .then((data) => {
        if (cancelled) return;
        setMonthState({ kind: "ready", data });
        if (month === undefined) setMonth(data.month);
        // Drop picks in this month that are no longer bookable (e.g. filled up, or the month was closed),
        // and refresh the spots left of the ones kept
        const open = new Map(data.dates.filter((d) => d.spotsLeft > 0).map((d) => [pickKey(d), d]));
        setPicks((prev) => {
          const kept = [...prev]
            .filter(([key, d]) => !d.date.startsWith(`${data.month}-`) || open.has(key))
            .map(([key, d]): [string, ClassDate] => [key, open.get(key) ?? d]);
          return new Map(kept);
        });
      })
      .catch((error: unknown) => {
        if (cancelled) return;
        const message = error instanceof Error ? error.message : text.register.somethingWrong;
        setMonthState({ kind: "error", message });
      });
    return () => {
      cancelled = true;
    };
    // t: only for the fallback message; a language switch doesn't need a reload
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [classId, month]);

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

  /** The form is valid: price the picks and ask the student to confirm before booking. */
  function register(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (picks.size === 0) return;
    setSubmit({ kind: "confirming" });
    setQuote({ kind: "loading" });
    const asked = ++quoteRequest.current;
    getQuote({ picks: sortedPicks.map(({ scheduleId, date }) => ({ scheduleId, date })), email: details.email.trim() })
      .then((quote) => {
        if (asked === quoteRequest.current) setQuote({ kind: "ready", quote });
      })
      .catch((error: unknown) => {
        if (asked !== quoteRequest.current) return;
        const message = error instanceof Error ? error.message : text.register.priceError;
        setQuote({ kind: "error", message });
      });
  }

  /** "Yes, register": hand the picks and details to the payment page, which books them. */
  function goToPayment() {
    if (picks.size === 0) return;
    setSubmit({ kind: "leaving" });
    savePending({
      classId: classId ?? null,
      picks: sortedPicks.map(({ scheduleId, date }) => ({ scheduleId, date })),
      firstName: details.firstName.trim(),
      lastName: details.lastName.trim(),
      email: details.email.trim(),
      phone: details.phone.trim(),
      privacyAccepted: details.privacyAccepted,
    });
    window.location.assign("/payment.html");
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
            <p className="card__category">{danceClass ? danceClass.category : text.register.allClasses}</p>
            <h3 id="register-title">{danceClass ? text.register.titleFor(danceClass.name) : text.register.titleMixed}</h3>
          </div>
          <button type="button" className="modal__close" onClick={onClose} aria-label={text.register.close}>
            ×
          </button>
        </header>

        <div className="calendar">
          {/* From this month to the last month an admin opened for registration */}
          <div className="calendar__nav">
            <button
              type="button"
              className="calendar__arrow"
              onClick={() => changeMonth(-1)}
              disabled={!data || !shownMonth || shownMonth <= data.firstMonth}
              aria-label={text.calendar.previous}
            >
              ‹
            </button>
            <p className="calendar__month" aria-live="polite">
              {shownMonth ? monthLabel(shownMonth, locale) : text.calendar.loading}
            </p>
            <button
              type="button"
              className="calendar__arrow"
              onClick={() => changeMonth(1)}
              disabled={!data || !shownMonth || shownMonth >= data.lastMonth}
              aria-label={text.calendar.next}
            >
              ›
            </button>
          </div>

          {monthState.kind === "error" ? (
            <p className="notice notice--error">{monthState.message}</p>
          ) : (
            <div className="calendar__grid" role="grid" aria-busy={monthState.kind === "loading"}>
              {text.calendar.weekdays.map((w) => (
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
                      aria-label={`${longDate(date, locale)}${mixed ? text.calendar.dayClasses(times.length) : ""}${full ? text.calendar.dayFull : ""}`}
                    >
                      {day}
                    </button>
                  );
                })}
            </div>
          )}

          {data && !data.open && (
            <p className="muted calendar__empty">{text.calendar.notOpen(monthLabel(data.month, locale))}</p>
          )}
          {data && data.open && data.dates.length === 0 && (
            <p className="muted calendar__empty">{text.calendar.noMoreDates}</p>
          )}
        </div>

        {focusedDate && timesOnFocusedDate.length > 0 && (
          <div className="times">
            <p className="times__label">{text.register.pickTimes(longDate(focusedDate, locale), mixed)}</p>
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
                    <strong>{mixed ? `${t.className} · ${t.time}` : t.time}</strong>
                    <span>{t.spotsLeft === 0 ? text.calendar.full : text.calendar.spotsLeft(t.spotsLeft)}</span>
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {sortedPicks.length > 0 && (
          <div className="picks">
            <p className="times__label">{text.register.selected(sortedPicks.length)}</p>
            <ul className="picks__list">
              {sortedPicks.map((p) => (
                <li key={pickKey(p)} className="pick-row">
                  <span className="pick">
                    <span>
                      {shortDate(p.date, locale)} · {mixed ? `${p.className} ${p.time}` : p.time}
                    </span>
                    <button
                      type="button"
                      className="pick__remove"
                      onClick={() => togglePick(p)}
                      aria-label={text.register.remove(
                        `${mixed ? `${p.className}, ` : ""}${longDate(p.date, locale)} ${text.calendar.at} ${p.time}`,
                      )}
                    >
                      ×
                    </button>
                  </span>
                  <span className="pick__spots">{text.calendar.spotsLeft(p.spotsLeft)}</span>
                </li>
              ))}
            </ul>
          </div>
        )}

        {sortedPicks.length > 0 ? (
          <form className="form modal__form" onSubmit={register}>
            <label>
              {text.register.firstName}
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
              {text.register.lastName}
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
              {text.register.email}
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
                {text.register.phone} <span className="muted">{text.register.optional}</span>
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
            <PrivacyConsent
              purpose="register"
              checked={details.privacyAccepted}
              onChange={(privacyAccepted) => setDetails({ ...details, privacyAccepted })}
            />
            <div className="form__full form__footer">
              <button type="submit" className="btn" disabled={submit.kind === "leaving"}>
                {submit.kind === "leaving" ? text.register.opening : text.register.submit(sortedPicks.length)}
              </button>
            </div>
          </form>
        ) : (
          !focusedDate &&
          data &&
          data.dates.length > 0 && (
            <p className="muted modal__hint">{text.register.hint}</p>
          )
        )}
      </div>

      {submit.kind === "confirming" && (
        <ConfirmRegistration
          picks={sortedPicks}
          quote={quote}
          showClassNames={mixed}
          name={`${details.firstName.trim()} ${details.lastName.trim()}`}
          email={details.email.trim()}
          formatDate={(date) => longDate(date, locale)}
          onConfirm={goToPayment}
          onCancel={() => setSubmit({ kind: "idle" })}
        />
      )}
    </dialog>,
    document.body,
  );
}
