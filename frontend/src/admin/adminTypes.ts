// JSON shapes of the admin API (backend packages com.miva.admin and com.miva.security).

/** backend: AuthController.UserInfo */
export interface UserInfo {
  email: string;
  firstName: string;
  lastName: string;
  /** the user's own role, e.g. "ADMIN" */
  role: string;
  /** that role and every role it inherits, e.g. ["ADMIN", "INSTRUCTOR", "STUDENT"] */
  roles: string[];
  /** every permission granted through those roles, e.g. "classes.manage" */
  permissions: string[];
}

/** backend: AuthController.SessionInfo (GET /api/auth/session) */
export interface SessionInfo {
  user: UserInfo | null;
}

/** backend: com.miva.admin.AdminClass.Slot */
export interface AdminSlot {
  id: number;
  /** 1 = Monday ... 7 = Sunday */
  dayOfWeek: number;
  /** "19:30" */
  startTime: string;
  /** null = the class's duration */
  durationMin: number | null;
  /** null = the class's default capacity */
  capacity: number | null;
  instructorId: number | null;
  instructorName: string | null;
  validFrom: string;
  validUntil: string | null;
  /** false = removed (kept because past sessions point to it) */
  active: boolean;
}

/** backend: com.miva.admin.AdminClass */
export interface AdminClass {
  id: number;
  slug: string;
  name: string;
  categoryId: number;
  categoryName: string;
  description: string;
  level: string;
  durationMin: number;
  defaultCapacity: number;
  /** cost of one class in US dollars, e.g. 18.5; null = not set yet */
  price: number | null;
  /** cost of each class when the student takes 4 classes, in US dollars, e.g. 16 (4 classes = 4 x this); null = not set yet */
  price4Classes: number | null;
  /** false = hidden from the website */
  active: boolean;
  sortOrder: number;
  schedules: AdminSlot[];
  /** Spanish text for the website's Spanish page; null = the English text is shown */
  nameEs: string | null;
  descriptionEs: string | null;
  levelEs: string | null;
  /** the card's photo (same address as on the website); null = none */
  imageUrl: string | null;
  /** the card's button: true = "Register mixed classes", false = "Register" */
  registerMixed: boolean;
}

/** backend: com.miva.admin.AdminAnnouncement: a slide of the home page's announcements carousel */
export interface AdminAnnouncement {
  id: number;
  title: string;
  body: string | null;
  /** Spanish text; null = the English text is shown */
  titleEs: string | null;
  bodyEs: string | null;
  /** the button's text and address; both null = no button */
  linkLabel: string | null;
  linkLabelEs: string | null;
  linkUrl: string | null;
  /** "2027-03-01": first and last day shown (studio time); null = no limit */
  startsOn: string | null;
  endsOn: string | null;
  /** false = hidden from the website */
  active: boolean;
  sortOrder: number;
  /** SHOWING = on the website today; SCHEDULED = starts later; ENDED = past its last day; HIDDEN = not active */
  status: "SHOWING" | "SCHEDULED" | "ENDED" | "HIDDEN";
  /** the slide's image (same address as on the website); null = none */
  imageUrl: string | null;
}

/** backend: com.miva.admin.AnnouncementForm (POST /api/admin/announcements, PUT /api/admin/announcements/{id}) */
export interface AnnouncementForm {
  title: string;
  /** "" = none (Spanish: the English text is shown) */
  body: string;
  titleEs: string;
  bodyEs: string;
  /** both "" = no button */
  linkLabel: string;
  linkLabelEs: string;
  linkUrl: string;
  /** null = no limit */
  startsOn: string | null;
  endsOn: string | null;
  active: boolean;
}

/** backend: com.miva.admin.ClassForm (POST /api/admin/classes, PUT /api/admin/classes/{id}) */
export interface ClassForm {
  /** only when adding; empty = made from the name */
  slug: string;
  name: string;
  categoryId: number;
  description: string;
  level: string;
  durationMin: number;
  defaultCapacity: number;
  /** cost of one class in US dollars; required when adding; null when editing = keep as is */
  price: number | null;
  /** cost of each class when the student takes 4 classes, in US dollars; same rules as price */
  price4Classes: number | null;
  active: boolean;
  /** Spanish text for the website's Spanish page; "" = show the English text */
  nameEs: string;
  descriptionEs: string;
  levelEs: string;
  /** the card's button: true = "Register mixed classes", false = "Register" */
  registerMixed: boolean;
}

