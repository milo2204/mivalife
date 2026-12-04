import type {
  ClassMonth,
  DanceClass,
  Inquiry,
  InquiryResponse,
  ProblemDetail,
  Registration,
  RegistrationResponse,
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

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(path, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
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

  return (await response.json()) as T;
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

export function registerForClass(classId: string, registration: Registration): Promise<RegistrationResponse> {
  return request<RegistrationResponse>(`/api/classes/${encodeURIComponent(classId)}/registrations`, {
    method: "POST",
    body: JSON.stringify(registration),
  });
}
