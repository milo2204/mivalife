import { useState, type FormEvent } from "react";
import type { AdminClass, AdminOptions, SlotForm } from "./adminTypes";
import { DAYS } from "./format";

interface SlotEditorProps {
  danceClass: AdminClass;
  options: AdminOptions;
  onSave: (form: SlotForm) => Promise<void>;
  onCancel: () => void;
}

/** Form to add a weekly time to a class, e.g. Tuesdays 7:30 PM. */
export default function SlotEditor({ danceClass, options, onSave, onCancel }: SlotEditorProps) {
  const [day, setDay] = useState(1);
  const [start, setStart] = useState("18:00");
  const [instructorId, setInstructorId] = useState("");
  const [duration, setDuration] = useState("");
  const [capacity, setCapacity] = useState("");
  const [from, setFrom] = useState("");
  const [until, setUntil] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onSave({
        dayOfWeek: day,
        startTime: start,
        instructorId: instructorId ? Number(instructorId) : null,
        durationMin: duration ? Number(duration) : null,
        capacity: capacity ? Number(capacity) : null,
        validFrom: from || null,
        validUntil: until || null,
      });
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong.");
      setBusy(false);
    }
  }

  return (
    <form className="form admin-form admin-form--slot" onSubmit={submit}>
      <label>
        Day
        <select value={day} onChange={(e) => setDay(Number(e.target.value))}>
          {DAYS.map((name, i) => (
            <option key={name} value={i + 1}>
              {name}
            </option>
          ))}
        </select>
      </label>
      <label>
        Start time
        <input type="time" value={start} onChange={(e) => setStart(e.target.value)} required />
      </label>
      <label>
        Instructor
        <select value={instructorId} onChange={(e) => setInstructorId(e.target.value)}>
          <option value="">Not set</option>
          {options.instructors.map((i) => (
            <option key={i.id} value={i.id}>
              {i.name}
            </option>
          ))}
        </select>
      </label>
      <label>
        <span>
          Minutes <span className="muted">(default {danceClass.durationMin})</span>
        </span>
        <input type="number" min={5} max={480} value={duration} onChange={(e) => setDuration(e.target.value)} />
      </label>
      <label>
        <span>
          Spots <span className="muted">(default {danceClass.defaultCapacity})</span>
        </span>
        <input type="number" min={1} max={500} value={capacity} onChange={(e) => setCapacity(e.target.value)} />
      </label>
      <label>
        <span>
          Starts <span className="muted">(default today)</span>
        </span>
        <input type="date" value={from} onChange={(e) => setFrom(e.target.value)} />
      </label>
      <label>
        <span>
          Ends <span className="muted">(optional)</span>
        </span>
        <input type="date" value={until} min={from || undefined} onChange={(e) => setUntil(e.target.value)} />
      </label>
      <div className="form__full admin-form__actions">
        <button type="button" className="btn btn--ghost btn--small" onClick={onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn btn--small" disabled={busy}>
          {busy ? "Adding…" : "Add time"}
        </button>
      </div>
      {error && <p className="notice notice--error form__full">{error}</p>}
    </form>
  );
}
