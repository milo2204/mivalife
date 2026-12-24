import { useEffect, useRef, useState, type FormEvent } from "react";
import { addRole, deleteRole, updateRole } from "./adminApi";
import type { AdminRole, RoleForm, UserOptions } from "./adminTypes";

interface RolesPanelProps {
  roles: AdminRole[];
  options: UserOptions;
  /** after any change: the new list (the Users page also reloads its users) */
  onChanged: (roles: AdminRole[]) => Promise<void>;
  onError: (error: unknown) => string;
}

type Editing = null | { kind: "new" } | { kind: "role"; id: number };

/**
 * Roles: what users may do. ADMIN, INSTRUCTOR and STUDENT are built in (shown, not editable); roles
 * added here get chosen permissions and, optionally, everything another role may do.
 */
export default function RolesPanel({ roles, options, onChanged, onError }: RolesPanelProps) {
  const [editing, setEditing] = useState<Editing>(null);
  const [deleting, setDeleting] = useState<AdminRole | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  async function save(change: () => Promise<AdminRole[]>, message: string) {
    try {
      await onChanged(await change());
      setEditing(null);
      setNotice(message);
    } catch (e) {
      throw new Error(onError(e));
    }
  }

  return (
    <section className="admin-card">
      <div className="admin-card__head">
        <div>
          <h2>Roles</h2>
          <p className="muted">
            What users may do. A role gets its own permissions plus everything of the role it inherits from. The
            three built-in roles can't be changed; add your own for anything else.
          </p>
        </div>
        {editing?.kind !== "new" && (
          <button
            type="button"
            className="btn btn--small"
            onClick={() => {
              setNotice(null);
              setEditing({ kind: "new" });
            }}
          >
            Add role
          </button>
        )}
      </div>

      {notice && <p className="notice notice--ok">{notice}</p>}

      {editing?.kind === "new" && (
        <div className="admin-class admin-class--new">
          <h3>New role</h3>
          <RoleEditor
            roles={roles}
            options={options}
            onSave={(form) => save(() => addRole(form), `Added the role ${form.name.trim()}.`)}
            onCancel={() => setEditing(null)}
          />
        </div>
      )}

      <table className="slot-table category-table roles-table stack-table">
        <thead>
          <tr>
            <th>Role</th>
            <th>Inherits</th>
            <th>May do</th>
            <th>Users</th>
            <th aria-label="Actions" />
          </tr>
        </thead>
        <tbody>
          {roles.map((r) =>
            editing?.kind === "role" && editing.id === r.id ? (
              <tr key={r.id}>
                <td colSpan={5}>
                  <RoleEditor
                    initial={r}
                    roles={roles}
                    options={options}
                    onSave={(form) => save(() => updateRole(r.id, form), `Saved the role ${form.name.trim()}.`)}
                    onCancel={() => setEditing(null)}
                  />
                </td>
              </tr>
            ) : (
              <tr key={r.id}>
                <td className="stack-table__title">
                  <strong>{r.name}</strong>
                  {r.builtIn && <span className="users-table__tag">Built in</span>}
                  {r.description && <div className="muted">{r.description}</div>}
                </td>
                <td data-label="Inherits">{r.parentName ?? <span className="muted">None</span>}</td>
                <td className="roles-table__permissions" data-label="May do">
                  {r.allPermissions.length === 0 ? (
                    <span className="muted">Nothing yet</span>
                  ) : (
                    r.allPermissions.map((code) => (
                      <code key={code} className={r.permissions.includes(code) ? undefined : "roles-table__inherited"}>
                        {code}
                      </code>
                    ))
                  )}
                </td>
                <td data-label="Users">{r.users}</td>
                <td className="category-table__actions">
                  {!r.builtIn && (
                    <>
                      <button
                        type="button"
                        className="btn btn--ghost btn--small"
                        onClick={() => {
                          setNotice(null);
                          setEditing({ kind: "role", id: r.id });
                        }}
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        className="btn btn--ghost btn--small btn--ghost-danger"
                        onClick={() => {
                          setNotice(null);
                          setDeleting(r);
                        }}
                      >
                        Delete
                      </button>
                    </>
                  )}
                </td>
              </tr>
            ),
          )}
        </tbody>
      </table>
      <p className="muted roles-table__legend">
        Faded permissions come from the inherited role.
      </p>

      {deleting && (
        <DeleteRoleModal
          role={deleting}
          roles={roles}
          onDeleted={async (list) => {
            await onChanged(list);
            setEditing((e) => (e?.kind === "role" && e.id === deleting.id ? null : e));
            setDeleting(null);
            setNotice(`Deleted the role ${deleting.name}.`);
          }}
          onCancel={() => setDeleting(null)}
          onError={onError}
        />
      )}
    </section>
  );
}

interface RoleEditorProps {
  initial?: AdminRole;
  roles: AdminRole[];
  options: UserOptions;
  onSave: (form: RoleForm) => Promise<void>;
  onCancel: () => void;
}

