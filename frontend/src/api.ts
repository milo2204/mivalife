import type {
  AnnouncementSlide,
  ClassMonth,
  DanceClass,
  Inquiry,
  InquiryResponse,
  ProblemDetail,
  Quote,
  QuoteRequest,
  Registration,
  RegistrationResponse,
  RescheduleLookup,
  RescheduleRequest,
  RescheduleResult,
  StudentClasses,
} from "./types";

// All calls are relative ("/api/..."), so the same code works in development
// (Vite proxy) and in production (Nginx proxy). No CORS setup needed.

export class ApiError extends Error {
  readonly status: number;
  /** the problem detail's "code", when the server sent one, e.g. "FREE_CLASS_USED" */
  readonly code: string | undefined;

  constructor(message: string, status: number, code?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

/**
 * The website's language for the server's answers (class text, error messages): set by the main page's
 * EN | ES switch (i18n.tsx). Other pages leave it English. The server reads the X-Miva-Lang header.
 */
let apiLanguage: "en" | "es" = "en";

export function setApiLanguage(lang: "en" | "es") {
  apiLanguage = lang;
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(path, {
    ...options,
    headers: {
      // Given headers replace the JSON default (the receipt upload passes {} so the browser sets multipart)
      ...((options.headers as Record<string, string> | undefined) ?? { "Content-Type": "application/json" }),
      "X-Miva-Lang": apiLanguage,
    },
  });

  if (!response.ok) {
    let message =
      apiLanguage === "es" ? `La solicitud falló (${response.status})` : `Request failed (${response.status})`;
    let code: string | undefined;
    try {
      const problem = (await response.json()) as ProblemDetail;
      if (problem.detail) message = problem.detail;
      code = problem.code;
    } catch {
      // response had no JSON body
    }
    throw new ApiError(message, response.status, code);
  }

  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

/** The announcement slides showing today, in carousel order (empty = no Announcements section). */
export function getAnnouncements(): Promise<AnnouncementSlide[]> {
  return request<AnnouncementSlide[]>("/api/announcements");
}

export function getClasses(): Promise<DanceClass[]> {
  return request<DanceClass[]>("/api/classes");
}

export function sendInquiry(inquiry: Inquiry): Promise<InquiryResponse> {
  return request<InquiryResponse>("/api/inquiries", {
    method: "POST",
    body: JSON.stringify(inquiry),
  });
}

/** Bookable dates of one class in a month ("2026-12"); no month = this month. */
export function getClassDates(classId: string, month?: string): Promise<ClassMonth> {
  const query = month ? `?month=${encodeURIComponent(month)}` : "";
  return request<ClassMonth>(`/api/classes/${encodeURIComponent(classId)}/dates${query}`);
}

/** Bookable dates of every class in a month ("2026-12"); no month = the first open month. */
export function getCalendar(month?: string): Promise<ClassMonth> {
  const query = month ? `?month=${encodeURIComponent(month)}` : "";
  return request<ClassMonth>(`/api/calendar${query}`);
}

/** Books dates of any classes at once (all or none). */
export function registerMixed(registration: Registration, receipt?: File | null): Promise<RegistrationResponse> {
  return request<RegistrationResponse>("/api/registrations", registrationBody(registration, receipt));
}

/**
 * JSON, or with a Zelle receipt image: multipart with a "registration" JSON part and the "receipt"
 * file (the server emails it to the studio and never saves it).
 */
function registrationBody(registration: Registration, receipt?: File | null): RequestInit {
  if (!receipt) {
    return { method: "POST", body: JSON.stringify(registration) };
  }
  const form = new FormData();
  form.append("registration", new Blob([JSON.stringify(registration)], { type: "application/json" }));
  form.append("receipt", receipt);
  // No Content-Type header: the browser sets multipart/form-data with its boundary
  return { method: "POST", body: form, headers: {} };
}

/** What the picks would cost (free first class, 4-class rate); books nothing. */
export function getQuote(quote: QuoteRequest): Promise<Quote> {
  return request<Quote>("/api/registrations/quote", {
    method: "POST",
    body: JSON.stringify(quote),
  });
}

export function registerForClass(
  classId: string,
  registration: Registration,
  receipt?: File | null,
): Promise<RegistrationResponse> {
  return request<RegistrationResponse>(
    `/api/classes/${encodeURIComponent(classId)}/registrations`,
    registrationBody(registration, receipt),
  );
}

/** "Reschedule Classes": the student with this email or name, and their upcoming classes (404 if none). */
export function findMyClasses(query: string): Promise<StudentClasses> {
  const lookup: RescheduleLookup = { query };
  return request<StudentClasses>("/api/reschedule/lookup", { method: "POST", body: JSON.stringify(lookup) });
}

/** Moves one booked class to another date and time of the same class. */
export function rescheduleClass(change: RescheduleRequest): Promise<RescheduleResult> {
  return request<RescheduleResult>("/api/reschedule", { method: "POST", body: JSON.stringify(change) });
}

/** Who an emailed "set your password" link is for. ApiError 410 = expired or already used. */
export interface PasswordLinkInfo {
  email: string;
  firstName: string;
  /** ISO time the link stops working */
  expiresAt: string;
}

export function checkPasswordLink(token: string): Promise<PasswordLinkInfo> {
  return request<PasswordLinkInfo>("/api/auth/password-link/check", {
    method: "POST",
    body: JSON.stringify({ token }),
  });
}

/** Sets the password with the emailed link (then the link stops working). */
export function setPasswordWithLink(token: string, password: string): Promise<void> {
  return request<void>("/api/auth/password-link", {
    method: "POST",
    body: JSON.stringify({ token, password }),
  });
}
