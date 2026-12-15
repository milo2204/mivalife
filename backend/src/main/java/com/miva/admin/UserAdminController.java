package com.miva.admin;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.miva.security.StudioUser;

import jakarta.validation.Valid;

/**
 * The admin page's Users page (/admin.html#users). Every call needs users.manage (ADMIN).
 *
 *   GET    /api/admin/users          every user with their type and role
 *   POST   /api/admin/users          add a user
 *   PUT    /api/admin/users/{id}     edit a user (empty password = keep it)
 *   DELETE /api/admin/users/{id}     delete a user (their student / instructor record stays)
 *   POST   /api/admin/users/{id}/password-link   email a new "set your password" link (15 minutes)
 *   GET    /api/admin/roles          every role with its own and inherited permissions
 *   POST   /api/admin/roles          add a role
 *   PUT    /api/admin/roles/{id}     edit a role you added (built-in roles can't change)
 *   DELETE /api/admin/roles/{id}     delete a role nobody has
 *   GET    /api/admin/user-options   permissions and instructors the forms pick from
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAuthority('users.manage')")
public class UserAdminController {

    private final UserAdmin admin;

    public UserAdminController(UserAdmin admin) {
        this.admin = admin;
    }

    @GetMapping("/users")
    public List<AdminUser> users() {
        return admin.listUsers();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public List<AdminUser> addUser(@Valid @RequestBody UserForm form, @AuthenticationPrincipal StudioUser me) {
        return admin.addUser(form, me.getUserId(), me.getUsername());
    }

    @PutMapping("/users/{id}")
    public List<AdminUser> updateUser(@PathVariable long id, @Valid @RequestBody UserForm form,
                                      @AuthenticationPrincipal StudioUser me) {
        return admin.updateUser(id, form, me.getUserId(), me.getUsername());
    }

    @DeleteMapping("/users/{id}")
    public List<AdminUser> deleteUser(@PathVariable long id, @AuthenticationPrincipal StudioUser me) {
        return admin.deleteUser(id, me.getUserId(), me.getUsername());
    }

    @PostMapping("/users/{id}/password-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sendPasswordLink(@PathVariable long id, @AuthenticationPrincipal StudioUser me) {
        admin.sendPasswordLink(id, me.getUsername());
    }

    @GetMapping("/roles")
    public List<AdminRole> roles() {
        return admin.listRoles();
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    public List<AdminRole> addRole(@Valid @RequestBody RoleForm form, @AuthenticationPrincipal StudioUser me) {
        return admin.addRole(form, me.getUserId(), me.getUsername());
    }

    @PutMapping("/roles/{id}")
    public List<AdminRole> updateRole(@PathVariable long id, @Valid @RequestBody RoleForm form,
                                      @AuthenticationPrincipal StudioUser me) {
        return admin.updateRole(id, form, me.getUserId(), me.getUsername());
    }

    @DeleteMapping("/roles/{id}")
    public List<AdminRole> deleteRole(@PathVariable long id, @AuthenticationPrincipal StudioUser me) {
        return admin.deleteRole(id, me.getUsername());
    }

    @GetMapping("/user-options")
    public UserOptions options() {
        return admin.options();
    }
}
