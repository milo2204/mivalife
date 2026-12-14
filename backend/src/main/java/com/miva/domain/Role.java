package com.miva.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A user role, e.g. ADMIN. Table: role. A role has its own permissions plus all of its parent's
 * (and the parent's parent's...): ADMIN inherits INSTRUCTOR, which inherits STUDENT.
 */
@Entity
@Table(name = "role")
public class Role {

    public static final String ADMIN = "ADMIN";
    public static final String INSTRUCTOR = "INSTRUCTOR";
    public static final String STUDENT = "STUDENT";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String name;

    @Column(length = 200)
    private String description;

    /** ADMIN, INSTRUCTOR, STUDENT: can't be renamed, changed or deleted on the admin page (V13) */
    @Column(name = "built_in", nullable = false)
    private boolean builtIn;

    /** The role whose permissions this one inherits (null = none) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_role_id")
    private Role parent;

    /** Permissions granted directly to this role, not counting inherited ones */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "role_permission",
            joinColumns = @JoinColumn(name = "role_id"),
            inverseJoinColumns = @JoinColumn(name = "permission_id"))
    private Set<Permission> permissions = new HashSet<>();

    protected Role() {
    }

    public Role(String name, Role parent) {
        this.name = name;
        this.parent = parent;
    }

    /** This role, then its parent, grandparent... Stops if the chain loops back on itself. */
    public List<Role> lineage() {
        List<Role> chain = new ArrayList<>();
        Set<Long> seen = new HashSet<>();   // ids, not objects: a parent may be a Hibernate proxy
        for (Role r = this; r != null && seen.add(r.getId()); r = r.getParent()) {
            chain.add(r);
        }
        return chain;
    }

    /** Permission codes of this role and every role it inherits from. */
    public Set<String> allPermissionCodes() {
        Set<String> codes = new LinkedHashSet<>();
        for (Role r : lineage()) {
            r.getPermissions().forEach(p -> codes.add(p.getCode()));
        }
        return codes;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public boolean isBuiltIn() { return builtIn; }
    public Role getParent() { return parent; }
    public Set<Permission> getPermissions() { return permissions; }

    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setParent(Role parent) { this.parent = parent; }
}
