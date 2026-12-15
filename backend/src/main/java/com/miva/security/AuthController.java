package com.miva.security;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.miva.privacy.Masked;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Sign-in for the admin page:
 *   GET  /api/auth/session   who is signed in (user = null if nobody); also sets the XSRF-TOKEN cookie
 *   POST /api/auth/login     {email, password}: signs in and starts a session
 *   POST /api/auth/logout    signs out (handled by Spring Security, see SecurityConfig)
 *   POST /api/auth/password-link/check  {token}: who an emailed "set your password" link is for (410 = expired/used)
 *   POST /api/auth/password-link        {token, password}: sets the password with that link (204)
 * The two password-link calls need no sign-in or CSRF token: the link's token is the proof (PasswordLinks).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    /** Mirrored by SessionInfo in frontend/src/admin/adminTypes.ts */
    public record SessionInfo(UserInfo user) {
    }

    /**
     * @param role        the user's own role, e.g. "ADMIN"
     * @param roles       that role and every role it inherits, e.g. [ADMIN, INSTRUCTOR, STUDENT]
     * @param permissions every permission code granted through those roles
     */
    public record UserInfo(String email, String firstName, String lastName, String role,
                           List<String> roles, List<String> permissions) {
    }

    public record LinkRequest(@NotBlank @Size(max = 100) String token) {
    }

    public record SetPasswordRequest(@NotBlank @Size(max = 100) String token, @NotBlank @Size(max = 200) String password) {
    }

    public record LoginRequest(@NotBlank @Size(max = 200) String email, @NotBlank @Size(max = 200) String password) {
    }

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository contexts;
    private final StudioUsers users;
    private final PasswordLinks passwordLinks;
    private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();

    public AuthController(AuthenticationManager authenticationManager, SecurityContextRepository contexts,
                          StudioUsers users, PasswordLinks passwordLinks) {
        this.authenticationManager = authenticationManager;
        this.contexts = contexts;
        this.users = users;
        this.passwordLinks = passwordLinks;
    }

    @PostMapping("/password-link/check")
    public PasswordLinks.LinkInfo checkPasswordLink(@Valid @RequestBody LinkRequest body) {
        return passwordLinks.check(body.token());
    }

    @PostMapping("/password-link")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setPassword(@Valid @RequestBody SetPasswordRequest body) {
        passwordLinks.setPassword(body.token(), body.password());
    }

    @GetMapping("/session")
    public SessionInfo session(@AuthenticationPrincipal StudioUser user, CsrfToken csrf) {
        csrf.getToken(); // makes Spring Security write the XSRF-TOKEN cookie the admin page needs for POSTs
        return new SessionInfo(user == null ? null : toInfo(user));
    }

    @PostMapping("/login")
    public SessionInfo login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
                             HttpServletResponse response) {
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(body.email().trim(), body.password()));
        } catch (AuthenticationException e) {
            log.info("SIGN-IN FAILED for <{}>: {}", Masked.email(body.email()), e.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email or password.");
        }

        request.getSession();          // a session to put the sign-in in...
        request.changeSessionId();     // ...under a new id, so an id planted before sign-in is useless
        SecurityContext context = holder.createEmptyContext();
        context.setAuthentication(auth);
        holder.setContext(context);
        contexts.saveContext(context, request, response);

        StudioUser user = (StudioUser) auth.getPrincipal();
        users.recordSignIn(user.getUserId());
        log.info("SIGN-IN <{}> as {}", user.getUsername(), user.getRole());
        return new SessionInfo(toInfo(user));
    }

    private static UserInfo toInfo(StudioUser user) {
        List<String> permissions = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> !a.startsWith("ROLE_"))
                .sorted()
                .toList();
        return new UserInfo(user.getUsername(), user.getFirstName(), user.getLastName(), user.getRole(),
                user.getInheritedRoles(), permissions);
    }
}
