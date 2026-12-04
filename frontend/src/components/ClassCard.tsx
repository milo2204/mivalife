import { useState } from "react";
import type { DanceClass } from "../types";
import RegisterModal from "./RegisterModal";

interface ClassCardProps {
  danceClass: DanceClass;
}

export default function ClassCard({ danceClass: c }: ClassCardProps) {
  const [registering, setRegistering] = useState(false);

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
      </dl>
      <ul className="slots" aria-label={`${c.name} times`}>
        {c.schedule.map((slot) => (
          <li key={slot}>{slot}</li>
        ))}
      </ul>
      <button type="button" className="btn btn--small card__register" onClick={() => setRegistering(true)}>
        Register
      </button>
      {registering && <RegisterModal danceClass={c} onClose={() => setRegistering(false)} />}
    </article>
  );
}
