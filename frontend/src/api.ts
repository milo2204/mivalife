import type { DanceClass, Inquiry, InquiryResponse, ProblemDetail } from "./types";

// All calls are relative ("/api/..."), so the same code works in development
// (Vite proxy) and in production (Nginx proxy). No CORS setup needed.

export class ApiError extends Error {
  readonly status: number;

  constructor(message: string, status: number) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const response = await fetch(path, {
    headers: { "Content-Type": "application/json" },
    ...options,
  });

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const problem = (await response.json()) as ProblemDetail;
      if (problem.detail) message = problem.detail;
    } catch {
      // response had no JSON body
    }
    throw new ApiError(message, response.status);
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
