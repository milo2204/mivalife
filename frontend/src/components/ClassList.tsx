import { useMemo, useState } from "react";
import type { DanceClass, LoadStatus } from "../types";
import ClassCard from "./ClassCard";
import RegisterModal from "./RegisterModal";
import RescheduleModal from "./RescheduleModal";

const ALL = "All";

interface ClassListProps {
  classes: DanceClass[];
  status: LoadStatus;
}

export default function ClassList({ classes, status }: ClassListProps) {
  const [filter, setFilter] = useState<string>(ALL);
  // "Register Mixed Classes": one calendar with every class
  const [registeringMixed, setRegisteringMixed] = useState(false);
  // "Reschedule Classes": find your registration and move a class to another date
  const [rescheduling, setRescheduling] = useState(false);

  const categories = useMemo(() => [ALL, ...new Set(classes.map((c) => c.category))], [classes]);
  const visible = filter === ALL ? classes : classes.filter((c) => c.category === filter);

  return (
    <section className="section" id="classes">
      <div className="container">
        <div className="section__head">
          <div className="section__title">
            <h2>Classes</h2>
            {status === "ready" && classes.length > 0 && (
              <div className="section__actions">
                <button type="button" className="btn btn--small" onClick={() => setRegisteringMixed(true)}>
                  Register Classes
                </button>
                <button type="button" className="btn btn--small btn--outline-light" onClick={() => setRescheduling(true)}>
                  Reschedule Classes
                </button>
              </div>
            )}
          </div>
          {status === "ready" && (
            <div className="filters" role="tablist" aria-label="Filter classes">
              {categories.map((category) => (
                <button
                  key={category}
                  type="button"
                  role="tab"
                  aria-selected={filter === category}
                  className={filter === category ? "chip chip--active" : "chip"}
                  onClick={() => setFilter(category)}
                >
                  {category}
                </button>
              ))}
            </div>
          )}
        </div>

        {status === "loading" && <p className="muted">Loading classes…</p>}
        {status === "error" && (
          <p className="notice notice--error">
            We couldn't load the class list right now. Please refresh the page in a minute.
          </p>
        )}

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
