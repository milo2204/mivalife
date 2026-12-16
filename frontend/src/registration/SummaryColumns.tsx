import { bundlesOf, money, totalText } from "../pricing";
import { longDate, shortDate } from "../components/calendarDates";
import { useLang } from "../i18n";
import type { BookedDate } from "../types";

// In the page's language (the payment and registration pages follow the EN | ES choice).

/** One date and its price on the right-hand side; withClass: start with the class name. */
function CostLine({ d, withClass = false }: { d: BookedDate; withClass?: boolean }) {
  const { t } = useLang();
  return (
    <li className="cost-line">
      <span>
        {withClass && <strong>{d.className} · </strong>}
        {shortDate(d.date, t.locale)} · {d.time}
      </span>
      <span className="cost-line__price">
        {d.rate === "FREE_FIRST_CLASS" ? t.summary.free : d.price === null ? t.summary.toConfirm : money(d.price)}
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
 * Right: what they cost. Each 4-class bundle (4 dates of classes with the same prices) is shown with its
 * subtotal; every other date is listed plainly (class, date, price). Total at the bottom.
 */
export default function SummaryColumns({ dates, total }: SummaryColumnsProps) {
  const { t } = useLang();
  const classNames = [...new Set(dates.map((d) => d.className))];
  const bundles = bundlesOf(dates);
  const singles = dates.filter((d) => d.bundle === null);

  return (
    <div className="summary__columns">
      {/* Left: the classes */}
      <section className="summary__panel" aria-labelledby="summary-classes">
        <h2 id="summary-classes">{t.summary.classes}</h2>
        {classNames.map((className) => {
          const classDates = dates.filter((d) => d.className === className);
          return (
            <div key={className} className="summary__class">
              <h3>
                {className}{" "}
                <span className="muted">{t.summary.count(classDates.length)}</span>
              </h3>
              <ul className="summary__dates">
                {classDates.map((d) => (
                  <li key={d.startsAt}>
                    {longDate(d.date, t.locale)} {t.summary.at} {d.time}
                  </li>
                ))}
              </ul>
            </div>
          );
        })}
      </section>

      {/* Right: the cost, bundles of 4 with a subtotal, the total at the bottom */}
      <section className="summary__panel summary__panel--cost" aria-labelledby="summary-cost">
        <h2 id="summary-cost">{t.summary.cost}</h2>
        <div className="summary__costs">
          {/* Full groups of 4 same-priced dates; a mixed bundle names the class on each line */}
          {bundles.map((b) => (
            <div key={b.number} className="bundle">
              <p className="bundle__title">
                {b.className && `${b.className} · `}
                {t.summary.bundle(bundles.length > 1 ? b.number : null)}
              </p>
              <ul className="cost-lines">
                {b.dates.map((d) => (
                  <CostLine key={`${d.startsAt}-${d.className}`} d={d} withClass={b.className === null} />
                ))}
              </ul>
              <p className="bundle__subtotal">
                <span>{t.summary.subtotal}</span>
                <strong>{b.subtotal === null ? t.summary.toConfirm : money(b.subtotal)}</strong>
              </p>
            </div>
          ))}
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
          <span>{t.summary.total}</span>
          <strong>{totalText(total, t.price)}</strong>
        </p>
        {dates.some((d) => d.rate === "FREE_FIRST_CLASS") && (
          <p className="muted summary__note">{t.summary.freeNote}</p>
        )}
      </section>
    </div>
  );
}
