// These types mirror the Java records in the backend.
// If you change a record, change the matching type here.

/** backend: com.miva.classes.DanceClass */
export interface DanceClass {
  id: string;
  name: string;
  category: string;
  description: string;
  level: string;
  durationMin: number;
  schedule: string[];
}

/** backend: com.miva.inquiries.Inquiry (request body of POST /api/inquiries) */
export interface Inquiry {
  name: string;
  email: string;
  phone: string;
  interestedIn: string;
  message: string;
}

/** backend: com.miva.inquiries.InquiryResponse */
export interface InquiryResponse {
  status: "received";
  receivedAt: string;
}

/** Spring Boot error body (RFC 9457 problem details) */
export interface ProblemDetail {
  title?: string;
  status?: number;
  detail?: string;
}

/** Loading state for data fetched from the API */
export type LoadStatus = "loading" | "ready" | "error";
