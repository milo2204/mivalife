package com.miva.security;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.miva.domain.AppUser;
import com.miva.domain.AppUserRepository;
import com.miva.domain.Role;

/** Loads users (table users) for sign-in, with the permissions their role inherits. */
@Service
@Transactional(readOnly = true)
public class StudioUsers implements UserDetailsService {

    private final AppUserRepository users;

    public StudioUsers(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public StudioUser loadUserByUsername(String email) {
        AppUser user = users.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new UsernameNotFoundException("No user with that email"));
        return toStudioUser(user);
    }

    /**
     * The user as they are now (role, permissions, enabled), for a session that signed in earlier;
     * empty when the account was deleted. See SessionUserRefresh.
     */
    public Optional<StudioUser> reload(long userId) {
        return users.findById(userId).map(StudioUsers::toStudioUser);
    }

    @Transactional
    public void recordSignIn(long userId) {
        users.findById(userId).ifPresent(u -> u.setLastLoginAt(Instant.now()));
    }

    static StudioUser toStudioUser(AppUser user) {
        Role role = user.getRole();
        List<String> roleNames = role.lineage().stream().map(Role::getName).toList();
        List<GrantedAuthority> authorities = new ArrayList<>();
        roleNames.forEach(name -> authorities.add(new SimpleGrantedAuthority("ROLE_" + name)));
        role.allPermissionCodes().forEach(code -> authorities.add(new SimpleGrantedAuthority(code)));
        return new StudioUser(user.getId(), user.getEmail(), user.getPasswordHash(), user.isEnabled(),
                user.getFirstName(), user.getLastName(), role.getName(), roleNames, authorities);
    }
}
