import { useState } from "react";
import type { ClassSlot, DanceClass } from "../types";
import RegisterModal from "./RegisterModal";
import { useLang } from "../i18n";

const DAY_INDEX: Record<ClassSlot["day"], number> = {
  MONDAY: 0, TUESDAY: 1, WEDNESDAY: 2, THURSDAY: 3, FRIDAY: 4, SATURDAY: 5, SUNDAY: 6,
};

/** "19:00:00" -> "7pm", "19:30:00" -> "7:30pm" */
function shortTime(time: string): string {
  const [h = 0, m = 0] = time.split(":").map(Number);
  const hour12 = h % 12 === 0 ? 12 : h % 12;
  return `${hour12}${m === 0 ? "" : `:${String(m).padStart(2, "0")}`}${h < 12 ? "am" : "pm"}`;
}

/** "Tuesday 7pm - 8pm" ("martes 7pm - 8pm" in Spanish) */
function slotText(slot: ClassSlot, locale: string): string {
  // January 2, 2023 was a Monday: add the weekday's index to get its name in the page's language
  const weekday = new Date(2023, 0, 2 + DAY_INDEX[slot.day]).toLocaleDateString(locale, { weekday: "long" });
  return `${weekday} ${shortTime(slot.startTime)} - ${shortTime(slot.endTime)}`;
}

interface ClassCardProps {
  danceClass: DanceClass;
}

export default function ClassCard({ danceClass: c }: ClassCardProps) {
  const { t } = useLang();
  const [registering, setRegistering] = useState(false);

  return (
    <article className="card">
      {/* alt="": the class's name follows right below, so the photo adds nothing for screen readers */}
      {c.imageUrl && <img className="card__image" src={c.imageUrl} alt="" loading="lazy" decoding="async" />}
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
        {c.slots.length > 0 && (
          <div>
            <dt>{t.card.schedule}</dt>
            {/* one line per weekly time */}
            {c.slots.map((s) => (
              <dd key={s.label}>{slotText(s, t.locale)}</dd>
            ))}
          </div>
        )}
      </dl>
      {/* The admin page picks the button: this class's calendar, or one calendar with every class */}
      <button type="button" className="btn btn--small card__register" onClick={() => setRegistering(true)}>
        {c.registerMixed ? t.card.registerMixed : t.card.register}
      </button>
      {registering && (
        <RegisterModal danceClass={c.registerMixed ? undefined : c} onClose={() => setRegistering(false)} />
      )}
    </article>
  );
}
