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
  /** the same weekly times, with spots left and capacity of each one's next date */
  slots: ClassSlot[];
  /** the card's photo, e.g. "/api/classes/bachata/image?v=1803992400000"; null = none */
  imageUrl: string | null;
  /** the card's button (set on the admin page): true = "Register mixed classes" (every class), false = "Register" */
  registerMixed: boolean;
}

/** backend: com.miva.announcements.AnnouncementSlide: one slide of the home page's carousel */
export interface AnnouncementSlide {
  id: number;
  title: string;
  /** text under the title; null = none */
  body: string | null;
  /** e.g. "/api/announcements/3/image?v=1803992400000"; null = no image */
  imageUrl: string | null;
  /** the button's text; null = no button */
  linkLabel: string | null;
  /** "/#classes" or "https://…"; null = no button */
  linkUrl: string | null;
}

/** backend: com.miva.classes.ClassSlot */
export interface ClassSlot {
  /** "Tue 7:30 PM" */
  label: string;
  /** "TUESDAY" */
  day: "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY";
  /** "19:30:00" (24-hour, studio time) */
  startTime: string;
  /** start + the time's length, e.g. "20:30:00" */
  endTime: string;
  /** "2026-12-08", or null if this time has no date in the coming weeks */
  nextDate: string | null;
  /** spots left on nextDate (0 = full), null without a next date */
  spotsLeft: number | null;
  /** total spots */
  capacity: number;
}

/** backend: com.miva.inquiries.Inquiry (request body of POST /api/inquiries) */
export interface Inquiry {
  name: string;
  email: string;
  phone: string;
  interestedIn: string;
  message: string;
  /** the "I have read the privacy policy" box; the server refuses the message (400) without it */
  privacyAccepted: boolean;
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
  /** total spots of that date */
  capacity: number;
  /** class slug, e.g. "bachata" */
  classId: string;
  /** e.g. "Bachata" */
  className: string;
}

/**
 * backend: com.miva.registrations.ClassMonth
 * (GET /api/classes/{id}/dates?month=2026-12, or GET /api/calendar for every class)
 */
export interface ClassMonth {
  /** null in the every-class calendar */
  classId: string | null;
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
 * backend: com.miva.registrations.Registration (request body of POST /api/classes/{id}/registrations
 * and POST /api/registrations).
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
  /** chosen on the payment page; required unless there is nothing to pay (400 otherwise) */
  paymentMethod: PaymentMethod | null;
  /** the "I have read the privacy policy" box in the Register form; required (400 otherwise) */
  privacyAccepted: boolean;
}

/** backend: com.miva.domain.PaymentMethod */
export type PaymentMethod = "IN_PERSON" | "ZELLE";

/**
 * backend: com.miva.registrations.Rate. Which price a date gets:
 * the first class of a class is free; each full group of 4 dates in one registration of classes with
 * the same price and 4-class rate (a bundle, any mix of those classes) gets the 4-class rate per date;
 * leftover dates get the regular price.
 */
export type Rate = "FREE_FIRST_CLASS" | "FOUR_CLASS_RATE" | "REGULAR";

/** backend: com.miva.registrations.BookedDate (a booked date, or a quoted one) */
export interface BookedDate {
  date: string;
  time: string;
  startsAt: string;
  className: string;
  /** US dollars, e.g. 16; null = the class has no price set yet */
  price: number | null;
  rate: Rate;
  /** which 4-class bundle of the registration this date is in (1, 2, ...; may mix same-priced classes); null = not in a bundle */
  bundle: number | null;
}

/** backend: com.miva.registrations.RegistrationResponse */
export interface RegistrationResponse {
  status: "registered";
  /** the class booked, or several joined, e.g. "Bachata and Ballet" */
  className: string;
  /** soonest first */
  dates: BookedDate[];
  /** US dollars; null when a class has no price set yet */
  total: number | null;
  /** null when there was nothing to pay */
  paymentMethod: PaymentMethod | null;
  /** a Zelle receipt came with the registration (emailed to the studio, never saved) */
  receiptReceived: boolean;
}

/** backend: com.miva.registrations.QuoteRequest (POST /api/registrations/quote) */
export interface QuoteRequest {
  picks: ClassPick[];
  /** decides the free first class; empty = a new student */
  email: string;
}

/** backend: com.miva.registrations.Quote: what the picks would cost, before booking */
export interface Quote {
  /** soonest first */
  dates: BookedDate[];
  /** US dollars; null when a class has no price set yet */
  total: number | null;
}

/** backend: com.miva.registrations.RescheduleLookup (POST /api/reschedule/lookup) */
export interface RescheduleLookup {
  /** the email the student registered with, or their first and last name */
  query: string;
}

/** backend: com.miva.registrations.ScheduledClass: one upcoming class, in "Reschedule Classes" */
export interface ScheduledClass {
  bookingId: number;
  /** class slug, e.g. "bachata": its calendar is getClassDates(classId) */
  classId: string;
  className: string;
  scheduleId: number;
  /** "2027-03-02" */
  date: string;
  /** "7:30 PM" */
  time: string;
  startsAt: string;
  /** the latest date it can be moved to: 30 days after registering, "2027-03-31" */
  lastDate: string;
  /** why it can't be moved now; null = it can */
  cannotChange: string | null;
}

/** backend: com.miva.registrations.StudentClasses */
export interface StudentClasses {
  firstName: string;
  /** upcoming, soonest first */
  classes: ScheduledClass[];
}

/** backend: com.miva.registrations.RescheduleRequest (POST /api/reschedule) */
export interface RescheduleRequest {
  /** the same email or name used to find the student */
  query: string;
  bookingId: number;
  scheduleId: number;
  date: string;
}

/** backend: com.miva.registrations.RescheduleResult */
export interface RescheduleResult {
  className: string;
  fromDate: string;
  fromTime: string;
  toDate: string;
  toTime: string;
  /** the student's classes after the move */
  student: StudentClasses;
}
