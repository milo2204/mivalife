import { useEffect, useState } from "react";
import { addClass, addSlot, getClasses, getOptions, removeSlot, updateClass } from "./adminApi";
import type { AdminClass, AdminOptions, AdminSlot, ClassForm, ClassUsage } from "./adminTypes";
import { dayName, money, shortDay, time12 } from "./format";
import ClassEditor from "./ClassEditor";
import ClassPhotoEditor from "./ClassPhotoEditor";
import DeleteClassModal from "./DeleteClassModal";
import SlotEditor from "./SlotEditor";

interface ClassesPanelProps {
  /** the user has schedules.manage */
  canEditTimes: boolean;
  onError: (error: unknown) => string;
}

/** What is being edited: nothing, the "add class" form, a class's details, or a new time for a class. */
type Editing = null | { kind: "newClass" } | { kind: "class"; id: number } | { kind: "slot"; classId: number };

function toForm(c: AdminClass): ClassForm {
  return {
    slug: c.slug,
    name: c.name,
    categoryId: c.categoryId,
    description: c.description,
    level: c.level,
    durationMin: c.durationMin,
    defaultCapacity: c.defaultCapacity,
    price: c.price,
    price4Classes: c.price4Classes,
    active: c.active,
    nameEs: c.nameEs ?? "",
    descriptionEs: c.descriptionEs ?? "",
    levelEs: c.levelEs ?? "",
    registerMixed: c.registerMixed,
  };
}

