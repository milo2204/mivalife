import { useRef, useState } from "react";
import { removeClassPhoto, setClassPhoto } from "./adminApi";
import type { AdminClass } from "./adminTypes";

interface ClassPhotoEditorProps {
  danceClass: AdminClass;
  onChange: (updated: AdminClass) => void;
  onError: (error: unknown) => string;
}

/** Longest side of the photo sent to the server: sharp on the website's cards, also on high-density screens. */
const MAX_SIDE = 1600;

/**
 * Shrinks the chosen photo to at most MAX_SIDE pixels and makes it a JPEG, so the website stays fast
 * however big the camera's file is. Turned upright the way the phone took it. Throws when the browser
 * can't read the file (not an image, or a HEIC photo outside Safari).
 */
async function shrink(file: File): Promise<Blob> {
  const bitmap = await createImageBitmap(file);
  const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(bitmap.width * scale);
  canvas.height = Math.round(bitmap.height * scale);
  const context = canvas.getContext("2d");
  if (!context) throw new Error("no canvas");
  // JPEG has no transparency: transparent parts of a PNG become the cards' beige instead of black
  context.fillStyle = "#f6f1e8";
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  bitmap.close();
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error("no blob"))), "image/jpeg", 0.85),
  );
}

/** The photo on a class's card: a preview, and buttons to add, change or remove it. */
export default function ClassPhotoEditor({ danceClass: c, onChange, onError }: ClassPhotoEditorProps) {
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function upload(file: File) {
    setError(null);
    setBusy(true);
    try {
      let photo: Blob;
      try {
        photo = await shrink(file);
      } catch {
        setError("That file can't be read as a photo. Use a JPEG, PNG or WEBP image.");
        return;
      }
      onChange(await setClassPhoto(c.id, photo));
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(false);
      if (input.current) input.current.value = ""; // choosing the same file again still uploads
    }
  }

  async function remove() {
    if (!window.confirm(`Remove the photo from ${c.name}'s card?`)) return;
    setError(null);
    setBusy(true);
    try {
      onChange(await removeClassPhoto(c.id));
    } catch (e) {
      setError(onError(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="class-photo">
      {c.imageUrl ? (
        <img className="class-photo__preview" src={c.imageUrl} alt={`Photo on the ${c.name} card`} />
      ) : (
        <div className="class-photo__preview class-photo__preview--empty">No photo</div>
      )}
      <div className="class-photo__actions">
        <input
          ref={input}
          type="file"
          accept="image/jpeg,image/png,image/webp,image/heic"
          className="visually-hidden"
          id={`class-photo-${c.id}`}
          disabled={busy}
          onChange={(e) => {
            const file = e.target.files?.[0];
            if (file) void upload(file);
          }}
        />
        <label
          htmlFor={`class-photo-${c.id}`}
          className={busy ? "btn btn--ghost btn--small is-disabled" : "btn btn--ghost btn--small"}
          aria-disabled={busy}
        >
          {busy ? "Saving…" : c.imageUrl ? "Change photo" : "Add photo"}
        </label>
        {c.imageUrl && (
          <button
            type="button"
            className="btn btn--ghost btn--small btn--ghost-danger"
            disabled={busy}
            onClick={() => void remove()}
          >
            Remove photo
          </button>
        )}
        <p className="muted class-photo__hint">
          Shown at the top of the class's card on the website. A landscape photo works best; it is cropped to 3:2.
        </p>
        {error && <p className="notice notice--error">{error}</p>}
      </div>
    </div>
  );
}
