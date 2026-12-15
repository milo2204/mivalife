package com.miva.admin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.miva.privacy.Masked;
import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Instructor;
import com.miva.domain.InstructorRepository;
import com.miva.domain.Permission;
import com.miva.domain.PasswordResetTokenRepository;
import com.miva.domain.PermissionRepository;
import com.miva.domain.Role;
import com.miva.domain.RoleRepository;
import com.miva.domain.Student;
import com.miva.domain.StudentRepository;
import com.miva.domain.UserType;
import com.miva.security.AdminBootstrap;
import com.miva.security.PasswordLinkMailer;
import com.miva.security.PasswordLinks;

/**
 * The admin page's Users page: sign-in accounts (with their type and role) and roles (with their
 * permissions). Needs users.manage (see UserAdminController).
 *
 * Safety: the three built-in roles (ADMIN, INSTRUCTOR, STUDENT) can't be changed or deleted, and no
 * change may leave the admin making it unable to manage users (deleting or disabling themselves, or
 * taking users.manage away from their own role). That also means at least one admin always remains.
 * Every change is logged ("journalctl -u miva | grep USERS").
 */
@Service
@Transactional
public class UserAdmin {

    private static final Logger log = LoggerFactory.getLogger(UserAdmin.class);

    private final AppUserRepository users;
    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final InstructorRepository instructors;
    private final StudentRepository students;
    private final PasswordEncoder passwordEncoder;
    private final PasswordLinks passwordLinks;
    private final PasswordLinkMailer passwordMailer;
    private final PasswordResetTokenRepository resetTokens;

    public UserAdmin(AppUserRepository users, RoleRepository roles, PermissionRepository permissions,
                     InstructorRepository instructors, StudentRepository students, PasswordEncoder passwordEncoder,
                     PasswordLinks passwordLinks, PasswordLinkMailer passwordMailer,
                     PasswordResetTokenRepository resetTokens) {
        this.resetTokens = resetTokens;
        this.passwordLinks = passwordLinks;
        this.passwordMailer = passwordMailer;
        this.users = users;
        this.roles = roles;
        this.permissions = permissions;
        this.instructors = instructors;
        this.students = students;
        this.passwordEncoder = passwordEncoder;
    }

    // ------------------------------------------------------------------ users

    @Transactional(readOnly = true)
    public List<AdminUser> listUsers() {
        return users.findAllByOrderByFirstNameAscLastNameAscIdAsc().stream().map(UserAdmin::toAdmin).toList();
    }

    /**
     * Adds the user and emails them a link to choose their own password (valid 15 minutes, PasswordLinks).
     * The admin may also set a password; without one the account has a random one nobody knows until
     * the user sets theirs with the link.
     */
    public List<AdminUser> addUser(UserForm form, long actorId, String actorEmail) {
        String email = email(form);
        requireFreeEmail(email, null);
        String password = form.password() == null ? "" : form.password();
        if (!password.isEmpty() && AdminBootstrap.passwordProblem(password) != null) {
            throw bad(AdminBootstrap.passwordProblem(password) + " Or leave it empty: the user chooses it from the email.");
        }
        // No password given: a random one nobody knows (36 characters, within bcrypt's 72-byte limit)
        String hash = passwordEncoder.encode(password.isEmpty() ? UUID.randomUUID().toString() : password);
        AppUser user = new AppUser(email, hash, form.firstName().trim(), form.lastName().trim(), role(form.roleId()));
        user.setEnabled(form.enabled() == null || form.enabled());
        users.save(user);
        setType(user, form);
        requireActorStillManagesUsers(actorId);
        passwordLinks.send(user, true);
        log.info("USERS <{}> added <{}> as {} / {}", actorEmail, email, user.getType(), user.getRole().getName());
        return listUsers();
    }

    /** Emails the user a new "set your password" link; their older links stop working. */
    public void sendPasswordLink(long id, String actorEmail) {
        AppUser user = user(id);
        passwordLinks.send(user, false);
        log.info("USERS <{}> sent a password link to <{}>", actorEmail, user.getEmail());
    }

