import { useCallback, useEffect, useState } from "react";
import { ApiError } from "../api";
import { getSession, signOut } from "./adminApi";
import { PERMISSIONS, type UserInfo } from "./adminTypes";
import SignIn from "./SignIn";
import MonthsPanel from "./MonthsPanel";
import ClassesPanel from "./ClassesPanel";
import CategoriesPanel from "./CategoriesPanel";
import StudentsPanel from "./StudentsPanel";
import UsersPanel from "./UsersPanel";
import PrivacyPanel from "./PrivacyPanel";
import AnnouncementsPanel from "./AnnouncementsPanel";

/**
 * The admin page's pages: managing the studio, the class categories (/admin.html#categories), the
 * registered students (/admin.html#students), the home page's announcements (/admin.html#announcements), the users and roles (/admin.html#users) or privacy
 * requests (/admin.html#privacy).
 */
type View = "studio" | "categories" | "announcements" | "students" | "users" | "privacy";

function viewFromHash(): View {
  if (window.location.hash === "#users") return "users";
  if (window.location.hash === "#privacy") return "privacy";
  if (window.location.hash === "#students") return "students";
  if (window.location.hash === "#categories") return "categories";
  if (window.location.hash === "#announcements") return "announcements";
  return "studio";
}

type State =
  | { kind: "loading" }
  | { kind: "error"; message: string }
  | { kind: "signedOut"; notice?: string }
  | { kind: "signedIn"; user: UserInfo };

/** The admin page (/admin.html): sign in, then manage classes, weekly times and registration months. */
export default function AdminApp() {
  const [state, setState] = useState<State>({ kind: "loading" });
  const [view, setView] = useState<View>(viewFromHash);

  useEffect(() => {
    const onHash = () => setView(viewFromHash());
    window.addEventListener("hashchange", onHash);
    return () => window.removeEventListener("hashchange", onHash);
  }, []);

  // On a narrow screen the tabs scroll sideways: keep the open one in view
  useEffect(() => {
    document
      .querySelector('.admin-nav [aria-current="page"]')
      ?.scrollIntoView({ block: "nearest", inline: "nearest" });
  }, [view, state.kind]);

  const loadSession = useCallback((notice?: string) => {
    // Also gives the browser the CSRF cookie needed to sign in
    getSession()
      .then((s) => setState(s.user ? { kind: "signedIn", user: s.user } : { kind: "signedOut", notice }))
      .catch((e: unknown) =>
        setState({ kind: "error", message: e instanceof Error ? e.message : "The server can't be reached." }),
      );
  }, []);

  useEffect(() => loadSession(), [loadSession]);

  /** Panels call this on any failed request; a 401 means the session ended. */
  const onError = useCallback(
    (error: unknown): string => {
      if (error instanceof ApiError && error.status === 401) {
        loadSession("Your session ended. Please sign in again.");
      }
      return error instanceof Error ? error.message : "Something went wrong.";
    },
    [loadSession],
  );

  async function handleSignOut() {
    try {
      await signOut();
    } finally {
      loadSession("You're signed out.");
    }
  }

  if (state.kind === "loading") return <p className="admin-status">Loading…</p>;
  if (state.kind === "error") return <p className="admin-status notice notice--error">{state.message}</p>;
  if (state.kind === "signedOut") {
    return <SignIn notice={state.notice} onSignedIn={(user) => setState({ kind: "signedIn", user })} />;
  }

  const { user } = state;
  const can = (permission: string) => user.permissions.includes(permission);
  const canManageClasses = can(PERMISSIONS.classes);
  const canManageMonths = can(PERMISSIONS.months);
  const canSeeStudents = can(PERMISSIONS.registrations);
  const canManageUsers = can(PERMISSIONS.users);
  const canHandlePrivacy = can(PERMISSIONS.privacy);
  const canManageAnnouncements = can(PERMISSIONS.announcements);
  // Each page needs its permission; otherwise the studio page shows
  const shown: View =
    view === "privacy" && canHandlePrivacy
      ? "privacy"
      : view === "users" && canManageUsers
      ? "users"
      : view === "students" && canSeeStudents
        ? "students"
        : view === "categories" && canManageClasses
          ? "categories"
          : view === "announcements" && canManageAnnouncements
            ? "announcements"
            : "studio";

  return (
    <div className="admin">
      <header className="admin-header">
        <div className="admin-header__inner">
          <p className="admin-header__brand">
            MIVA LIFE <span>admin</span>
          </p>
          <div className="admin-header__user">
            <span>
              {user.firstName} {user.lastName} · <strong>{user.role}</strong>
            </span>
            <a className="btn btn--ghost btn--small" href="/">
              View website
            </a>
            <button type="button" className="btn btn--small" onClick={handleSignOut}>
              Sign out
            </button>
          </div>
        </div>
      </header>

      {(canSeeStudents || canManageClasses || canManageUsers || canHandlePrivacy || canManageAnnouncements) && (
        <nav className="admin-nav" aria-label="Admin pages">
          <div className="admin-nav__inner">
            <a href="#" aria-current={shown === "studio" ? "page" : undefined}>
              Classes &amp; months
            </a>
            {canManageClasses && (
              <a href="#categories" aria-current={shown === "categories" ? "page" : undefined}>
                Categories
              </a>
            )}
            {canManageAnnouncements && (
              <a href="#announcements" aria-current={shown === "announcements" ? "page" : undefined}>
                Announcements
              </a>
            )}
            {canSeeStudents && (
              <a href="#students" aria-current={shown === "students" ? "page" : undefined}>
                Registered students
              </a>
            )}
            {canManageUsers && (
              <a href="#users" aria-current={shown === "users" ? "page" : undefined}>
                Users
              </a>
            )}
            {canHandlePrivacy && (
              <a href="#privacy" aria-current={shown === "privacy" ? "page" : undefined}>
                Privacy
              </a>
            )}
          </div>
        </nav>
      )}

      <main className="admin-main">
        {shown === "categories" && <CategoriesPanel onError={onError} />}
        {shown === "announcements" && <AnnouncementsPanel onError={onError} />}
        {shown === "users" && <UsersPanel me={user} onError={onError} />}
        {shown === "privacy" && <PrivacyPanel onError={onError} />}
        {shown === "students" && <StudentsPanel
            canMarkPayments={can(PERMISSIONS.payments)}
            canDelete={can(PERMISSIONS.deleteRegistrations)}
            onError={onError}
          />}
        {shown === "studio" && !canManageClasses && !canManageMonths && (
          <p className="notice notice--error">
            Your account ({user.role}) can't manage the studio. Ask an admin to change your role.
          </p>
        )}
        {shown === "studio" && canManageMonths && <MonthsPanel onError={onError} />}
        {shown === "studio" && canManageClasses && <ClassesPanel canEditTimes={can(PERMISSIONS.schedules)} onError={onError} />}
      </main>
    </div>
  );
}
