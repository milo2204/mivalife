import { useMemo, useState } from "react";
import type { DanceClass, LoadStatus } from "../types";
import { useLang } from "../i18n";
import ClassCard from "./ClassCard";
import RegisterModal from "./RegisterModal";
import RescheduleModal from "./RescheduleModal";

/** The "All" filter (its label is translated; this key isn't a category name) */
const ALL = "";

interface ClassListProps {
  classes: DanceClass[];
  status: LoadStatus;
}

export default function ClassList({ classes, status }: ClassListProps) {
  const { t } = useLang();
  const [filter, setFilter] = useState<string>(ALL);
  // "Register Mixed Classes": one calendar with every class
  const [registeringMixed, setRegisteringMixed] = useState(false);
  // "Reschedule Classes": find your registration and move a class to another date
  const [rescheduling, setRescheduling] = useState(false);

  const categories = useMemo(() => [ALL, ...new Set(classes.map((c) => c.category))], [classes]);
  // A category from the other language (after switching) shows all classes
  const visible =
    filter === ALL || !categories.includes(filter) ? classes : classes.filter((c) => c.category === filter);
  const active = categories.includes(filter) ? filter : ALL;

  return (
    <section className="section" id="classes">
      <div className="container">
        <div className="section__head">
          <div className="section__title">
            <h2>{t.classes.title}</h2>
            {status === "ready" && classes.length > 0 && (
              <div className="section__actions">
                <button type="button" className="btn btn--small" onClick={() => setRegisteringMixed(true)}>
                  {t.classes.register}
                </button>
                <button type="button" className="btn btn--small btn--outline-light" onClick={() => setRescheduling(true)}>
                  {t.classes.reschedule}
                </button>
              </div>
            )}
          </div>
          {status === "ready" && (
            <div className="filters" role="tablist" aria-label={t.classes.filter}>
              {categories.map((category) => (
                <button
                  key={category || "all"}
                  type="button"
                  role="tab"
                  aria-selected={active === category}
                  className={active === category ? "chip chip--active" : "chip"}
                  onClick={() => setFilter(category)}
                >
                  {category === ALL ? t.classes.all : category}
                </button>
              ))}
            </div>
          )}
        </div>

        {status === "loading" && <p className="muted">{t.classes.loading}</p>}
        {status === "error" && <p className="notice notice--error">{t.classes.loadError}</p>}

        <div className="grid">
          {visible.map((c) => (
            <ClassCard key={c.id} danceClass={c} />
          ))}
        </div>

        {registeringMixed && <RegisterModal onClose={() => setRegisteringMixed(false)} />}
        {rescheduling && <RescheduleModal onClose={() => setRescheduling(false)} />}
      </div>
    </section>
  );
}
