import { lazy, Suspense, useEffect, useRef, useState, type ComponentProps, type FormEvent } from "react";
import {
  addAnnouncement,
  deleteAnnouncement,
  getAnnouncements,
  removeAnnouncementImage,
  reorderAnnouncements,
  setAnnouncementImage,
  updateAnnouncement,
} from "./adminApi";
import type { AdminAnnouncement, AnnouncementForm } from "./adminTypes";
import { shrink } from "./shrinkImage";

// The formatted-text editor (TipTap) is large: it is downloaded only when an announcement is opened for
// editing (or added), not with the rest of the admin page.
const LazyRichTextEditor = lazy(() => import("./RichTextEditor"));

/** The editor, with a plain box of the same size while it downloads. */
function RichTextEditor(props: ComponentProps<typeof LazyRichTextEditor>) {
  return (
    <Suspense
      fallback={
        <div className="rich-text rich-text--loading" aria-busy="true">
          <div className="rich-text__toolbar muted">Loading the editor…</div>
          <div className="rich-text__area" />
        </div>
      }
    >
      <LazyRichTextEditor {...props} />
    </Suspense>
  );
}

interface AnnouncementsPanelProps {
  onError: (error: unknown) => string;
}

/** What is being edited: nothing, the "add announcement" form, or one slide. */
type Editing = null | { kind: "new" } | { kind: "slide"; id: number };

const STATUS: Record<AdminAnnouncement["status"], { label: string; hint: string }> = {
  SHOWING: { label: "Showing", hint: "On the website now" },
  SCHEDULED: { label: "Scheduled", hint: "Shows from its first day" },
  ENDED: { label: "Ended", hint: "Past its last day" },
  HIDDEN: { label: "Hidden", hint: "Not shown on the website" },
};

/** The formatted text (HTML) as plain words, for the list's short preview. */
function plainText(html: string): string {
  return new DOMParser().parseFromString(html, "text/html").body.textContent?.trim() ?? "";
}

/** "2027-03-01" -> "Mar 1, 2027" */
function day(date: string): string {
  return new Date(`${date}T12:00:00`).toLocaleDateString("en-US", { month: "short", day: "numeric", year: "numeric" });
}

function datesText(a: AdminAnnouncement): string {
  if (a.startsOn && a.endsOn) return `${day(a.startsOn)} – ${day(a.endsOn)}`;
  if (a.startsOn) return `From ${day(a.startsOn)}`;
  if (a.endsOn) return `Until ${day(a.endsOn)}`;
  return "No end date";
}