    public List<AdminUser> updateUser(long id, UserForm form, long actorId, String actorEmail) {
        AppUser user = user(id);
        String email = email(form);
        Role role = role(form.roleId());
        boolean enabled = form.enabled() == null || form.enabled();
        // Your own account: refused before anything changes
        if (id == actorId && !enabled) {
            throw conflict("You can't disable your own account.");
        }
        if (id == actorId && !role.allPermissionCodes().contains(Permission.USERS_MANAGE)) {
            throw conflict("You can't give yourself a role without access to the Users page ("
                    + Permission.USERS_MANAGE + "). Ask another admin to change your role.");
        }
        requireFreeEmail(email, id);
        user.setEmail(email);
        user.setFirstName(form.firstName().trim());
        user.setLastName(form.lastName().trim());
        user.setRole(role);
        user.setEnabled(enabled);
        String password = form.password() == null ? "" : form.password();
        if (!password.isEmpty()) {
            if (AdminBootstrap.passwordProblem(password) != null) {
                throw bad(AdminBootstrap.passwordProblem(password));
            }
            user.setPasswordHash(passwordEncoder.encode(password));
        }
        setType(user, form);
        requireActorStillManagesUsers(actorId);
        log.info("USERS <{}> edited <{}>: {} / {}, {}{}", actorEmail, email, user.getType(), user.getRole().getName(),
                enabled ? "enabled" : "disabled", password.isEmpty() ? "" : ", new password");
        return listUsers();
    }

    /** Deletes the account. A linked student or instructor record stays (with its bookings or classes). */
    public List<AdminUser> deleteUser(long id, long actorId, String actorEmail) {
        if (id == actorId) {
            throw conflict("You can't delete your own account.");
        }
        AppUser user = user(id);
        String email = user.getEmail();
        users.unlinkOpenedMonths(id);
        users.unlinkCheckedPayments(id);
        resetTokens.deleteByUserId(id);
        users.delete(user);
        users.flush();
        requireActorStillManagesUsers(actorId);
        log.info("USERS <{}> deleted <{}>", actorEmail, Masked.email(email));
        return listUsers();
    }

    /**
     * Staff: no links. Instructor: linked to the chosen instructor record, or a new one. Student: linked to
     * the student record with the user's email, made if there is none.
     */
    private void setType(AppUser user, UserForm form) {
        UserType type = form.type();
        user.setType(type);
        user.setStudent(null);
        user.setInstructor(null);
        users.flush(); // free the links first: each record can belong to only one user
        if (type == UserType.INSTRUCTOR) {
            Instructor instructor = form.instructorId() != null
                    ? instructors.findById(form.instructorId())
                            .orElseThrow(() -> bad("Pick an instructor from the list."))
                    : instructors.findByEmailIgnoreCase(user.getEmail())
                            .orElseGet(() -> newInstructor(user));
            users.findByInstructorId(instructor.getId())
                    .filter(other -> !Objects.equals(other.getId(), user.getId()))
                    .ifPresent(other -> {
                        throw conflict(instructor.getFullName() + " already belongs to the user " + other.getEmail() + ".");
                    });
            user.setInstructor(instructor);
        } else if (type == UserType.STUDENT) {
            Student student = students.findByEmailIgnoreCase(user.getEmail())
                    .orElseGet(() -> students.save(new Student(user.getFirstName(), user.getLastName(), user.getEmail())));
            users.findByStudentId(student.getId())
                    .filter(other -> !Objects.equals(other.getId(), user.getId()))
                    .ifPresent(other -> {
                        throw conflict("The student " + user.getEmail() + " already belongs to another user.");
                    });
            user.setStudent(student);
        }
    }

    private Instructor newInstructor(AppUser user) {
        Instructor instructor = new Instructor(user.getFirstName(), user.getLastName());
        instructor.setEmail(user.getEmail());
        return instructors.save(instructor);
    }

    private static String email(UserForm form) {
        return form.email().trim().toLowerCase(Locale.ROOT);
    }

    private void requireFreeEmail(String email, Long id) {
        users.findByEmailIgnoreCase(email)
                .filter(other -> !Objects.equals(other.getId(), id))
                .ifPresent(other -> {
                    throw conflict("There is already a user with the email " + email + ".");
                });
    }

    private AppUser user(long id) {
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No such user."));
    }

    static AdminUser toAdmin(AppUser u) {
        Instructor instructor = u.getInstructor();
        return new AdminUser(u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.getType(),
                u.getRole().getId(), u.getRole().getName(), u.isEnabled(),
                instructor == null ? null : instructor.getId(), instructor == null ? null : instructor.getFullName(),
                u.getStudent() == null ? null : u.getStudent().getId(), u.getCreatedAt(), u.getLastLoginAt());
    }

    // ------------------------------------------------------------------ roles

    @Transactional(readOnly = true)
    public List<AdminRole> listRoles() {
        return roles.findAllByOrderByIdAsc().stream().map(this::toAdmin).toList();
    }

    public List<AdminRole> addRole(RoleForm form, long actorId, String actorEmail) {
        String name = form.name().trim();
        requireFreeRoleName(name, null);
        Role role = roles.save(new Role(name, null));
        apply(role, form);
        requireActorStillManagesUsers(actorId);
        log.info("USERS <{}> added role {} with {}", actorEmail, name, role.allPermissionCodes());
        return listRoles();
    }