/** Classes and their weekly times. */
export default function ClassesPanel({ canEditTimes, onError }: ClassesPanelProps) {
  const [classes, setClasses] = useState<AdminClass[] | null>(null);
  const [options, setOptions] = useState<AdminOptions | null>(null);
  const [editing, setEditing] = useState<Editing>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  /** the class whose Delete was clicked: the confirmation modal is open */
  const [deleting, setDeleting] = useState<AdminClass | null>(null);

  function deleted(usage: ClassUsage) {
    setClasses((list) => list?.filter((c) => c.id !== usage.id) ?? null);
    // close an open editor of the deleted class
    setEditing((e) =>
      (e?.kind === "class" && e.id === usage.id) || (e?.kind === "slot" && e.classId === usage.id) ? null : e,
    );
    setDeleting(null);
    setError(null);
    setNotice(
      usage.registrations === 0
        ? `Deleted ${usage.name}.`
        : `Deleted ${usage.name} and its ${usage.registrations} registration${usage.registrations === 1 ? "" : "s"}.`,
    );
  }

  useEffect(() => {
    Promise.all([getClasses(), getOptions()])
      .then(([c, o]) => {
        setClasses(c);
        setOptions(o);
      })
      .catch((e: unknown) => setError(onError(e)));
  }, [onError]);

  function replace(updated: AdminClass) {
    setClasses((list) => {
      if (!list) return [updated];
      return list.some((c) => c.id === updated.id)
        ? list.map((c) => (c.id === updated.id ? updated : c))
        : [...list, updated];
    });
  }

  /** Runs a change; a failed one is reported by the form, so this rethrows after onError. */
  async function save(change: () => Promise<AdminClass>) {
    try {
      replace(await change());
      setEditing(null);
    } catch (e) {
      throw new Error(onError(e));
    }
  }

  async function toggleActive(c: AdminClass) {
    setError(null);
    try {
      replace(await updateClass(c.id, { ...toForm(c), active: !c.active }));
    } catch (e) {
      setError(onError(e));
    }
  }

  async function remove(c: AdminClass, slot: AdminSlot) {
    const label = `${dayName(slot.dayOfWeek)}s ${time12(slot.startTime)}`;
    if (!window.confirm(`Remove ${label} from ${c.name}? No new dates will be offered. Bookings already made stay.`)) {
      return;
    }
    setError(null);
    try {
      replace(await removeSlot(slot.id));
    } catch (e) {
      setError(onError(e));
    }
  }

  return (
    <section className="admin-card">
      <div className="admin-card__head">
        <div>
          <h2>Classes</h2>
          <p className="muted">Changes show on the website right away. Hidden classes can't be booked.</p>
        </div>
        {options && editing?.kind !== "newClass" && (
          <button type="button" className="btn btn--small" onClick={() => setEditing({ kind: "newClass" })}>
            Add class
          </button>
        )}
      </div>

      {error && <p className="notice notice--error">{error}</p>}
      {notice && <p className="notice notice--ok">{notice}</p>}
      {!classes && !error && <p className="muted">Loading…</p>}

      {deleting && (
        <DeleteClassModal
          danceClass={deleting}
          onDeleted={deleted}
          onCancel={() => setDeleting(null)}
          onError={onError}
        />
      )}

      {options && editing?.kind === "newClass" && (
        <div className="admin-class admin-class--new">
          <h3>New class</h3>
          <ClassEditor
            options={options}
            onSave={(form) => save(() => addClass(form))}
            onCancel={() => setEditing(null)}
          />
        </div>
      )}

      {classes?.map((c) => {
        const activeSlots = c.schedules.filter((s) => s.active);
        const removedSlots = c.schedules.filter((s) => !s.active);
        return (
          <article key={c.id} className={c.active ? "admin-class" : "admin-class admin-class--hidden"}>
            <div className="admin-class__head">
              <div>
                <h3>
                  {c.name} {!c.active && <span className="badge">Hidden</span>}
                </h3>
                <p className="muted admin-class__meta">
                  {c.price === null ? (
                    <span className="admin-class__no-price">No price set</span>
                  ) : (
                    <strong>{money(c.price)} per class</strong>
                  )}{" "}
                  ·{" "}
                  {c.price4Classes === null ? (
                    <span className="admin-class__no-price">No 4-class cost set</span>
                  ) : (
                    <strong>{money(c.price4Classes)} per class when taking 4</strong>
                  )}{" "}
                  · {c.categoryName} · {c.level} · {c.durationMin} min · {c.defaultCapacity} spots · card button:{" "}
                  {c.registerMixed ? "Register mixed classes" : "Register"} · id{" "}
                  <code>{c.slug}</code>
                </p>
              </div>
              <div className="admin-class__actions">
                <button
                  type="button"
                  className="btn btn--ghost btn--small"
                  onClick={() => setEditing({ kind: "class", id: c.id })}
                >
                  Edit
                </button>
                <button type="button" className="btn btn--ghost btn--small" onClick={() => toggleActive(c)}>
                  {c.active ? "Hide" : "Show"}
                </button>
                <button
                  type="button"
                  className="btn btn--ghost btn--small btn--ghost-danger"
                  onClick={() => {
                    setNotice(null);
                    setDeleting(c);
                  }}
                >
                  Delete
                </button>
              </div>
            </div>

            <ClassPhotoEditor danceClass={c} onChange={replace} onError={onError} />

            {options && editing?.kind === "class" && editing.id === c.id ? (
              <ClassEditor
                initial={c}
                options={options}
                onSave={(form) => save(() => updateClass(c.id, form))}
                onCancel={() => setEditing(null)}
              />
            ) : (
              <p className="admin-class__description">{c.description}</p>
            )}

            <h4>Weekly times</h4>
            {activeSlots.length === 0 ? (
              <p className="muted">No weekly times yet: students can't book this class.</p>
            ) : (
              <table className="slot-table stack-table">
                <thead>
                  <tr>
                    <th>Day</th>
                    <th>Time</th>
                    <th>Instructor</th>
                    <th>Minutes</th>
                    <th>Spots</th>
                    <th>Runs</th>
                    {canEditTimes && <th aria-label="Actions" />}
                  </tr>
                </thead>
                <tbody>
                  {activeSlots.map((s) => (
                    <tr key={s.id}>
                      <td data-label="Day">{dayName(s.dayOfWeek)}</td>
                      <td data-label="Time">{time12(s.startTime)}</td>
                      <td data-label="Instructor">{s.instructorName ?? <span className="muted">Not set</span>}</td>
                      <td data-label="Minutes">{s.durationMin ?? c.durationMin}</td>
                      <td data-label="Spots">{s.capacity ?? c.defaultCapacity}</td>
                      <td data-label="Runs">
                        from {shortDay(s.validFrom)}
                        {s.validUntil ? ` to ${shortDay(s.validUntil)}` : ""}
                      </td>
                      {canEditTimes && (
                        <td className="stack-table__actions">
                          <button type="button" className="slot-table__remove" onClick={() => remove(c, s)}>
                            Remove
                          </button>
                        </td>
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
            {removedSlots.length > 0 && (
              <p className="muted slot-table__removed">
                Removed:{" "}
                {removedSlots.map((s) => `${dayName(s.dayOfWeek)} ${time12(s.startTime)}`).join(", ")}
              </p>
            )}

            {canEditTimes &&
              options &&
              (editing?.kind === "slot" && editing.classId === c.id ? (
                <SlotEditor
                  danceClass={c}
                  options={options}
                  onSave={(form) => save(() => addSlot(c.id, form))}
                  onCancel={() => setEditing(null)}
                />
              ) : (
                <button
                  type="button"
                  className="btn btn--ghost btn--small"
                  onClick={() => setEditing({ kind: "slot", classId: c.id })}
                >
                  Add a weekly time
                </button>
              ))}
          </article>
        );
      })}
    </section>
  );
}
