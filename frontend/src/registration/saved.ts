import type { ClassPick, RegistrationResponse } from "../types";

/**
 * Hands a registration between pages, in sessionStorage (it survives a refresh but not closing the
 * tab, and never leaves the browser):
 *   - the Register modal (index.html) saves the picks and details as "pending" and opens payment.html;
 *   - payment.html books them with the chosen payment method, then saves the result for
 *     registration.html.
 */
const PENDING_KEY = "miva.pendingRegistration";
const DONE_KEY = "miva.registration";

/** What the student picked and typed in the Register modal, not booked yet. */
export interface PendingRegistration {
  /** the class's id for its own Register button; null = "Register Mixed Classes" */
  classId: string | null;
  /** soonest first */
  picks: ClassPick[];
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  /** ticked "I have read the privacy policy" in the Register form (missing in tabs opened before it existed) */
  privacyAccepted?: boolean;
}

export interface SavedRegistration {
  result: RegistrationResponse;
  name: string;
  email: string;
}

export function savePending(pending: PendingRegistration): void {
  sessionStorage.setItem(PENDING_KEY, JSON.stringify(pending));
}

export function loadPending(): PendingRegistration | null {
  const pending = read<PendingRegistration>(PENDING_KEY);
  return pending && Array.isArray(pending.picks) && pending.picks.length > 0 ? pending : null;
}

export function clearPending(): void {
  sessionStorage.removeItem(PENDING_KEY);
}

export function saveRegistration(saved: SavedRegistration): void {
  sessionStorage.setItem(DONE_KEY, JSON.stringify(saved));
}

/** The last registration made in this tab, or null. */
export function loadRegistration(): SavedRegistration | null {
  const saved = read<SavedRegistration>(DONE_KEY);
  return saved && Array.isArray(saved.result?.dates) ? saved : null;
}

function read<T>(key: string): T | null {
  try {
    const raw = sessionStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : null;
  } catch {
    return null;
  }
}
