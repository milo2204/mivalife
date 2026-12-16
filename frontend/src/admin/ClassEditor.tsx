import { useState, type FormEvent } from "react";
import type { AdminClass, AdminOptions, ClassForm } from "./adminTypes";

interface ClassEditorProps {
  /** the class being edited; undefined = adding a new one */
  initial?: AdminClass;
  options: AdminOptions;
  onSave: (form: ClassForm) => Promise<void>;
  onCancel: () => void;
}

/** Form to add a class or edit one. */
export default function ClassEditor({ initial, options, onSave, onCancel }: ClassEditorProps) {
  const [form, setForm] = useState<ClassForm>(() => ({
    slug: initial?.slug ?? "",
    name: initial?.name ?? "",
    categoryId: initial?.categoryId ?? options.categories[0]?.id ?? 0,
    description: initial?.description ?? "",
    level: initial?.level ?? "All levels",
    durationMin: initial?.durationMin ?? 60,
    defaultCapacity: initial?.defaultCapacity ?? 20,
    price: initial?.price ?? null,
    price4Classes: initial?.price4Classes ?? null,
    active: initial?.active ?? true,
    nameEs: initial?.nameEs ?? "",
    descriptionEs: initial?.descriptionEs ?? "",
    levelEs: initial?.levelEs ?? "",
    registerMixed: initial?.registerMixed ?? false,
  }));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function set<K extends keyof ClassForm>(key: K, value: ClassForm[K]) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onSave(form);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong.");
      setBusy(false);
    }
  }

  return (
    <form className="form admin-form" onSubmit={submit}>
      <label>
        Name
        <input value={form.name} onChange={(e) => set("name", e.target.value)} required maxLength={100} />
      </label>
      {initial ? (
        <label>
          Web id <span className="muted">(can't change)</span>
          <input value={form.slug} disabled />
        </label>
      ) : (
        <label>
          <span>
            Web id <span className="muted">(optional, e.g. salsa-cubana)</span>
          </span>
          <input
            value={form.slug}
            onChange={(e) => set("slug", e.target.value.toLowerCase())}
            pattern="[a-z0-9]+(-[a-z0-9]+)*"
            title="Lowercase letters, digits and dashes, e.g. hip-hop"
            maxLength={60}
            placeholder="made from the name"
          />
        </label>
      )}
      <label>
        Category
        <select value={form.categoryId} onChange={(e) => set("categoryId", Number(e.target.value))} required>
          {options.categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      </label>
      <label>
        Level
        <input value={form.level} onChange={(e) => set("level", e.target.value)} required maxLength={60} />
      </label>
      <label>
        Duration (minutes)
        <input
          type="number"
          min={5}
          max={480}
          value={form.durationMin}
          onChange={(e) => set("durationMin", Number(e.target.value))}
          required
        />
      </label>
      <label>
        Spots per class
        <input
          type="number"
          min={1}
          max={500}
          value={form.defaultCapacity}
          onChange={(e) => set("defaultCapacity", Number(e.target.value))}
          required
        />
      </label>
      <label>
        <span>
          Price per class <span className="muted">(US$)</span>
        </span>
        <span className="admin-money">
          <span aria-hidden="true">$</span>
          <input
            type="number"
            inputMode="decimal"
            min={0}
            max={999999.99}
            step={0.01}
            placeholder="18.00"
            value={form.price ?? ""}
            onChange={(e) => set("price", e.target.value === "" ? null : Number(e.target.value))}
            required
            aria-label="Price per class in US dollars"
          />
        </span>
      </label>
      <label>
        <span>
          Cost per 4 classes <span className="muted">(US$ each class, when taking 4)</span>
        </span>
        <span className="admin-money">
          <span aria-hidden="true">$</span>
          <input
            type="number"
            inputMode="decimal"
            min={0}
            max={999999.99}
            step={0.01}
            placeholder="16.00"
            value={form.price4Classes ?? ""}
            onChange={(e) => set("price4Classes", e.target.value === "" ? null : Number(e.target.value))}
            required
            aria-label="Cost of each class when taking 4 classes, in US dollars"
          />
        </span>
      </label>
      <label className="form__full">
        Description
        <textarea
          value={form.description}
          onChange={(e) => set("description", e.target.value)}
          required
          maxLength={1000}
          rows={3}
        />
      </label>
      <fieldset className="form__full admin-spanish">
        <legend>
          Spanish <span className="muted">(optional: shown when visitors switch the website to Español; empty = the
          English text above)</span>
        </legend>
        <label>
          Name in Spanish
          <input
            value={form.nameEs}
            onChange={(e) => set("nameEs", e.target.value)}
            maxLength={100}
            placeholder={form.name || "e.g. Bachata"}
            lang="es"
          />
        </label>
        <label>
          Level in Spanish
          <input
            value={form.levelEs}
            onChange={(e) => set("levelEs", e.target.value)}
            maxLength={60}
            placeholder="e.g. Todos los niveles"
            lang="es"
          />
        </label>
        <label className="form__full">
          Description in Spanish
          <textarea
            value={form.descriptionEs}
            onChange={(e) => set("descriptionEs", e.target.value)}
            maxLength={1000}
            rows={3}
            lang="es"
          />
        </label>
      </fieldset>
      <fieldset className="form__full admin-card-button">
        <legend>Button on the class card</legend>
        <label className="admin-check">
          <input
            type="radio"
            name="registerMixed"
            checked={!form.registerMixed}
            onChange={() => set("registerMixed", false)}
          />
          <span>
            Register <span className="muted">(opens this class's calendar only)</span>
          </span>
        </label>
        <label className="admin-check">
          <input
            type="radio"
            name="registerMixed"
            checked={form.registerMixed}
            onChange={() => set("registerMixed", true)}
          />
          <span>
            Register mixed classes <span className="muted">(opens one calendar with every class)</span>
          </span>
        </label>
      </fieldset>
      <label className="form__full admin-check">
        <input type="checkbox" checked={form.active} onChange={(e) => set("active", e.target.checked)} />
        Show on the website and allow registration
      </label>
      <div className="form__full admin-form__actions">
        <button type="button" className="btn btn--ghost btn--small" onClick={onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn btn--small" disabled={busy}>
          {busy ? "Saving…" : initial ? "Save changes" : "Add class"}
        </button>
      </div>
      {error && <p className="notice notice--error form__full">{error}</p>}
    </form>
  );
}
