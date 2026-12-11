package com.miva.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

/**
 * The signed-in user as Spring Security sees it. Authorities hold both the role names
 * ("ROLE_ADMIN", "ROLE_INSTRUCTOR", "ROLE_STUDENT" for an admin, because roles inherit) and every
 * permission code the role chain grants ("classes.manage", ...). The API checks permission codes.
 */
public class StudioUser extends User {

    private final long userId;
    private final String firstName;
    private final String lastName;
    private final String role;
    private final List<String> inheritedRoles;

    public StudioUser(long userId, String email, String passwordHash, boolean enabled, String firstName,
                      String lastName, String role, List<String> inheritedRoles,
                      Collection<? extends GrantedAuthority> authorities) {
        super(email, passwordHash, enabled, true, true, true, authorities);
        this.userId = userId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
        this.inheritedRoles = List.copyOf(inheritedRoles);
    }

    public long getUserId() { return userId; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    /** The user's own role, e.g. "ADMIN" */
    public String getRole() { return role; }
    /** The role and every role it inherits from, e.g. [ADMIN, INSTRUCTOR, STUDENT] */
    public List<String> getInheritedRoles() { return inheritedRoles; }
}
