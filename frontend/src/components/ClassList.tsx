import { useMemo, useState } from "react";
import type { DanceClass, LoadStatus } from "../types";
import ClassCard from "./ClassCard";

const ALL = "All";

interface ClassListProps {
  classes: DanceClass[];
  status: LoadStatus;
}

export default function ClassList({ classes, status }: ClassListProps) {
  const [filter, setFilter] = useState<string>(ALL);

  const categories = useMemo(() => [ALL, ...new Set(classes.map((c) => c.category))], [classes]);
  const visible = filter === ALL ? classes : classes.filter((c) => c.category === filter);

  return (
    <section className="section" id="classes">
      <div className="container">
        <div className="section__head">
          <h2>Classes</h2>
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
      </div>
    </section>
  );
}
