import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { addUser, deleteUser, getRoles, getUserOptions, getUsers, sendPasswordLink, updateUser } from "./adminApi";
import {
  MAX_PASSWORD_LENGTH,
  MIN_PASSWORD_LENGTH,
  USER_TYPES,
  type AdminRole,
  type AdminUser,
  type UserForm,
  type UserInfo,
  type UserOptions,
  type UserType,
} from "./adminTypes";
import { shortInstant } from "./format";
import RolesPanel from "./RolesPanel";

interface UsersPanelProps {
  /** the signed-in admin: their own row can't be deleted or disabled */
  me: UserInfo;
  onError: (error: unknown) => string;
}

type Editing = null | { kind: "new" } | { kind: "user"; id: number };

function typeLabel(type: UserType): string {
  return USER_TYPES.find((t) => t.value === type)?.label ?? type;
}

/**
 * The Users page (/admin.html#users): sign-in accounts with their type (staff, instructor, student) and
 * role (what they may do), and below, the roles with their permissions.
 */
export default function UsersPanel({ me, onError }: UsersPanelProps) {
  const [users, setUsers] = useState<AdminUser[] | null>(null);
  const [roles, setRoles] = useState<AdminRole[] | null>(null);
  const [options, setOptions] = useState<UserOptions | null>(null);
  const [editing, setEditing] = useState<Editing>(null);
  const [deleting, setDeleting] = useState<AdminUser | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  /** user id whose password link is being sent */
  const [sendingLink, setSendingLink] = useState<number | null>(null);

  const load = useCallback(() => {
    Promise.all([getUsers(), getRoles(), getUserOptions()])
      .then(([u, r, o]) => {
        setUsers(u);
        setRoles(r);
        setOptions(o);
      })
      .catch((e: unknown) => setError(onError(e)));
  }, [onError]);

  useEffect(load, [load]);

  /** Runs a change from the form; a failed one is shown by the form, so this rethrows. */
  async function save(change: () => Promise<AdminUser[]>, message: string) {
    try {
      setUsers(await change());
      setEditing(null);
      setError(null);
      setNotice(message);
      // Role user counts and which instructors are taken have changed
      setRoles(await getRoles());
      setOptions(await getUserOptions());
    } catch (e) {
      throw new Error(onError(e));
    }
  }

  /** After a role change: names and counts in the users table may have changed */
  async function rolesChanged(list: AdminRole[]) {
    setRoles(list);
    try {
      setUsers(await getUsers());
    } catch (e) {
      setError(onError(e));
    }
  }

  async function sendLink(u: AdminUser) {
    setSendingLink(u.id);
    setNotice(null);
    try {
      await sendPasswordLink(u.id);
      setError(null);
      setNotice(
        `Sent the reset password email to ${u.email}. The link works once, for 15 minutes; ` +
          "their current password keeps working until they use it.",
      );
    } catch (e) {
      setError(onError(e));
    } finally {
      setSendingLink(null);
    }
  }

  const ready = users && roles && options;
  /** after adding someone: mention the email they're getting */
  const welcome = (form: UserForm) =>
    `Added ${form.firstName.trim()} ${form.lastName.trim()}.` +
    (options?.emailOn
      ? ` We emailed ${form.email.trim()} a link to set their password (it works for 15 minutes).`
      : " No email was sent: email isn't set up on the server.");

  return (
    <>
      <section className="admin-card">
        <div className="admin-card__head">
          <div>
            <h2>Users</h2>
            <p className="muted">
              People who can sign in to this admin page. The <strong>type</strong> says who they are; the{" "}
              <strong>role</strong> decides what they may do.
            </p>
          </div>
          {ready && editing?.kind !== "new" && (
            <button
              type="button"
              className="btn btn--small"
              onClick={() => {
                setNotice(null);
                setEditing({ kind: "new" });
              }}
            >
              Add user
            </button>
          )}
        </div>

        {error && <p className="notice notice--error">{error}</p>}
        {notice && <p className="notice notice--ok">{notice}</p>}
        {options && !options.emailOn && (
          <p className="notice notice--error">
            Email isn't set up on the server (SPRING_MAIL_HOST), so new users don't get the link to set their
            password, and Reset Password can't send its email. Give them a password yourself (Edit).
          </p>
        )}
        {!ready && !error && <p className="muted">Loading…</p>}

        {ready && editing?.kind === "new" && (
          <div className="admin-class admin-class--new">
            <h3>New user</h3>
            <UserEditor
              roles={roles}
              options={options}
              emailOn={options.emailOn}
              onSave={(form) => save(() => addUser(form), welcome(form))}
              onCancel={() => setEditing(null)}
            />
          </div>
        )}

        {ready && (
          <table className="slot-table category-table users-table stack-table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Email</th>
                <th>Type</th>
                <th>Role</th>
                <th>Last sign-in</th>
                <th aria-label="Actions" />
              </tr>
            </thead>
            <tbody>
              {users.map((u) => {
                const isMe = u.email.toLowerCase() === me.email.toLowerCase();
                return editing?.kind === "user" && editing.id === u.id ? (
                  <tr key={u.id}>
                    <td colSpan={6}>
                      <UserEditor
                        initial={u}
                        isMe={isMe}
                        roles={roles}
                        options={options}
                        onSave={(form) =>
                          save(() => updateUser(u.id, form), `Saved ${form.firstName.trim()} ${form.lastName.trim()}.`)
                        }
                        onCancel={() => setEditing(null)}
                      />
                    </td>
                  </tr>
                ) : (
                  <tr key={u.id} className={u.enabled ? undefined : "users-table__off"}>
                    <td className="stack-table__title">
                      <strong>
                        {u.firstName} {u.lastName}
                      </strong>
                      {isMe && <span className="users-table__tag">You</span>}
                      {!u.enabled && <span className="users-table__tag users-table__tag--off">Disabled</span>}
                    </td>
                    <td data-label="Email" className="stack-table__wrap">{u.email}</td>
                    <td data-label="Type">
                      {typeLabel(u.type)}
                      {u.type === "INSTRUCTOR" && u.instructorName && (
                        <div className="muted">{u.instructorName}</div>
                      )}
                    </td>
                    <td data-label="Role">{u.roleName}</td>
                    <td data-label="Last sign-in">{u.lastLoginAt ? shortInstant(u.lastLoginAt) : <span className="muted">Never</span>}</td>
                    <td className="category-table__actions">
                      <button
                        type="button"
                        className="btn btn--ghost btn--small"
                        onClick={() => {
                          setNotice(null);
                          setEditing({ kind: "user", id: u.id });
                        }}
                      >
                        Edit
                      </button>
                      {/* Emails a reset link (15 minutes); their current password keeps working until they use it */}
                      <button
                        type="button"
                        className="btn btn--ghost btn--small"
                        disabled={sendingLink !== null || !options.emailOn}
                        title={
                          options.emailOn
                            ? `Email ${u.email} a link to choose a new password (works once, for 15 minutes)`
                            : "Email isn't set up on the server, so no reset email can be sent"
                        }
                        onClick={() => void sendLink(u)}
                      >
                        {sendingLink === u.id ? "Sending…" : "Reset Password"}
                      </button>
                      <button
                        type="button"
                        className="btn btn--ghost btn--small btn--ghost-danger"
                        disabled={isMe}
                        title={isMe ? "You can't delete your own account" : undefined}
                        onClick={() => {
                          setNotice(null);
                          setDeleting(u);
                        }}
                      >
                        Delete
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}

        {deleting && (
          <DeleteUserModal
            user={deleting}
            onDeleted={(list) => {
              setUsers(list);
              setEditing((e) => (e?.kind === "user" && e.id === deleting.id ? null : e));
              setDeleting(null);
              setError(null);
              setNotice(`Deleted ${deleting.firstName} ${deleting.lastName}.`);
              getRoles().then(setRoles).catch(() => undefined);
              getUserOptions().then(setOptions).catch(() => undefined);
            }}
            onCancel={() => setDeleting(null)}
            onError={onError}
          />
        )}
      </section>

      {ready && <RolesPanel roles={roles} options={options} onChanged={rolesChanged} onError={onError} />}
    </>
  );
}

interface UserEditorProps {
  initial?: AdminUser;
  /** editing your own account: no disabling, and keep a role with users.manage */
  isMe?: boolean;
  /** adding: the user gets an email to set their password, so the password field is optional */
  emailOn?: boolean;
  roles: AdminRole[];
  options: UserOptions;
  onSave: (form: UserForm) => Promise<void>;
  onCancel: () => void;
}

/** Form to add a user or edit one. */
function UserEditor({ initial, isMe = false, emailOn = false, roles, options, onSave, onCancel }: UserEditorProps) {
  const defaultRole = roles.find((r) => r.name === "STUDENT") ?? roles[0];
  const [form, setForm] = useState<UserForm>(() => ({
    email: initial?.email ?? "",
    firstName: initial?.firstName ?? "",
    lastName: initial?.lastName ?? "",
    type: initial?.type ?? "STAFF",
    roleId: initial?.roleId ?? defaultRole?.id ?? 0,
    instructorId: initial?.instructorId ?? null,
    password: "",
    enabled: initial?.enabled ?? true,
  }));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function set<K extends keyof UserForm>(key: K, value: UserForm[K]) {
    setForm((f) => ({ ...f, [key]: value }));
  }

  // Instructors free to link: not linked to another user
  const freeInstructors = options.instructors.filter((i) => i.userId === null || i.userId === initial?.id);
  const role = roles.find((r) => r.id === form.roleId);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await onSave(form);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong.");
      setBusy(false);
    }
  }

  return (
    <form className="form admin-form" onSubmit={submit}>
      <label>
        First name
        <input
          value={form.firstName}
          onChange={(e) => set("firstName", e.target.value)}
          required
          maxLength={60}
          autoComplete="off"
          autoFocus
        />
      </label>
      <label>
        Last name
        <input
          value={form.lastName}
          onChange={(e) => set("lastName", e.target.value)}
          required
          maxLength={60}
          autoComplete="off"
        />
      </label>
      <label>
        Email <span className="muted">(they sign in with it)</span>
        <input
          type="email"
          value={form.email}
          onChange={(e) => set("email", e.target.value)}
          required
          maxLength={200}
          autoComplete="off"
        />
      </label>
      <label>
        <span>
          {initial ? "New password" : "Password"}{" "}
          <span className="muted">
            (
            {initial
              ? "empty = keep it; "
              : emailOn
                ? "optional: they get an email to choose their own; "
                : ""}
            at least {MIN_PASSWORD_LENGTH} characters)
          </span>
        </span>
        <input
          type="password"
          value={form.password}
          onChange={(e) => set("password", e.target.value)}
          required={!initial && !emailOn}
          minLength={form.password === "" ? undefined : MIN_PASSWORD_LENGTH}
          maxLength={MAX_PASSWORD_LENGTH}
          autoComplete="new-password"
        />
      </label>

      <fieldset className="form__full users-type">
        <legend>Type</legend>
        {USER_TYPES.map((t) => (
          <label key={t.value} className={form.type === t.value ? "users-type__option users-type__option--on" : "users-type__option"}>
            <input
              type="radio"
              name="userType"
              value={t.value}
              checked={form.type === t.value}
              onChange={() => set("type", t.value)}
            />
            <span>
              <strong>{t.label}</strong>
              <span className="muted">{t.hint}</span>
            </span>
          </label>
        ))}
      </fieldset>

      {form.type === "INSTRUCTOR" && (
        <label className="form__full">
          Instructor record <span className="muted">(shown on class times)</span>
          <select
            value={form.instructorId ?? ""}
            onChange={(e) => set("instructorId", e.target.value === "" ? null : Number(e.target.value))}
          >
            <option value="">New instructor from this name and email</option>
            {freeInstructors.map((i) => (
              <option key={i.id} value={i.id}>
                {i.name}
                {i.email ? ` (${i.email})` : ""}
                {i.active ? "" : " · inactive"}
              </option>
            ))}
          </select>
        </label>
      )}
      {form.type === "STUDENT" && (
        <p className="form__full muted users-type__note">
          Linked to the registered student with the same email (made if there isn't one), so their classes
          show under their account.
        </p>
      )}

      <label>
        Role <span className="muted">(what they may do)</span>
        <select value={form.roleId} onChange={(e) => set("roleId", Number(e.target.value))} required>
          {roles.map((r) => (
            <option key={r.id} value={r.id}>
              {r.name}
            </option>
          ))}
        </select>
      </label>
      <label className="admin-check users-enabled">
        <input
          type="checkbox"
          checked={form.enabled}
          onChange={(e) => set("enabled", e.target.checked)}
          disabled={isMe}
        />
        Can sign in {isMe && <span className="muted">(you can't disable yourself)</span>}
      </label>
      {role && (
        <p className="form__full muted users-role-summary">
          {role.name} may: {role.allPermissions.length === 0 ? "nothing yet" : role.allPermissions.join(", ")}
        </p>
      )}

      <div className="form__full admin-form__actions">
        <button type="button" className="btn btn--ghost btn--small" onClick={onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn btn--small" disabled={busy}>
          {busy ? "Saving…" : initial ? "Save changes" : "Add user"}
        </button>
      </div>
      {error && <p className="notice notice--error form__full">{error}</p>}
    </form>
  );
}

interface DeleteUserModalProps {
  user: AdminUser;
  onDeleted: (users: AdminUser[]) => void;
  onCancel: () => void;
  onError: (error: unknown) => string;
}

/** Asks before deleting a user. Their student or instructor record stays. */
function DeleteUserModal({ user, onDeleted, onCancel, onError }: DeleteUserModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  function cancel() {
    if (!busy) onCancel();
  }

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      onDeleted(await deleteUser(user.id));
    } catch (e) {
      setError(onError(e));
      setBusy(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert payment-confirm"
      aria-labelledby="delete-user-title"
      onCancel={(event) => {
        event.preventDefault(); // Esc
        cancel();
      }}
      onClick={(event) => {
        if (event.target === dialogRef.current) cancel(); // click on the backdrop
      }}
    >
      <div className="modal__panel">
        <header className="modal__head">
          <h3 id="delete-user-title">
            Delete {user.firstName} {user.lastName}?
          </h3>
          <button type="button" className="modal__close" onClick={cancel} aria-label="Close">
            ×
          </button>
        </header>
        <p>
          <strong>{user.email}</strong> won't be able to sign in any more (if they're signed in now, they're signed
          out). This can't be undone; to stop them for a while instead, use Edit and untick "Can sign in".
        </p>
        {user.type !== "STAFF" && (
          <p className="muted">
            Their {user.type === "INSTRUCTOR" ? "instructor record and class times" : "student record and registrations"}{" "}
            stay.
          </p>
        )}
        {error && <p className="notice notice--error">{error}</p>}
        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={cancel} disabled={busy} autoFocus>
            Cancel
          </button>
          <button type="button" className="btn btn--danger" onClick={confirm} disabled={busy}>
            {busy ? "Deleting…" : "Delete user"}
          </button>
        </div>
      </div>
    </dialog>
  );
}
