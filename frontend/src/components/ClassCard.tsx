import { useState } from "react";
import type { ClassSlot, DanceClass } from "../types";
import RegisterModal from "./RegisterModal";
import { useLang } from "../i18n";

/** The class's next date over all its weekly times (soonest first), or undefined if none is coming up. */
function nextClass(slots: ClassSlot[]): ClassSlot | undefined {
  return slots
    .filter((s) => s.nextDate !== null && s.spotsLeft !== null)
    .sort((a, b) => (a.nextDate ?? "").localeCompare(b.nextDate ?? ""))[0];
}

interface ClassCardProps {
  danceClass: DanceClass;
}

export default function ClassCard({ danceClass: c }: ClassCardProps) {
  const { t } = useLang();
  const [registering, setRegistering] = useState(false);
  const next = nextClass(c.slots);

  return (
    <article className="card">
      <p className="card__category">{c.category}</p>
      <h3>{c.name}</h3>
      <p>{c.description}</p>
      <dl className="card__meta">
        <div>
          <dt>{t.card.level}</dt>
          <dd>{c.level}</dd>
        </div>
        <div>
          <dt>{t.card.length}</dt>
          <dd>{t.card.minutes(c.durationMin)}</dd>
        </div>
        {next && (
          <div className={next.spotsLeft === 0 ? "card__spots card__spots--full" : "card__spots"}>
            <dt>{t.card.spots}</dt>
            {/* "12 of 20" or "Full (0 of 20)" */}
            <dd title={t.card.spotsTitle}>{t.card.availability(next.spotsLeft ?? 0, next.capacity)}</dd>
          </div>
        )}
      </dl>
      <button type="button" className="btn btn--small card__register" onClick={() => setRegistering(true)}>
        {t.card.register}
      </button>
      {registering && <RegisterModal danceClass={c} onClose={() => setRegistering(false)} />}
    </article>
  );
}