/** backend: com.miva.admin.SlotForm (POST /api/admin/classes/{id}/schedules) */
export interface SlotForm {
  dayOfWeek: number;
  /** "19:30" */
  startTime: string;
  durationMin: number | null;
  capacity: number | null;
  instructorId: number | null;
  validFrom: string | null;
  validUntil: string | null;
}

/** backend: com.miva.admin.AdminOptions */
/** backend: com.miva.admin.AdminCategory */
export interface AdminCategory {
  id: number;
  slug: string;
  name: string;
  sortOrder: number;
  /** names of the classes in it, hidden ones too */
  classes: string[];
  /** Spanish name for the website's Spanish page; null = the English one is shown */
  nameEs: string | null;
}

/** backend: com.miva.admin.CategoryForm */
export interface CategoryForm {
  /** only used when adding; "" = made from the name */
  slug: string;
  name: string;
  /** null when adding = last */
  sortOrder: number | null;
  /** Spanish name for the website's Spanish page; "" = show the English name */
  nameEs: string;
}

/** What deleting a class removes (GET /api/admin/classes/{id}/usage; also what DELETE returns). */
export interface ClassUsage {
  id: number;
  name: string;
  /** bookings of any date of the class, cancelled ones not counted */
  registrations: number;
  /** of those, how many were marked Paid */
  paid: number;
}

export interface AdminOptions {
  categories: { id: number; name: string }[];
  instructors: { id: number; name: string }[];
}

/** backend: com.miva.admin.MonthStatus */
export interface MonthStatus {
  /** "2027-01" */
  month: string;
  open: boolean;
  openedAt: string | null;
  openedBy: string | null;
}

/** Permission codes the admin page uses (table permission) */
export const PERMISSIONS = {
  classes: "classes.manage",
  schedules: "schedules.manage",
  months: "registration_months.manage",
  registrations: "registrations.view",
  payments: "payments.verify",
  deleteRegistrations: "registrations.delete",
  users: "users.manage",
  privacy: "privacy.manage",
  announcements: "announcements.manage",
} as const;

/** backend: com.miva.admin.BookingsDeleted */
export interface BookingsDeleted {
  /** how many bookings were deleted (a 4-class bundle counts 4) */
  bookings: number;
  /** the student's updated row; null when they have no bookings left or were deleted */
  student: RegisteredStudent | null;
}

/** backend: com.miva.admin.RegisteredStudent.Booking (one booked date) */
export interface RegisteredBooking {
  id: number;
  className: string;
  /** "2027-01-05", in the studio's time zone */
  date: string;
  /** "7:30 PM" */
  time: string;
  startsAt: string;
  /** 0 = free first class; null = to be confirmed */
  price: number | null;
  /** null = free class, nothing to pay */
  paymentMethod: "IN_PERSON" | "ZELLE" | null;
  status: "BOOKED" | "WAITLISTED" | "CANCELLED" | "ATTENDED" | "NO_SHOW";
  bookedAt: string;
  /** whether the studio verified the payment (Paid / Not paid) */
  paymentStatus: PaymentStatus;
  /** something to pay and not cancelled: only these can be marked Paid or Not paid */
  toPay: boolean;
  /** shared by the 4 bookings of one 4-class bundle; null = not bought in a bundle */
  bundleId: string | null;
}

/** backend: com.miva.admin.RegisteredStudent (GET /api/admin/students, admins only) */
export interface RegisteredStudent {
  id: number;
  name: string;
  email: string;
  phone: string | null;
  /** how they chose to pay, over all their bookings; empty = only free classes */
  paymentMethods: ("IN_PERSON" | "ZELLE")[];
  /** bookings that hold a spot (not cancelled) */
  classes: number;
  /** null = a price is still to be confirmed */
  total: number | null;
  lastBookedAt: string;
  /** most recently registered first */
  bookings: RegisteredBooking[];
}

/** backend: com.miva.domain.PaymentStatus. PENDING = not checked yet */
export type PaymentStatus = "PENDING" | "VERIFIED" | "NOT_VERIFIED";

/** backend: com.miva.admin.PaymentForm (body of POST /api/admin/students/{id}/payment) */
export interface PaymentForm {
  status: PaymentStatus;
  bookingIds: number[];
}

/** backend: com.miva.admin.PaymentResult */
export interface PaymentResult {
  /** the student's row with the new payment status */
  student: RegisteredStudent;
  /** an email is on its way to the student */
  emailed: boolean;
}

