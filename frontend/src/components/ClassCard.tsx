import { useState } from "react";
import type { ClassSlot, DanceClass } from "../types";
import RegisterModal from "./RegisterModal";

/** The class's next date over all its weekly times (soonest first), or undefined if none is coming up. */
function nextClass(slots: ClassSlot[]): ClassSlot | undefined {
  return slots
    .filter((s) => s.nextDate !== null && s.spotsLeft !== null)
    .sort((a, b) => (a.nextDate ?? "").localeCompare(b.nextDate ?? ""))[0];
}

/** For the meta row: "12 of 20" or "Full (0 of 20)" */
function availabilityText(slot: ClassSlot): string {
  return slot.spotsLeft === 0 ? `Full (0 of ${slot.capacity})` : `${slot.spotsLeft} of ${slot.capacity}`;
}

interface ClassCardProps {
  danceClass: DanceClass;
}

export default function ClassCard({ danceClass: c }: ClassCardProps) {
  const [registering, setRegistering] = useState(false);
  const next = nextClass(c.slots);

  return (
    <article className="card">
      <p className="card__category">{c.category}</p>
      <h3>{c.name}</h3>
      <p>{c.description}</p>
      <dl className="card__meta">
        <div>
          <dt>Level</dt>
          <dd>{c.level}</dd>
        </div>
        <div>
          <dt>Length</dt>
          <dd>{c.durationMin} min</dd>
        </div>
        {next && (
          <div className={next.spotsLeft === 0 ? "card__spots card__spots--full" : "card__spots"}>
            <dt>Spots available</dt>
            <dd title="For the next class">{availabilityText(next)}</dd>
          </div>
        )}
      </dl>
      <button type="button" className="btn btn--small card__register" onClick={() => setRegistering(true)}>
        Register
      </button>
      {registering && <RegisterModal danceClass={c} onClose={() => setRegistering(false)} />}
    </article>
  );
}
