import { useEffect, useRef, useState, type FormEvent } from "react";
import { addCategory, deleteCategory, getCategories, updateCategory } from "./adminApi";
import type { AdminCategory, CategoryForm } from "./adminTypes";

interface CategoriesPanelProps {
  onError: (error: unknown) => string;
}

/** What is being edited: nothing, the "add category" form, or one category. */
type Editing = null | { kind: "new" } | { kind: "category"; id: number };

/** Class categories: the groups the website uses to filter classes ("Barre & Ballet", "Latin & Urban"). */
export default function CategoriesPanel({ onError }: CategoriesPanelProps) {
  const [categories, setCategories] = useState<AdminCategory[] | null>(null);
  const [editing, setEditing] = useState<Editing>(null);
  const [deleting, setDeleting] = useState<AdminCategory | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    getCategories()
      .then(setCategories)
      .catch((e: unknown) => setError(onError(e)));
  }, [onError]);

  /** Runs a change from a form; a failed one is shown by the form, so this rethrows. */
  async function save(change: () => Promise<AdminCategory[]>, message: string) {
    try {
      setCategories(await change());
      setEditing(null);
      setError(null);
      setNotice(message);
    } catch (e) {
      throw new Error(onError(e));
    }
  }

  return (
    <section className="admin-card">
      <div className="admin-card__head">
        <div>
          <h2>Categories</h2>
          <p className="muted">
            The groups the website uses to filter classes. Pick a class's category with Edit on the Classes page.
          </p>
        </div>
        {editing?.kind !== "new" && (
          <button
            type="button"
            className="btn btn--small"
            onClick={() => {
              setNotice(null);
              setEditing({ kind: "new" });
            }}
          >
            Add category
          </button>
        )}
      </div>

      {error && <p className="notice notice--error">{error}</p>}
      {notice && <p className="notice notice--ok">{notice}</p>}
      {!categories && !error && <p className="muted">Loading…</p>}

      {editing?.kind === "new" && (
        <div className="admin-class admin-class--new">
          <h3>New category</h3>
          <CategoryEditor
            onSave={(form) => save(() => addCategory(form), `Added ${form.name.trim()}.`)}
            onCancel={() => setEditing(null)}
          />
        </div>
      )}

      {categories && categories.length === 0 && <p className="muted">No categories yet.</p>}
      {categories && categories.length > 0 && (
        <table className="slot-table category-table stack-table">
          <thead>
            <tr>
              <th>Order</th>
              <th>Name</th>
              <th>Web id</th>
              <th>Classes</th>
              <th aria-label="Actions" />
            </tr>
          </thead>
          <tbody>
            {categories.map((c) =>
              editing?.kind === "category" && editing.id === c.id ? (
                <tr key={c.id}>
                  <td colSpan={5}>
                    <CategoryEditor
                      initial={c}
                      onSave={(form) => save(() => updateCategory(c.id, form), `Saved ${form.name.trim()}.`)}
                      onCancel={() => setEditing(null)}
                    />
                  </td>
                </tr>
              ) : (
                <tr key={c.id}>
                  <td data-label="Order">{c.sortOrder}</td>
                  <td className="stack-table__title">
                    <strong>{c.name}</strong>
                    {c.nameEs && (
                      <div className="muted" lang="es">
                        ES: {c.nameEs}
                      </div>
                    )}
                  </td>
                  <td data-label="Web id">
                    <code>{c.slug}</code>
                  </td>
                  <td data-label="Classes">
                    {c.classes.length === 0 ? <span className="muted">None</span> : c.classes.join(", ")}
                  </td>
                  <td className="category-table__actions">
                    <button
                      type="button"
                      className="btn btn--ghost btn--small"
                      onClick={() => {
                        setNotice(null);
                        setEditing({ kind: "category", id: c.id });
                      }}
                    >
                      Edit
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
                  </td>
                </tr>
              ),
            )}
          </tbody>
        </table>
      )}

      {deleting && (
        <DeleteCategoryModal
          category={deleting}
          onDeleted={(list) => {
            setCategories(list);
            setEditing((e) => (e?.kind === "category" && e.id === deleting.id ? null : e));
            setDeleting(null);
            setError(null);
            setNotice(`Deleted ${deleting.name}.`);
          }}
          onCancel={() => setDeleting(null)}
          onError={onError}
        />
      )}
    </section>
  );
}

