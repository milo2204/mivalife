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

/** backend: com.miva.registrations.ClassDate (one bookable date in the registration calendar) */
export interface ClassDate {
  scheduleId: number;
  /** "2026-12-08", the day in the studio's time zone */
  date: string;
  /** "7:30 PM" */
  time: string;
  startsAt: string;
  spotsLeft: number;
}

/** backend: com.miva.registrations.ClassMonth (GET /api/classes/{id}/dates?month=2026-12) */
export interface ClassMonth {
  classId: string;
  /** "2026-12" */
  month: string;
  firstMonth: string;
  lastMonth: string;
  dates: ClassDate[];
}

/** backend: com.miva.registrations.Registration (request body of POST /api/classes/{id}/registrations) */
export interface Registration {
  scheduleId: number;
  date: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
}

/** backend: com.miva.registrations.RegistrationResponse */
export interface RegistrationResponse {
  status: "registered";
  className: string;
  date: string;
  time: string;
  startsAt: string;
}
