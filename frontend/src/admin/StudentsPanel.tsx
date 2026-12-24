import { Fragment, useEffect, useMemo, useState } from "react";
import { deleteBookings, deleteStudent, getStudents, markPayment } from "./adminApi";
import DeleteRegistrationModal from "./DeleteRegistrationModal";
import type { PaymentStatus, RegisteredBooking, RegisteredStudent } from "./adminTypes";
import { money, shortDay, shortInstant } from "./format";
import PaymentConfirmModal, { type PaymentChange } from "./PaymentConfirmModal";

interface StudentsPanelProps {
  /** the admin can mark payments Paid / Not paid (payments.verify) */
  canMarkPayments: boolean;
  /** the admin can delete registrations and students (registrations.delete) */
  canDelete: boolean;
  onError: (error: unknown) => string;
}

/** What the admin is about to delete: one class line (a class or a whole bundle), or the student. */
type Deleting =
  | { kind: "line"; student: RegisteredStudent; line: ClassLine }
  | { kind: "student"; student: RegisteredStudent };

type PaymentFilter = "ALL" | "IN_PERSON" | "ZELLE" | "FREE";

const FILTERS: { value: PaymentFilter; label: string }[] = [
  { value: "ALL", label: "All" },
  { value: "IN_PERSON", label: "In person" },
  { value: "ZELLE", label: "Paid through Zelle" },
  { value: "FREE", label: "Free classes only" },
];

const STATUS: Record<RegisteredBooking["status"], string> = {
  BOOKED: "Booked",
  WAITLISTED: "Waitlisted",
  CANCELLED: "Cancelled",
  ATTENDED: "Attended",
  NO_SHOW: "No-show",
};

const PAYMENT_CHECK: Record<PaymentStatus, string> = {
  PENDING: "Not checked",
  VERIFIED: "Paid",
  NOT_VERIFIED: "Not paid",
};

/** "In person (pay at studio)", "Zelle (paid)", or "Free" */
function paymentText(method: RegisteredBooking["paymentMethod"]): string {
  if (method === "IN_PERSON") return "In person (pay at studio)";
  if (method === "ZELLE") return "Zelle (paid)";
  return "Free";
}

function priceText(price: number | null): string {
  if (price === null) return "To be confirmed";
  return price === 0 ? "Free" : money(price);
}

function matches(student: RegisteredStudent, filter: PaymentFilter, search: string): boolean {
  if (filter === "FREE" ? student.paymentMethods.length > 0 : filter !== "ALL" && !student.paymentMethods.includes(filter)) {
    return false;
  }
  const words = search.trim().toLowerCase();
  if (!words) return true;
  return [student.name, student.email, student.phone ?? "", ...student.bookings.map((b) => b.className)]
    .some((text) => text.toLowerCase().includes(words));
}

/** Which booked dates to show: one class ("" = all) between two days ("" = no limit), "2027-01-05" format. */
interface DateFilter {
  className: string;
  from: string;
  to: string;
}

const NO_DATE_FILTER: DateFilter = { className: "", from: "", to: "" };

/** The student's bookings of that class on those dates (all of them when nothing is chosen). */
function bookingsIn(student: RegisteredStudent, f: DateFilter): RegisteredBooking[] {
  return student.bookings.filter(
    (b) =>
      (!f.className || b.className === f.className) && (!f.from || b.date >= f.from) && (!f.to || b.date <= f.to),
  );
}

/** A student's row: only the bookings that match the class and date filters. */
interface Row {
  student: RegisteredStudent;
  bookings: RegisteredBooking[];
  /** bookings holding a spot (not cancelled) */
  classes: number;
  /** their prices added up; null = a price is still to be confirmed */
  total: number | null;
  /** the row's bookings that can be marked Paid / Not paid (something to pay, not cancelled) */
  toPay: RegisteredBooking[];
}

function rowOf(student: RegisteredStudent, bookings: RegisteredBooking[]): Row {
  const holding = bookings.filter((b) => b.status !== "CANCELLED");
  const total = holding.some((b) => b.price === null) ? null : holding.reduce((sum, b) => sum + (b.price ?? 0), 0);
  return { student, bookings, classes: holding.length, total, toPay: bookings.filter((b) => b.toPay) };
}