/** The home page's announcements carousel, above the Classes section: add, edit, order and remove slides. */
export default function AnnouncementsPanel({ onError }: AnnouncementsPanelProps) {
  const [slides, setSlides] = useState<AdminAnnouncement[] | null>(null);
  const [editing, setEditing] = useState<Editing>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    getAnnouncements()
      .then(setSlides)
      .catch((e: unknown) => setError(onError(e)));
  }, [onError]);

  function replace(updated: AdminAnnouncement) {
    setSlides((list) => list?.map((a) => (a.id === updated.id ? updated : a)) ?? null);
  }

  /** Saves a form; a failed save is shown by the form, so this rethrows. */
  async function save(change: () => Promise<AdminAnnouncement>, message: string, isNew: boolean) {
    try {
      const saved = await change();
      setSlides((list) => (isNew ? [...(list ?? []), saved] : (list ?? []).map((a) => (a.id === saved.id ? saved : a))));
      // A new slide stays open, so its image can be added right away
      setEditing(isNew ? { kind: "slide", id: saved.id } : null);
      setError(null);
      setNotice(isNew ? `${message} Add an image below if you like.` : message);
    } catch (e) {
      throw new Error(onError(e));
    }
  }

  async function move(index: number, by: -1 | 1) {
    if (!slides) return;
    const order = slides.map((a) => a.id);
    const [id] = order.splice(index, 1);
    if (id === undefined) return;
    order.splice(index + by, 0, id);
    setBusy(true);
    setNotice(null);
    try {
      setSlides(await reorderAnnouncements(order));
      setError(null);
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(false);
    }
  }

  async function remove(a: AdminAnnouncement) {
    if (!window.confirm(`Delete the announcement "${a.title}"? It is removed from the website right away.`)) return;
    setBusy(true);
    setNotice(null);
    try {
      await deleteAnnouncement(a.id);
      setSlides((list) => list?.filter((x) => x.id !== a.id) ?? null);
      setEditing((e) => (e?.kind === "slide" && e.id === a.id ? null : e));
      setError(null);
      setNotice(`Deleted "${a.title}".`);
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(false);
    }
  }

  const showing = slides?.filter((a) => a.status === "SHOWING").length ?? 0;

  return (
    <section className="admin-card">
      <div className="admin-card__head">
        <div>
          <h2>Announcements</h2>
          <p className="muted">
            Slides in the carousel above the Classes section on the home page, in this order. The section is hidden when
            no slide is showing.
            {slides && ` ${showing === 1 ? "1 slide is" : `${showing} slides are`} on the website now.`}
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
            Add announcement
          </button>
        )}
      </div>

      {error && <p className="notice notice--error">{error}</p>}
      {notice && <p className="notice notice--ok">{notice}</p>}
      {!slides && !error && <p className="muted">Loading…</p>}

      {editing?.kind === "new" && (
        <div className="admin-class admin-class--new">
          <h3>New announcement</h3>
          <AnnouncementEditor
            onSave={(form) => save(() => addAnnouncement(form), `Added "${form.title.trim()}".`, true)}
            onCancel={() => setEditing(null)}
          />
        </div>
      )}

      {slides && slides.length === 0 && editing?.kind !== "new" && <p className="muted">No announcements yet.</p>}

      {slides?.map((a, index) => {
        const open = editing?.kind === "slide" && editing.id === a.id;
        return (
          <div key={a.id} className={a.status === "SHOWING" ? "admin-class" : "admin-class admin-class--hidden"}>
            <div className="admin-class__head">
              <div>
                <h3>
                  {index + 1}. {a.title}{" "}
                  <span className={`badge announcement-status announcement-status--${a.status.toLowerCase()}`}
                        title={STATUS[a.status].hint}>
                    {STATUS[a.status].label}
                  </span>
                </h3>
                <p className="muted admin-class__meta">
                  {datesText(a)}
                  {a.linkUrl && (
                    <>
                      {" "}· Button: <strong>{a.linkLabel}</strong> → <code>{a.linkUrl}</code>
                    </>
                  )}
                  {a.imageUrl ? " · With image" : " · No image"}
                  {a.titleEs && " · Spanish text"}
                </p>
              </div>
              <div className="admin-class__actions">
                <button
                  type="button"
                  className="btn btn--ghost btn--small"
                  onClick={() => void move(index, -1)}
                  disabled={busy || index === 0}
                  aria-label={`Move "${a.title}" up`}
                >
                  ↑
                </button>
                <button
                  type="button"
                  className="btn btn--ghost btn--small"
                  onClick={() => void move(index, 1)}
                  disabled={busy || index === slides.length - 1}
                  aria-label={`Move "${a.title}" down`}
                >
                  ↓
                </button>
                {!open && (
                  <button
                    type="button"
                    className="btn btn--ghost btn--small"
                    onClick={() => {
                      setNotice(null);
                      setEditing({ kind: "slide", id: a.id });
                    }}
                  >
                    Edit
                  </button>
                )}
                <button
                  type="button"
                  className="btn btn--ghost btn--small btn--ghost-danger"
                  onClick={() => void remove(a)}
                  disabled={busy}
                >
                  Delete
                </button>
              </div>
            </div>
            {!open && a.body && <p className="admin-class__description announcement-preview">{plainText(a.body)}</p>}
            {open && (
              <>
                <AnnouncementImageEditor announcement={a} onChange={replace} onError={onError} />
                <AnnouncementEditor
                  initial={a}
                  onSave={(form) => save(() => updateAnnouncement(a.id, form), `Saved "${form.title.trim()}".`, false)}
                  onCancel={() => setEditing(null)}
                />
              </>
            )}
          </div>
        );
      })}
    </section>
  );
}

interface AnnouncementEditorProps {
  /** the slide being edited; undefined = adding a new one */
  initial?: AdminAnnouncement;
  onSave: (form: AnnouncementForm) => Promise<void>;
  onCancel: () => void;
}

