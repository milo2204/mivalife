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
  /** set on some errors so the page can react, e.g. "FREE_CLASS_USED" */
  code?: string;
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
  /** the current month */
  firstMonth: string;
  /** the last month an admin opened for registration (or the current month) */
  lastMonth: string;
  /** an admin opened this month for registration; if not, dates is empty */
  open: boolean;
  dates: ClassDate[];
}

/** backend: com.miva.registrations.ClassPick (one date picked in the calendar) */
export interface ClassPick {
  scheduleId: number;
  /** "2026-12-08" */
  date: string;
}

/**
 * backend: com.miva.registrations.Registration (request body of POST /api/classes/{id}/registrations).
 * Books every pick or none of them.
 */
export interface Registration {
  picks: ClassPick[];
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  /**
   * true once the student was told their free first class of this class is already used and chose to
   * register anyway. When false and it is used, the server answers 409 with code "FREE_CLASS_USED".
   */
  paidOk: boolean;
}

/** backend: com.miva.registrations.BookedDate */
export interface BookedDate {
  date: string;
  time: string;
  startsAt: string;
}

/** backend: com.miva.registrations.RegistrationResponse */
export interface RegistrationResponse {
  status: "registered";
  className: string;
  /** soonest first */
  dates: BookedDate[];
}