/** "2 paid · 1 not paid · 1 not checked" for a student's classes with something to pay */
function checkSummary(toPay: RegisteredBooking[]): string {
  if (toPay.length === 0) return "Nothing to pay";
  const parts: string[] = [];
  const add = (status: PaymentStatus, label: string) => {
    const n = toPay.filter((b) => b.paymentStatus === status).length;
    if (n > 0) parts.push(`${n} ${label}`);
  };
  add("VERIFIED", "paid");
  add("NOT_VERIFIED", "not paid");
  add("PENDING", "not checked");
  return parts.join(" · ");
}

/** One line under "Show classes": a single booked class, or the classes of one 4-class bundle. */
interface ClassLine {
  key: string;
  /** bought as a 4-class bundle */
  bundle: boolean;
  /** the class, or a bundle's classes ("Bachata + Salsa"): a bundle may mix classes of the same price */
  className: string;
  /** a bundle of more than one class: each date names its class */
  mixed: boolean;
  /** soonest first */
  bookings: RegisteredBooking[];
  /** the soonest booking: class name, payment method, registration time */
  first: RegisteredBooking;
  /** those that can be marked Paid / Not paid */
  toPay: RegisteredBooking[];
}

/** Puts a bundle's bookings on one line; other bookings keep a line each, in the given order. */
function linesOf(bookings: RegisteredBooking[]): ClassLine[] {
  const lines: ClassLine[] = [];
  const bundles = new Map<string, ClassLine>();
  for (const b of bookings) {
    const existing = b.bundleId ? bundles.get(b.bundleId) : undefined;
    if (existing) {
      existing.bookings.push(b);
      continue;
    }
    const line: ClassLine = {
      key: b.bundleId ?? `booking-${b.id}`,
      bundle: Boolean(b.bundleId),
      bookings: [b],
      first: b,
      toPay: [],
      className: b.className,
      mixed: false,
    };
    if (b.bundleId) bundles.set(b.bundleId, line);
    lines.push(line);
  }
  for (const line of lines) {
    line.bookings.sort((a, b) => a.startsAt.localeCompare(b.startsAt));
    line.first = line.bookings[0] ?? line.first;
    line.toPay = line.bookings.filter((b) => b.toPay);
    const names = [...new Set(line.bookings.map((b) => b.className))];
    line.className = names.join(" + ");
    line.mixed = names.length > 1;
  }
  return lines;
}

/** The line's price: one date's price, or the bundle's total */
function linePrice(line: ClassLine): string {
  const holding = line.bookings.filter((b) => b.status !== "CANCELLED");
  if (!line.bundle) return priceText(line.first.price);
  if (holding.some((b) => b.price === null)) return "To be confirmed";
  return money(holding.reduce((sum, b) => sum + (b.price ?? 0), 0));
}

/** The line's payment check when every class to pay has the same one; null when they differ */
function lineStatus(line: ClassLine): PaymentStatus | null {
  const first = line.toPay[0]?.paymentStatus ?? "PENDING";
  return line.toPay.every((b) => b.paymentStatus === first) ? first : null;
}

/** The booking statuses on a line: "Booked", or e.g. "3 Booked · 1 Cancelled" when they differ */
function lineBookingStatus(line: ClassLine): string {
  const counts = new Map<RegisteredBooking["status"], number>();
  line.bookings.forEach((b) => counts.set(b.status, (counts.get(b.status) ?? 0) + 1));
  if (counts.size === 1) return STATUS[line.first.status];
  return [...counts].map(([status, n]) => `${n} ${STATUS[status]}`).join(" · ");
}