interface CategoryEditorProps {
  /** the category being edited; undefined = adding a new one */
  initial?: AdminCategory;
  onSave: (form: CategoryForm) => Promise<void>;
  onCancel: () => void;
}

/** Form to add a category or edit one. */
function CategoryEditor({ initial, onSave, onCancel }: CategoryEditorProps) {
  const [form, setForm] = useState<CategoryForm>(() => ({
    slug: initial?.slug ?? "",
    name: initial?.name ?? "",
    sortOrder: initial?.sortOrder ?? null,
    nameEs: initial?.nameEs ?? "",
  }));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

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
        <input
          value={form.name}
          onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))}
          required
          maxLength={100}
          placeholder="Latin & Urban"
          autoFocus
        />
      </label>
      <label>
        <span>
          Name in Spanish <span className="muted">(optional; empty = the English name)</span>
        </span>
        <input
          value={form.nameEs}
          onChange={(e) => setForm((f) => ({ ...f, nameEs: e.target.value }))}
          maxLength={100}
          placeholder="Latino y Urbano"
          lang="es"
        />
      </label>
      {initial ? (
        <label>
          Web id <span className="muted">(can't change)</span>
          <input value={form.slug} disabled />
        </label>
      ) : (
        <label>
          <span>
            Web id <span className="muted">(optional, e.g. latin-urban)</span>
          </span>
          <input
            value={form.slug}
            onChange={(e) => setForm((f) => ({ ...f, slug: e.target.value.toLowerCase() }))}
            pattern="[a-z0-9]+(-[a-z0-9]+)*"
            title="Lowercase letters, digits and dashes, e.g. latin-urban"
            maxLength={60}
            placeholder="made from the name"
          />
        </label>
      )}
      <label>
        <span>
          Order <span className="muted">(lowest shows first{initial ? "" : "; empty = last"})</span>
        </span>
        <input
          type="number"
          min={0}
          max={9999}
          value={form.sortOrder ?? ""}
          onChange={(e) => setForm((f) => ({ ...f, sortOrder: e.target.value === "" ? null : Number(e.target.value) }))}
          required={Boolean(initial)}
        />
      </label>
      <div className="form__full admin-form__actions">
        <button type="button" className="btn btn--ghost btn--small" onClick={onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn btn--small" disabled={busy}>
          {busy ? "Saving…" : initial ? "Save changes" : "Add category"}
        </button>
      </div>
      {error && <p className="notice notice--error form__full">{error}</p>}
    </form>
  );
}

interface DeleteCategoryModalProps {
  category: AdminCategory;
  onDeleted: (categories: AdminCategory[]) => void;
  onCancel: () => void;
  onError: (error: unknown) => string;
}

/** Asks before deleting a category. One that still has classes can't be deleted: it says which. */
function DeleteCategoryModal({ category, onDeleted, onCancel, onError }: DeleteCategoryModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const inUse = category.classes.length > 0;

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  function cancel() {
    if (!busy) onCancel();
  }

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      onDeleted(await deleteCategory(category.id));
    } catch (e) {
      setError(onError(e));
      setBusy(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert payment-confirm"
      aria-labelledby="delete-category-title"
      onCancel={(event) => {
        event.preventDefault(); // Esc
        cancel();
      }}
      onClick={(event) => {
        if (event.target === dialogRef.current) cancel(); // click on the backdrop
      }}
    >
      <div className="modal__panel">
        <header className="modal__head">
          <h3 id="delete-category-title">
            {inUse ? `${category.name} can't be deleted yet` : `Delete ${category.name}?`}
          </h3>
          <button type="button" className="modal__close" onClick={cancel} aria-label="Close">
            ×
          </button>
        </header>

        {inUse ? (
          <p className="payment-confirm__email payment-confirm__email--not_verified">
            It still has {category.classes.length === 1 ? "a class" : `${category.classes.length} classes`}:{" "}
            <strong>{category.classes.join(", ")}</strong>. Move them to another category (Edit on the class) or
            delete them first.
          </p>
        ) : (
          <p>No classes use this category. It will be removed from the admin page and the website's filters.</p>
        )}

        {error && <p className="notice notice--error">{error}</p>}

        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={cancel} disabled={busy} autoFocus>
            {inUse ? "Close" : "Cancel"}
          </button>
          {!inUse && (
            <button type="button" className="btn btn--danger" onClick={confirm} disabled={busy}>
              {busy ? "Deleting…" : "Delete category"}
            </button>
          )}
        </div>
      </div>
    </dialog>
  );
}
