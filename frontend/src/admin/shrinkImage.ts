// Shared by the class photo and announcement image editors.

/** Longest side of the photo sent to the server: sharp on the website's cards, also on high-density screens. */
const MAX_SIDE = 1600;

/**
 * Shrinks the chosen photo to at most MAX_SIDE pixels and makes it a JPEG, so the website stays fast
 * however big the camera's file is. Turned upright the way the phone took it. Throws when the browser
 * can't read the file (not an image, or a HEIC photo outside Safari).
 */
export async function shrink(file: File): Promise<Blob> {
  const bitmap = await createImageBitmap(file);
  const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement("canvas");
  canvas.width = Math.round(bitmap.width * scale);
  canvas.height = Math.round(bitmap.height * scale);
  const context = canvas.getContext("2d");
  if (!context) throw new Error("no canvas");
  // JPEG has no transparency: transparent parts of a PNG become the website's beige instead of black
  context.fillStyle = "#f6f1e8";
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  bitmap.close();
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error("no blob"))), "image/jpeg", 0.85),
  );
}