/** Form to add a role or edit one: name, description, inherited role, permissions. */
function RoleEditor({ initial, roles, options, onSave, onCancel }: RoleEditorProps) {
  const [form, setForm] = useState<RoleForm>(() => ({
    name: initial?.name ?? "",
    description: initial?.description ?? "",
    parentId: initial?.parentId ?? null,
    permissions: initial?.permissions ?? [],
  }));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // What the chosen parent already gives (shown ticked and locked)
  const inherited = roles.find((r) => r.id === form.parentId)?.allPermissions ?? [];

  function toggle(code: string, on: boolean) {
    setForm((f) => ({
      ...f,
      permissions: on ? [...f.permissions, code] : f.permissions.filter((c) => c !== code),
    }));
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      // Don't repeat what the parent already gives
      await onSave({ ...form, permissions: form.permissions.filter((c) => !inherited.includes(c)) });
    } catch (e) {
      setError(e instanceof Error ? e.message : "Something went wrong.");
      setBusy(false);
    }
  }

  return (
    <form className="form admin-form" onSubmit={submit}>
      <label>
        Name
        <input
          value={form.name}
          onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))}
          required
          maxLength={30}
          title="Letters, digits, spaces, - or _"
          placeholder="Front desk"
          autoFocus
        />
      </label>
      <label>
        <span>
          Also may do everything of <span className="muted">(optional)</span>
        </span>
        <select
          value={form.parentId ?? ""}
          onChange={(e) => setForm((f) => ({ ...f, parentId: e.target.value === "" ? null : Number(e.target.value) }))}
        >
          <option value="">No other role</option>
          {roles
            .filter((r) => r.id !== initial?.id)
            .map((r) => (
              <option key={r.id} value={r.id}>
                {r.name}
              </option>
            ))}
        </select>
      </label>
      <label className="form__full">
        <span>
          Description <span className="muted">(optional)</span>
        </span>
        <input
          value={form.description}
          onChange={(e) => setForm((f) => ({ ...f, description: e.target.value }))}
          maxLength={200}
          placeholder="Checks people in and sees registrations"
        />
      </label>
      <fieldset className="form__full roles-permissions">
        <legend>Permissions</legend>
        {options.permissions.map((p) => {
          const fromParent = inherited.includes(p.code);
          return (
            <label key={p.code} className="admin-check roles-permissions__item">
              <input
                type="checkbox"
                checked={fromParent || form.permissions.includes(p.code)}
                disabled={fromParent}
                onChange={(e) => toggle(p.code, e.target.checked)}
              />
              <span>
                <code>{p.code}</code> <span className="muted">{p.description}</span>
                {fromParent && <span className="muted"> · from the inherited role</span>}
              </span>
            </label>
          );
        })}
      </fieldset>
      <div className="form__full admin-form__actions">
        <button type="button" className="btn btn--ghost btn--small" onClick={onCancel} disabled={busy}>
          Cancel
        </button>
        <button type="submit" className="btn btn--small" disabled={busy}>
          {busy ? "Saving…" : initial ? "Save changes" : "Add role"}
        </button>
      </div>
      {error && <p className="notice notice--error form__full">{error}</p>}
    </form>
  );
}

interface DeleteRoleModalProps {
  role: AdminRole;
  roles: AdminRole[];
  onDeleted: (roles: AdminRole[]) => Promise<void>;
  onCancel: () => void;
  onError: (error: unknown) => string;
}

/** Asks before deleting a role. One that users have, or that another role inherits, can't be deleted yet. */
function DeleteRoleModal({ role, roles, onDeleted, onCancel, onError }: DeleteRoleModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const children = roles.filter((r) => r.parentId === role.id).map((r) => r.name);
  const blocked = role.users > 0 || children.length > 0;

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
      await onDeleted(await deleteRole(role.id));
    } catch (e) {
      setError(onError(e));
      setBusy(false);
    }
  }

  return (
    <dialog
      ref={dialogRef}
      className="modal modal--alert payment-confirm"
      aria-labelledby="delete-role-title"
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
          <h3 id="delete-role-title">{blocked ? `${role.name} can't be deleted yet` : `Delete ${role.name}?`}</h3>
          <button type="button" className="modal__close" onClick={cancel} aria-label="Close">
            ×
          </button>
        </header>
        {role.users > 0 && (
          <p className="payment-confirm__email payment-confirm__email--not_verified">
            {role.users === 1 ? "1 user has" : `${role.users} users have`} this role. Give them another role first
            (Edit on the user).
          </p>
        )}
        {children.length > 0 && (
          <p className="payment-confirm__email payment-confirm__email--not_verified">
            <strong>{children.join(", ")}</strong> inherit{children.length === 1 ? "s" : ""} from it. Change that
            first.
          </p>
        )}
        {!blocked && <p>Nobody has this role. It will be removed.</p>}
        {error && <p className="notice notice--error">{error}</p>}
        <div className="modal__actions">
          <button type="button" className="btn btn--ghost" onClick={cancel} disabled={busy} autoFocus>
            {blocked ? "Close" : "Cancel"}
          </button>
          {!blocked && (
            <button type="button" className="btn btn--danger" onClick={confirm} disabled={busy}>
              {busy ? "Deleting…" : "Delete role"}
            </button>
          )}
        </div>
      </div>
    </dialog>
  );
}