    public List<AdminRole> updateRole(long id, RoleForm form, long actorId, String actorEmail) {
        Role role = editableRole(id);
        String name = form.name().trim();
        requireFreeRoleName(name, id);
        role.setName(name);
        apply(role, form);
        requireActorStillManagesUsers(actorId);
        log.info("USERS <{}> edited role {}: {}", actorEmail, name, role.allPermissionCodes());
        return listRoles();
    }

    public List<AdminRole> deleteRole(long id, String actorEmail) {
        Role role = editableRole(id);
        long using = users.countByRoleId(id);
        if (using > 0) {
            throw conflict(role.getName() + " is still the role of " + (using == 1 ? "1 user" : using + " users")
                    + ". Give them another role first.");
        }
        List<String> children = roles.findByParentId(id).stream().map(Role::getName).toList();
        if (!children.isEmpty()) {
            throw conflict(String.join(", ", children) + " inherit" + (children.size() == 1 ? "s" : "")
                    + " from " + role.getName() + ". Change that first.");
        }
        roles.delete(role);
        roles.flush();
        log.info("USERS <{}> deleted role {}", actorEmail, role.getName());
        return listRoles();
    }

    private void apply(Role role, RoleForm form) {
        role.setDescription(form.description() == null || form.description().isBlank() ? null : form.description().trim());
        Role parent = form.parentId() == null ? null
                : roles.findById(form.parentId()).orElseThrow(() -> bad("Pick a role to inherit from the list."));
        if (parent != null && parent.lineage().stream().anyMatch(r -> Objects.equals(r.getId(), role.getId()))) {
            throw bad("A role can't inherit from itself, or from a role that inherits from it.");
        }
        role.setParent(parent);
        Set<String> codes = new HashSet<>(form.permissions() == null ? List.of() : form.permissions());
        List<Permission> chosen = permissions.findByCodeIn(codes);
        if (chosen.size() != codes.size()) {
            throw bad("Pick permissions from the list.");
        }
        role.getPermissions().clear();
        role.getPermissions().addAll(chosen);
        roles.flush();
    }

    private Role editableRole(long id) {
        Role role = role(id);
        if (role.isBuiltIn()) {
            throw conflict(role.getName() + " is a built-in role: it can't be changed or deleted. "
                    + "Create a new role instead.");
        }
        return role;
    }

    private Role role(long id) {
        return roles.findById(id).orElseThrow(() -> bad("Pick a role from the list."));
    }

    private void requireFreeRoleName(String name, Long id) {
        roles.findByNameIgnoreCase(name)
                .filter(other -> !Objects.equals(other.getId(), id))
                .ifPresent(other -> {
                    throw conflict("There is already a role called " + other.getName() + ".");
                });
    }

    private AdminRole toAdmin(Role r) {
        List<String> own = r.getPermissions().stream().map(Permission::getCode).sorted().toList();
        List<String> all = r.allPermissionCodes().stream().sorted().toList();
        Role parent = r.getParent();
        return new AdminRole(r.getId(), r.getName(), r.getDescription(), r.isBuiltIn(),
                parent == null ? null : parent.getId(), parent == null ? null : parent.getName(),
                own, all, users.countByRoleId(r.getId()));
    }

    // ------------------------------------------------------------------ options and safety

    @Transactional(readOnly = true)
    public UserOptions options() {
        Map<Long, Long> userOfInstructor = new HashMap<>();
        for (AppUser u : users.findAll()) {
            if (u.getInstructor() != null) {
                userOfInstructor.put(u.getInstructor().getId(), u.getId());
            }
        }
        List<UserOptions.InstructorOption> instructorOptions = new ArrayList<>();
        for (Instructor i : instructors.findAllByOrderByFirstNameAscLastNameAsc()) {
            instructorOptions.add(new UserOptions.InstructorOption(i.getId(), i.getFullName(), i.getEmail(),
                    i.isActive(), userOfInstructor.get(i.getId())));
        }
        return new UserOptions(passwordMailer.isOn(),
                permissions.findAllByOrderByCodeAsc().stream()
                        .map(p -> new UserOptions.PermissionOption(p.getCode(), p.getDescription()))
                        .toList(),
                instructorOptions);
    }

    /**
     * After a change: the admin who made it must still be able to sign in and manage users. Otherwise the
     * change is undone (the transaction rolls back) and refused. This also keeps at least one such admin.
     */
    private void requireActorStillManagesUsers(long actorId) {
        users.flush();
        AppUser me = users.findById(actorId).orElse(null);
        if (me == null || !me.isEnabled() || !me.getRole().allPermissionCodes().contains(Permission.USERS_MANAGE)) {
            throw conflict("That would take away your own access to the Users page, so it wasn't saved. "
                    + "Ask another admin to make this change.");
        }
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