/** Form to add a slide or edit one. */
function AnnouncementEditor({ initial, onSave, onCancel }: AnnouncementEditorProps) {
  const [form, setForm] = useState<AnnouncementForm>(() => ({
    title: initial?.title ?? "",
    body: initial?.body ?? "",
    titleEs: initial?.titleEs ?? "",
    bodyEs: initial?.bodyEs ?? "",
    linkLabel: initial?.linkLabel ?? "",
    linkLabelEs: initial?.linkLabelEs ?? "",
    linkUrl: initial?.linkUrl ?? "",
    startsOn: initial?.startsOn ?? null,
    endsOn: initial?.endsOn ?? null,
    active: initial?.active ?? true,
  }));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function set<K extends keyof AnnouncementForm>(key: K, value: AnnouncementForm[K]) {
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

  const hasButton = form.linkLabel.trim() !== "" || form.linkUrl.trim() !== "";

  return (
    <form className="form admin-form" onSubmit={submit}>
      <label className="form__full">
        Title
        <input
          value={form.title}
          onChange={(e) => set("title", e.target.value)}
          required
          maxLength={120}
          placeholder="Open house this Saturday"
          autoFocus={!initial}
        />
      </label>
      <div className="form__full rich-text-field">
        <span>
          Text <span className="muted">(optional; select words to format them)</span>
        </span>
        <RichTextEditor value={form.body} onChange={(html) => set("body", html)} label="Text" />
      </div>
      <label>
        <span>
          Button text <span className="muted">(optional, e.g. See classes)</span>
        </span>
        <input
          value={form.linkLabel}
          onChange={(e) => set("linkLabel", e.target.value)}
          maxLength={40}
          required={hasButton}
        />
      </label>
      <label>
        <span>
          Button goes to <span className="muted">(e.g. /#classes or https://…)</span>
        </span>
        <input
          value={form.linkUrl}
          onChange={(e) => set("linkUrl", e.target.value.trim())}
          maxLength={500}
          required={hasButton}
          pattern="(/[^/].*|/|#.*|https?://\S+)"
          title="A page of this website, starting with / or #, or a full address starting with https://"
          placeholder="/#classes"
        />
      </label>
      <label>
        <span>
          First day <span className="muted">(optional; empty = from now on)</span>
        </span>
        <input
          type="date"
          value={form.startsOn ?? ""}
          onChange={(e) => set("startsOn", e.target.value || null)}
        />
      </label>
      <label>
        <span>
          Last day <span className="muted">(optional; empty = no end)</span>
        </span>
        <input
          type="date"
          value={form.endsOn ?? ""}
          min={form.startsOn ?? undefined}
          onChange={(e) => set("endsOn", e.target.value || null)}
        />
      </label>
      <fieldset className="form__full admin-spanish">
        <legend>
          Spanish <span className="muted">(optional: shown when visitors switch the website to Español; empty = the
          English text above)</span>
        </legend>
        <label>
          Title in Spanish
          <input
            value={form.titleEs}
            onChange={(e) => set("titleEs", e.target.value)}
            maxLength={120}
            placeholder={form.title || "e.g. Puertas abiertas este sábado"}
            lang="es"
          />
        </label>
        <label>
          Button text in Spanish
          <input
            value={form.linkLabelEs}
            onChange={(e) => set("linkLabelEs", e.target.value)}
            maxLength={40}
            placeholder={form.linkLabel || "e.g. Ver clases"}
            disabled={!hasButton}
            lang="es"
          />
        </label>
        <div className="form__full rich-text-field">
          <span>Text in Spanish</span>
          <RichTextEditor
            value={form.bodyEs}
            onChange={(html) => set("bodyEs", html)}
            label="Text in Spanish"
            lang="es"
          />
        </div>
      </fieldset>
      <label className="form__full admin-check">
        <input type="checkbox" checked={form.active} onChange={(e) => set("active", e.target.checked)} />
        Show on the website (between its first and last day)
      </label>
      <div className="form__full admin-form__actions">
        <button type="button" className="btn btn--ghost btn--small" onClick={onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn btn--small" disabled={busy}>
          {busy ? "Saving…" : initial ? "Save changes" : "Add announcement"}
        </button>
      </div>
      {error && <p className="notice notice--error form__full">{error}</p>}
    </form>
  );
}

interface AnnouncementImageEditorProps {
  announcement: AdminAnnouncement;
  onChange: (updated: AdminAnnouncement) => void;
  onError: (error: unknown) => string;
}

/** The slide's image: a preview, and buttons to add, change or remove it (like a class card's photo). */
function AnnouncementImageEditor({ announcement: a, onChange, onError }: AnnouncementImageEditorProps) {
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function upload(file: File) {
    setError(null);
    setBusy(true);
    try {
      let image: Blob;
      try {
        image = await shrink(file);
      } catch {
        setError("That file can't be read as an image. Use a JPEG, PNG or WEBP image.");
        return;
      }
      onChange(await setAnnouncementImage(a.id, image));
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(false);
      if (input.current) input.current.value = ""; // choosing the same file again still uploads
    }
  }

  async function remove() {
    if (!window.confirm(`Remove the image from "${a.title}"?`)) return;
    setError(null);
    setBusy(true);
    try {
      onChange(await removeAnnouncementImage(a.id));
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="class-photo">
      {a.imageUrl ? (
        <img className="class-photo__preview" src={a.imageUrl} alt={`Image of the "${a.title}" announcement`} />
      ) : (
        <div className="class-photo__preview class-photo__preview--empty">No image</div>
      )}
      <div className="class-photo__actions">
        <input
          ref={input}
          type="file"
          accept="image/jpeg,image/png,image/webp,image/heic"
          className="visually-hidden"
          id={`announcement-image-${a.id}`}
          disabled={busy}
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) void upload(file);
          }}
        />
        <label
          htmlFor={`announcement-image-${a.id}`}
          className={busy ? "btn btn--ghost btn--small is-disabled" : "btn btn--ghost btn--small"}
          aria-disabled={busy}
        >
          {busy ? "Saving…" : a.imageUrl ? "Change image" : "Add image"}
        </label>
        {a.imageUrl && (
          <button
            type="button"
            className="btn btn--ghost btn--small btn--ghost-danger"
            disabled={busy}
            onClick={() => void remove()}
          >
            Remove image
          </button>
        )}
        <p className="muted class-photo__hint">
          Optional. Shown beside the text on wide screens and above it on phones; a landscape image works best (cropped
          to 3:2). Saved right away.
        </p>
        {error && <p className="notice notice--error">{error}</p>}
      </div>
    </div>
  );
}
