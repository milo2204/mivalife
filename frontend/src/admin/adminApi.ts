import { ApiError } from "../api";
import type { ProblemDetail } from "../types";
import type {
  AdminAnnouncement,
  AdminCategory,
  AnnouncementForm,
  AdminClass,
  AdminOptions,
  AdminRole,
  AdminUser,
  BookingsDeleted,
  CategoryForm,
  ClassForm,
  Erased,
  PersonData,
  ClassUsage,
  MonthStatus,
  PaymentResult,
  PaymentStatus,
  RegisteredStudent,
  RoleForm,
  SessionInfo,
  SlotForm,
  UserForm,
  UserOptions,
} from "./adminTypes";

// The admin page's calls. Sign-in lives in an HTTP-only session cookie the browser sends by itself.
// Changes (POST, PUT, DELETE) also need the CSRF token: the server puts it in the XSRF-TOKEN cookie
// (on GET /api/auth/session) and expects it back in the X-XSRF-TOKEN header.

function csrfToken(): string | undefined {
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
  return match?.[1] ? decodeURIComponent(match[1]) : undefined;
}

async function call<T>(path: string, method = "GET", body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  // A FormData body (a file upload) is sent as multipart: the browser sets its Content-Type itself
  const isForm = body instanceof FormData;
  if (body !== undefined && !isForm) headers["Content-Type"] = "application/json";
  if (method !== "GET") {
    const token = csrfToken();
    if (token) headers["X-XSRF-TOKEN"] = token;
  }
  const response = await fetch(path, {
    method,
    headers,
    credentials: "same-origin",
    body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
  });

  if (!response.ok) {
    let message =
      response.status === 401
        ? "Please sign in."
        : response.status === 403
          ? "Your account isn't allowed to do that."
          : `Request failed (${response.status})`;
    let code: string | undefined;
    try {
      const problem = (await response.json()) as ProblemDetail;
      if (problem.detail) message = problem.detail;
      code = problem.code;
    } catch {
      // no JSON body
    }
    throw new ApiError(message, response.status, code);
  }
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export const getSession = () => call<SessionInfo>("/api/auth/session");
export const signIn = (email: string, password: string) =>
  call<SessionInfo>("/api/auth/login", "POST", { email, password });
export const signOut = () => call<void>("/api/auth/logout", "POST");

export const getClasses = () => call<AdminClass[]>("/api/admin/classes");
export const getOptions = () => call<AdminOptions>("/api/admin/options");
export const addClass = (form: ClassForm) => call<AdminClass>("/api/admin/classes", "POST", form);
export const updateClass = (id: number, form: ClassForm) =>
  call<AdminClass>(`/api/admin/classes/${id}`, "PUT", form);
export const getCategories = () => call<AdminCategory[]>("/api/admin/categories");
export const addCategory = (form: CategoryForm) => call<AdminCategory[]>("/api/admin/categories", "POST", form);
export const updateCategory = (id: number, form: CategoryForm) =>
  call<AdminCategory[]>(`/api/admin/categories/${id}`, "PUT", form);
/** Only an empty category can be deleted; otherwise the error lists its classes. */
export const deleteCategory = (id: number) => call<AdminCategory[]>(`/api/admin/categories/${id}`, "DELETE");
export const getClassUsage =(id: number) => call<ClassUsage>(`/api/admin/classes/${id}/usage`);
/** Deletes the class with its weekly times, dates and every registration for it. */
export const deleteClass = (id: number) => call<ClassUsage>(`/api/admin/classes/${id}`, "DELETE");
/** Sets or replaces the photo on the class's card (JPEG, PNG or WEBP, at most 5 MB). */
export const setClassPhoto = (id: number, photo: Blob) => {
  const form = new FormData();
  form.append("image", photo, "photo");
  return call<AdminClass>(`/api/admin/classes/${id}/image`, "POST", form);
};
export const removeClassPhoto = (id: number) => call<AdminClass>(`/api/admin/classes/${id}/image`, "DELETE");
export const addSlot = (classId: number, form: SlotForm) =>
  call<AdminClass>(`/api/admin/classes/${classId}/schedules`, "POST", form);
export const removeSlot = (slotId: number) => call<AdminClass>(`/api/admin/schedules/${slotId}`, "DELETE");

export const getAnnouncements = () => call<AdminAnnouncement[]>("/api/admin/announcements");
export const addAnnouncement = (form: AnnouncementForm) =>
  call<AdminAnnouncement>("/api/admin/announcements", "POST", form);
export const updateAnnouncement = (id: number, form: AnnouncementForm) =>
  call<AdminAnnouncement>(`/api/admin/announcements/${id}`, "PUT", form);
export const deleteAnnouncement = (id: number) => call<void>(`/api/admin/announcements/${id}`, "DELETE");
/** New carousel order: every slide's id, first to last. */
export const reorderAnnouncements = (ids: number[]) =>
  call<AdminAnnouncement[]>("/api/admin/announcements/order", "PUT", ids);
export const setAnnouncementImage = (id: number, image: Blob) => {
  const form = new FormData();
  form.append("image", image, "image");
  return call<AdminAnnouncement>(`/api/admin/announcements/${id}/image`, "POST", form);
};
export const removeAnnouncementImage = (id: number) =>
  call<AdminAnnouncement>(`/api/admin/announcements/${id}/image`, "DELETE");

export const getMonths = () => call<MonthStatus[]>("/api/admin/registration-months");
export const openMonth = (month: string) =>
  call<MonthStatus[]>(`/api/admin/registration-months/${encodeURIComponent(month)}`, "POST");
export const closeMonth = (month: string) =>
  call<MonthStatus[]>(`/api/admin/registration-months/${encodeURIComponent(month)}`, "DELETE");

/** Deletes one class line of a student (a bundle's classes all go). No email is sent. */
export const deleteBookings = (studentId: number, bookingIds: number[]) =>
  call<BookingsDeleted>(`/api/admin/students/${studentId}/bookings/delete`, "POST", { bookingIds });
/** Deletes a student with all their registrations. No email is sent. */
export const deleteStudent = (studentId: number) =>
  call<BookingsDeleted>(`/api/admin/students/${studentId}`, "DELETE");

/** Everyone who registered, with their dates and how they pay (admins only) */
export const getStudents = () => call<RegisteredStudent[]>("/api/admin/students");

/** Paid (VERIFIED) or Not paid (NOT_VERIFIED) emails the student; PENDING (undo) sends nothing. Admins only. */
export const markPayment = (studentId: number, status: PaymentStatus, bookingIds: number[]) =>
  call<PaymentResult>(`/api/admin/students/${studentId}/payment`, "POST", { status, bookingIds });

// Users page (users.manage)
export const getUsers = () => call<AdminUser[]>("/api/admin/users");
export const addUser = (form: UserForm) => call<AdminUser[]>("/api/admin/users", "POST", form);
export const updateUser = (id: number, form: UserForm) => call<AdminUser[]>(`/api/admin/users/${id}`, "PUT", form);
export const deleteUser = (id: number) => call<AdminUser[]>(`/api/admin/users/${id}`, "DELETE");
/** Emails the user a new "set your password" link (15 minutes); older links stop working. */
export const sendPasswordLink = (id: number) => call<void>(`/api/admin/users/${id}/password-link`, "POST");
export const getRoles = () => call<AdminRole[]>("/api/admin/roles");
export const addRole = (form: RoleForm) => call<AdminRole[]>("/api/admin/roles", "POST", form);
export const updateRole = (id: number, form: RoleForm) => call<AdminRole[]>(`/api/admin/roles/${id}`, "PUT", form);
/** Only a custom role nobody has (and no role inherits from) can be deleted. */
export const deleteRole = (id: number) => call<AdminRole[]>(`/api/admin/roles/${id}`, "DELETE");
export const getUserOptions = () => call<UserOptions>("/api/admin/user-options");

// Privacy page (GDPR). The email goes in the body, never in the address (it would end up in server logs).
/** Everything stored about the person with this email; 404 when nothing is. */
export const lookupPerson = (email: string) => call<PersonData>("/api/admin/privacy/lookup", "POST", { email });
/** Forgets them: messages and account deleted, student record emptied (amounts kept), upcoming classes cancelled. */
export const erasePerson = (email: string) => call<Erased>("/api/admin/privacy/erase", "POST", { email });
