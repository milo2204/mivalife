import { groupCosts, money, totalText } from "../pricing";
import type { BookedDate } from "../types";

/** "2026-12-08" -> "Tuesday, December 8" */
function longDate(date: string): string {
  const [year = 1970, month = 1, day = 1] = date.split("-").map(Number);
  return new Date(year, month - 1, day).toLocaleDateString("en-US", { weekday: "long", month: "long", day: "numeric" });
}

/** "2026-12-08" -> "Tue, Dec 8" */
function shortDate(date: string): string {
  const [year = 1970, month = 1, day = 1] = date.split("-").map(Number);
  return new Date(year, month - 1, day).toLocaleDateString("en-US", { weekday: "short", month: "short", day: "numeric" });
}

/** One date and its price on the right-hand side; withClass: start with the class name. */
function CostLine({ d, withClass = false }: { d: BookedDate; withClass?: boolean }) {
  return (
    <li className="cost-line">
      <span>
        {withClass && <strong>{d.className} · </strong>}
        {shortDate(d.date)} · {d.time}
      </span>
      <span className="cost-line__price">
        {d.rate === "FREE_FIRST_CLASS" ? "Free" : d.price === null ? "To be confirmed" : money(d.price)}
      </span>
    </li>
  );
}

interface SummaryColumnsProps {
  /** priced dates, soonest first */
  dates: BookedDate[];
  total: number | null;
}

/**
 * The two columns of the payment page and the registration summary. Left: the classes.
 * Right: what they cost. Only when the student picked 4 dates of the same class are those shown as a
 * bundle with its subtotal; every other date is listed plainly (class, date, price). Total at the bottom.
 */
export default function SummaryColumns({ dates, total }: SummaryColumnsProps) {
  const costs = groupCosts(dates);
  const singles = dates.filter((d) => d.bundle === null);

  return (
    <div className="summary__columns">
      {/* Left: the classes */}
      <section className="summary__panel" aria-labelledby="summary-classes">
        <h2 id="summary-classes">Your classes</h2>
        {costs.map(({ className }) => {
          const classDates = dates.filter((d) => d.className === className);
          return (
            <div key={className} className="summary__class">
              <h3>
                {className}{" "}
                <span className="muted">
                  ({classDates.length} {classDates.length === 1 ? "class" : "classes"})
                </span>
              </h3>
              <ul className="summary__dates">
                {classDates.map((d) => (
                  <li key={d.startsAt}>
                    {longDate(d.date)} at {d.time}
                  </li>
                ))}
              </ul>
            </div>
          );
        })}
      </section>

      {/* Right: the cost, bundles of 4 with a subtotal, the total at the bottom */}
      <section className="summary__panel summary__panel--cost" aria-labelledby="summary-cost">
        <h2 id="summary-cost">Cost</h2>
        <div className="summary__costs">
          {/* Only full groups of 4 dates of one class are bundled */}
          {costs.flatMap((c) =>
            c.bundles.map((b) => (
              <div key={`${c.className}-${b.number}`} className="bundle">
                <p className="bundle__title">
                  {c.className} · 4-class bundle{c.bundles.length > 1 ? ` ${b.number}` : ""}
                </p>
                <ul className="cost-lines">
                  {b.dates.map((d) => (
                    <CostLine key={d.startsAt} d={d} />
                  ))}
                </ul>
                <p className="bundle__subtotal">
                  <span>Subtotal</span>
                  <strong>{b.subtotal === null ? "To be confirmed" : money(b.subtotal)}</strong>
                </p>
              </div>
            )),
          )}
          {/* Everything else: one list of all the other picked classes, soonest first */}
          {singles.length > 0 && (
            <ul className="cost-lines">
              {singles.map((d) => (
                <CostLine key={`${d.startsAt}-${d.className}`} d={d} withClass />
              ))}
            </ul>
          )}
        </div>
        <p className="summary__total">
          <span>Total</span>
          <strong>{totalText(total)}</strong>
        </p>
        {dates.some((d) => d.rate === "FREE_FIRST_CLASS") && (
          <p className="muted summary__note">Your first class of each class is free.</p>
        )}
      </section>
    </div>
  );
}