/** Admins only: every student who registered, how they pay, and each date they booked. */
export default function StudentsPanel({ canMarkPayments, canDelete, onError }: StudentsPanelProps) {
  const [students, setStudents] = useState<RegisteredStudent[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [filter, setFilter] = useState<PaymentFilter>("ALL");
  const [search, setSearch] = useState("");
  const [dates, setDates] = useState<DateFilter>(NO_DATE_FILTER);
  const filteringDates = Boolean(dates.className || dates.from || dates.to);
  const filtering = filteringDates || filter !== "ALL" || search.trim() !== "";
  const [open, setOpen] = useState<Set<number>>(new Set());
  // Class line whose payment is being saved
  const [busy, setBusy] = useState<string | null>(null);
  // Paid / Not paid change waiting for the admin to confirm it in the modal
  const [confirming, setConfirming] = useState<{ change: PaymentChange; line: ClassLine } | null>(null);
  // Delete waiting for the admin to confirm it in the modal
  const [deleting, setDeleting] = useState<Deleting | null>(null);

  useEffect(() => {
    getStudents()
      .then(setStudents)
      .catch((e: unknown) => setError(onError(e)));
  }, [onError]);

  // Every class anyone booked, for the class filter
  const classNames = useMemo(
    () => [...new Set((students ?? []).flatMap((s) => s.bookings.map((b) => b.className)))].sort(),
    [students],
  );

  const shown = useMemo(
    () =>
      (students ?? [])
        .filter((s) => matches(s, filter, search))
        .map((s) => rowOf(s, bookingsIn(s, dates)))
        // With a class or dates chosen: only students who booked one of those dates
        .filter((row) => !filteringDates || row.bookings.length > 0),
    [students, filter, search, dates, filteringDates],
  );

  function clearFilters() {
    setFilter("ALL");
    setSearch("");
    setDates(NO_DATE_FILTER);
  }

  function toggle(id: number) {
    setOpen((current) => {
      const next = new Set(current);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  }

  /**
   * Paid or Not paid ticked on one class line (a class, or a whole bundle): confirm, save, and the server
   * emails the student once. Unticking goes back to "not checked" and sends nothing.
   */
  function changePayment(student: RegisteredStudent, line: ClassLine, status: PaymentStatus, checked: boolean) {
    setConfirming({
      change: {
        student,
        className: line.className,
        bundle: line.bundle,
        bookings: line.toPay,
        price: linePrice(line),
        payment: paymentText(line.first.paymentMethod),
        next: checked ? status : "PENDING",
      },
      line,
    });
  }

  /** The admin confirmed in the modal: save, and the server emails the student. */
  async function confirmPayment() {
    if (!confirming) return;
    const { change, line } = confirming;
    const { student, next } = change;
    setConfirming(null);
    const first = line.first;
    const what = line.bundle
      ? `${student.name}'s ${line.className} 4-class bundle (${linePrice(line)})`
      : `${student.name}'s ${first.className} class on ${shortDay(first.date)} (${linePrice(line)})`;

    setBusy(line.key);
    setError(null);
    setNotice(null);
    try {
      const result = await markPayment(student.id, next, line.toPay.map((b) => b.id));
      setStudents((current) => current?.map((s) => (s.id === student.id ? result.student : s)) ?? null);
      const marked = next === "VERIFIED" ? "paid" : next === "NOT_VERIFIED" ? "not paid" : "not checked";
      setNotice(
        `${what} marked ${marked}.` +
          (next === "PENDING"
            ? ""
            : result.emailed
              ? ` An email is on its way to ${student.email}.`
              : " No email was sent: the server has no email settings (SPRING_MAIL_HOST)."),
      );
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(null);
    }
  }

  /** The admin confirmed a delete in the modal. A failure is thrown, so the modal shows it. */
  async function confirmDelete() {
    if (!deleting) return;
    const { student } = deleting;
    try {
      if (deleting.kind === "line") {
        const { line } = deleting;
        const result = await deleteBookings(student.id, line.bookings.map((b) => b.id));
        setStudents(
          (current) =>
            current?.flatMap((s) => (s.id !== student.id ? [s] : result.student ? [result.student] : [])) ?? null,
        );
        setNotice(
          (line.bundle
            ? `Deleted ${student.name}'s ${line.className} 4-class bundle (${result.bookings} classes).`
            : `Deleted ${student.name}'s ${line.first.className} class on ${shortDay(line.first.date)}.`) +
            (result.student ? "" : ` ${student.name} has no classes left.`),
        );
      } else {
        const result = await deleteStudent(student.id);
        setStudents((current) => current?.filter((s) => s.id !== student.id) ?? null);
        setNotice(
          `Deleted ${student.name} and ${result.bookings} registration${result.bookings === 1 ? "" : "s"}.`,
        );
      }
      setError(null);
      setDeleting(null);
    } catch (e) {
      throw new Error(onError(e));
    }
  }

  const now = Date.now();
  const columns = 8;

  return (
    <section className="admin-card">
      <div className="admin-card__head">
        <div>
          <h2>Registered students</h2>
          <p className="muted">
            Everyone who registered for a class, most recent first. In person means they still pay at the studio;
            Zelle means they paid and sent the receipt to info@miva-life.com.
            {canMarkPayments &&
              " Open a student's classes and tick Paid on each class once you've confirmed its payment, or Not paid if you couldn't: either one emails the student."}
          </p>
        </div>
      </div>

      <div className="students__filters">
        <label className="students__search">
          <span className="visually-hidden">Search</span>
          <input
            type="search"
            placeholder="Search name, email, phone or class"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </label>
        <div className="students__payment" role="group" aria-label="Payment">
          {FILTERS.map((f) => (
            <button
              key={f.value}
              type="button"
              className={filter === f.value ? "btn btn--small" : "btn btn--ghost btn--small"}
              aria-pressed={filter === f.value}
              onClick={() => setFilter(f.value)}
            >
              {f.label}
            </button>
          ))}
        </div>
      </div>

      <div className="students__filters">
        <label className="students__field">
          <span>Class</span>
          <select value={dates.className} onChange={(e) => setDates({ ...dates, className: e.target.value })}>
            <option value="">All classes</option>
            {classNames.map((name) => (
              <option key={name} value={name}>
                {name}
              </option>
            ))}
          </select>
        </label>
        <label className="students__field">
          <span>From</span>
          <input
            type="date"
            value={dates.from}
            max={dates.to || undefined}
            onChange={(e) => setDates({ ...dates, from: e.target.value })}
          />
        </label>
        <label className="students__field">
          <span>To</span>
          <input
            type="date"
            value={dates.to}
            min={dates.from || undefined}
            onChange={(e) => setDates({ ...dates, to: e.target.value })}
          />
        </label>
        {filtering && (
          <button type="button" className="btn btn--ghost btn--small students__clear" onClick={clearFilters}>
            Clear filters
          </button>
        )}
      </div>

      {error && <p className="notice notice--error">{error}</p>}
      {notice && <p className="notice notice--ok">{notice}</p>}
      {!students && !error && <p className="muted">Loading…</p>}
      {students && shown.length === 0 && (
        <p className="muted">{students.length === 0 ? "No one has registered yet." : "No students match."}</p>
      )}

      {shown.length > 0 && (
        <div className="students__table-wrap">
          <table className="students stack-table">
            <thead>
              <tr>
                <th scope="col">Student</th>
                <th scope="col">Contact</th>
                <th scope="col">Payment</th>
                <th scope="col" className="num">Classes</th>
                <th scope="col" className="num">Total</th>
                <th scope="col">Last registered</th>
                <th scope="col">Payment check</th>
                <th scope="col">
                  <span className="visually-hidden">Classes</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {shown.map((row) => {
                const { student: s, bookings, classes, total, toPay } = row;
                return (
                  <Fragment key={s.id}>
                    <tr>
                      <th scope="row" className="stack-table__title">{s.name}</th>
                      <td data-label="Contact" className="stack-table__wrap">
                        <a href={`mailto:${s.email}`}>{s.email}</a>
                        {s.phone && <div className="muted">{s.phone}</div>}
                      </td>
                      <td data-label="Payment">
                        {s.paymentMethods.length === 0
                          ? "Free"
                          : s.paymentMethods.map((m) => (
                              <span key={m} className={`pay-tag pay-tag--${m === "ZELLE" ? "zelle" : "in-person"}`}>
                                {paymentText(m)}
                              </span>
                            ))}
                      </td>
                      <td className="num" data-label="Classes">{classes}</td>
                      <td className="num" data-label="Total">{total === null ? "To be confirmed" : money(total)}</td>
                      <td data-label="Last registered">{shortInstant(s.lastBookedAt)}</td>
                      <td className={toPay.length === 0 ? "muted" : undefined} data-label="Payment check">{checkSummary(toPay)}</td>
                      <td className="students__actions stack-table__actions">
                        <button
                          type="button"
                          className="btn btn--ghost btn--small"
                          aria-expanded={open.has(s.id)}
                          onClick={() => toggle(s.id)}
                        >
                          {open.has(s.id) ? "Hide classes" : "Show classes"}
                        </button>
                        {canDelete && (
                          <button
                            type="button"
                            className="btn btn--ghost btn--small btn--ghost-danger"
                            aria-label={`Delete ${s.name} and all their registrations`}
                            onClick={() => {
                              setNotice(null);
                              setDeleting({ kind: "student", student: s });
                            }}
                          >
                            Delete
                          </button>
                        )}
                      </td>
                    </tr>
                    {open.has(s.id) && (
                      <tr className="students__dates">
                        <td colSpan={columns}>
                          <table className="stack-table">
                            <thead>
                              <tr>
                                <th scope="col">Class</th>
                                <th scope="col">Date</th>
                                <th scope="col">Payment</th>
                                <th scope="col" className="num">Price</th>
                                {canMarkPayments ? (
                                  <>
                                    <th scope="col" className="check">
                                      Paid
                                    </th>
                                    <th scope="col" className="check">
                                      Not paid
                                    </th>
                                  </>
                                ) : (
                                  <th scope="col">Payment check</th>
                                )}
                                <th scope="col">Status</th>
                                <th scope="col">Registered</th>
                                {canDelete && (
                                  <th scope="col">
                                    <span className="visually-hidden">Delete</span>
                                  </th>
                                )}
                              </tr>
                            </thead>
                            <tbody>
                              {linesOf(bookings).map((line) => {
                                const first = line.first;
                                const label = line.bundle ? `${line.className} 4-class bundle` : line.className;
                                const check = lineStatus(line);
                                const allCancelled = line.bookings.every((b) => b.status === "CANCELLED");
                                const allPast = line.bookings.every((b) => new Date(b.startsAt).getTime() < now);
                                return (
                                  <tr
                                    key={line.key}
                                    className={
                                      allCancelled ? "booking--cancelled" : allPast ? "booking--past" : undefined
                                    }
                                  >
                                    <td className="stack-table__title">
                                      {line.className}
                                      {line.bundle && <span className="bundle-tag">4-class bundle</span>}
                                    </td>
                                    <td data-label={line.bundle ? "Dates" : "Date"}>
                                      {line.bundle ? (
                                        <ul className="bundle-dates">
                                          {line.bookings.map((b) => (
                                            <li
                                              key={b.id}
                                              className={b.status === "CANCELLED" ? "bundle-dates--cancelled" : undefined}
                                            >
                                              {line.mixed && `${b.className} · `}
                                              {shortDay(b.date)} · {b.time}
                                            </li>
                                          ))}
                                        </ul>
                                      ) : (
                                        <>
                                          {shortDay(first.date)} · {first.time}
                                        </>
                                      )}
                                    </td>
                                    <td data-label="Payment">{paymentText(first.paymentMethod)}</td>
                                    <td className="num" data-label="Price">
                                      {linePrice(line)}
                                      {line.bundle && first.price !== null && (
                                        <div className="muted bundle-each">
                                          {line.bookings.length} × {money(first.price)}
                                        </div>
                                      )}
                                    </td>
                                    {canMarkPayments ? (
                                      line.toPay.length > 0 ? (
                                        <>
                                          <td className="check" data-label="Paid">
                                            <input
                                              type="checkbox"
                                              aria-label={`${label}: paid`}
                                              checked={check === "VERIFIED"}
                                              disabled={busy === line.key}
                                              onChange={(e) => changePayment(s, line, "VERIFIED", e.target.checked)}
                                            />
                                          </td>
                                          <td className="check" data-label="Not paid">
                                            <input
                                              type="checkbox"
                                              aria-label={`${label}: not paid`}
                                              checked={check === "NOT_VERIFIED"}
                                              disabled={busy === line.key}
                                              onChange={(e) =>
                                                changePayment(s, line, "NOT_VERIFIED", e.target.checked)
                                              }
                                            />
                                          </td>
                                        </>
                                      ) : (
                                        <td colSpan={2} className="check muted" data-label="Payment check">
                                          Nothing to pay
                                        </td>
                                      )
                                    ) : (
                                      <td data-label="Payment check">
                                        {line.toPay.length > 0 ? (
                                          <span
                                            className={`check-tag check-tag--${(check ?? "PENDING").toLowerCase()}`}
                                          >
                                            {check ? PAYMENT_CHECK[check] : "Mixed"}
                                          </span>
                                        ) : (
                                          "—"
                                        )}
                                      </td>
                                    )}
                                    <td data-label="Status">{lineBookingStatus(line)}</td>
                                    <td data-label="Registered">{shortInstant(first.bookedAt)}</td>
                                    {canDelete && (
                                      <td className="stack-table__actions">
                                        <button
                                          type="button"
                                          className="slot-table__remove"
                                          aria-label={`Delete ${label}`}
                                          onClick={() => {
                                            setNotice(null);
                                            setDeleting({ kind: "line", student: s, line });
                                          }}
                                        >
                                          Delete
                                        </button>
                                      </td>
                                    )}
                                  </tr>
                                );
                              })}
                            </tbody>
                          </table>
                        </td>
                      </tr>
                    )}
                  </Fragment>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
      {students && students.length > 0 && (
        <p className="muted students__count">
          Showing {shown.length} of {students.length} students
          {filteringDates && " · Classes, Total, Payment check and the class lines count only the chosen class and dates"}
        </p>
      )}
      {confirming && (
        <PaymentConfirmModal
          change={confirming.change}
          onConfirm={() => void confirmPayment()}
          onCancel={() => setConfirming(null)}
        />
      )}
      {deleting?.kind === "line" && (
        <DeleteRegistrationModal
          title={deleting.line.bundle ? "Delete this 4-class bundle?" : "Delete this class registration?"}
          confirmLabel={deleting.line.bundle ? "Delete bundle" : "Delete registration"}
          onConfirm={confirmDelete}
          onCancel={() => setDeleting(null)}
        >
          <p>
            <strong>{deleting.student.name}</strong> ({deleting.student.email}):{" "}
            {deleting.line.className}
            {deleting.line.bundle && " 4-class bundle, all its classes"}
          </p>
          <ul className="bundle-dates">
            {deleting.line.bookings.map((b) => (
              <li key={b.id}>
                {deleting.line.mixed && `${b.className} · `}
                {shortDay(b.date)} · {b.time} · {priceText(b.price)}
                {b.toPay && ` · ${PAYMENT_CHECK[b.paymentStatus]}`}
              </li>
            ))}
          </ul>
          <p className="muted">Their spot{deleting.line.bookings.length === 1 ? "" : "s"} opens up for other students.</p>
        </DeleteRegistrationModal>
      )}
      {deleting?.kind === "student" && (
        <DeleteRegistrationModal
          title={`Delete ${deleting.student.name}?`}
          confirmLabel="Delete student"
          onConfirm={confirmDelete}
          onCancel={() => setDeleting(null)}
        >
          <p>
            This deletes <strong>{deleting.student.name}</strong> ({deleting.student.email}
            {deleting.student.phone ? `, ${deleting.student.phone}` : ""}) and{" "}
            <strong>
              all {deleting.student.bookings.length} of their registration
              {deleting.student.bookings.length === 1 ? "" : "s"}
            </strong>
            , paid ones included. Their spots open up for other students.
          </p>
        </DeleteRegistrationModal>
      )}
    </section>
  );
}