/** backend: com.miva.domain.UserType. Who the person is; the role decides what they may do. */
export type UserType = "STAFF" | "INSTRUCTOR" | "STUDENT";

export const USER_TYPES: { value: UserType; label: string; hint: string }[] = [
  { value: "STAFF", label: "Staff", hint: "Works at the studio" },
  { value: "INSTRUCTOR", label: "Instructor", hint: "Teaches; linked to an instructor record" },
  { value: "STUDENT", label: "Student", hint: "Takes classes; linked to the student with the same email" },
];

/** backend: com.miva.admin.AdminUser */
export interface AdminUser {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  type: UserType;
  roleId: number;
  roleName: string;
  /** false = can't sign in */
  enabled: boolean;
  instructorId: number | null;
  instructorName: string | null;
  studentId: number | null;
  /** ISO times; lastLoginAt null = never signed in */
  createdAt: string;
  lastLoginAt: string | null;
}

/** backend: com.miva.admin.UserForm (POST /api/admin/users, PUT /api/admin/users/{id}) */
export interface UserForm {
  email: string;
  firstName: string;
  lastName: string;
  type: UserType;
  roleId: number;
  /** type INSTRUCTOR: the instructor record; null = a new one from the name and email */
  instructorId: number | null;
  /** optional (12+ characters): adding with "" = the user chooses it from the emailed link; editing with "" = keep it */
  password: string;
  enabled: boolean;
}

/** backend: com.miva.admin.AdminRole */
export interface AdminRole {
  id: number;
  name: string;
  description: string | null;
  /** ADMIN, INSTRUCTOR, STUDENT: can't be changed or deleted */
  builtIn: boolean;
  /** the role whose permissions it also gets */
  parentId: number | null;
  parentName: string | null;
  /** given to this role itself */
  permissions: string[];
  /** its own plus inherited ones */
  allPermissions: string[];
  /** how many users have it */
  users: number;
}

/** backend: com.miva.admin.RoleForm (POST /api/admin/roles, PUT /api/admin/roles/{id}) */
export interface RoleForm {
  name: string;
  description: string;
  parentId: number | null;
  permissions: string[];
}

/** backend: com.miva.admin.UserOptions */
export interface UserOptions {
  /** false = no SMTP server set: "set your password" emails don't go out */
  emailOn: boolean;
  permissions: { code: string; description: string }[];
  /** userId: the user already linked to this instructor, or null */
  instructors: { id: number; name: string; email: string | null; active: boolean; userId: number | null }[];
}

/** Shortest password (backend: AdminBootstrap.MIN_PASSWORD_LENGTH) */
export const MIN_PASSWORD_LENGTH = 12;
/** Longest password (bcrypt: 72 bytes; backend AdminBootstrap.MAX_PASSWORD_BYTES) */
export const MAX_PASSWORD_LENGTH = 72;

/** backend: com.miva.privacy.PersonData: everything stored about one person (Privacy page, GDPR access). */
export interface PersonData {
  email: string;
  exportedAt: string;
  student: {
    id: number;
    firstName: string;
    lastName: string;
    email: string;
    phone: string | null;
    dateOfBirth: string | null;
    emergencyContactName: string | null;
    emergencyContactPhone: string | null;
    waiverSignedAt: string | null;
    marketingOptIn: boolean;
    notes: string | null;
    createdAt: string;
    privacyAcceptedAt: string | null;
    privacyVersion: string | null;
  } | null;
  /** most recent first */
  bookings: {
    id: number;
    className: string;
    classStartsAt: string;
    status: string;
    bookedAt: string;
    cancelledAt: string | null;
    price: number | null;
    paymentMethod: string | null;
    paymentStatus: string | null;
  }[];
  /** contact-form messages, newest first */
  messages: {
    id: number;
    sentAt: string;
    name: string;
    email: string;
    phone: string | null;
    interestedIn: string | null;
    message: string;
    status: string;
    privacyAcceptedAt: string | null;
    privacyVersion: string | null;
  }[];
  account: {
    id: number;
    email: string;
    firstName: string;
    lastName: string;
    type: string;
    role: string;
    enabled: boolean;
    createdAt: string;
    lastSignInAt: string | null;
  } | null;
}

/** backend: com.miva.privacy.Erased: what erasing a person did. */
export interface Erased {
  student: boolean;
  bookingsKept: number;
  upcomingCancelled: number;
  messagesDeleted: number;
  accountDeleted: boolean;
}
