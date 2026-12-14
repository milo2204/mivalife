package com.miva.security;

import java.io.IOException;
import java.util.Optional;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * The session remembers who signed in, but their role, permissions and whether they may sign in at all
 * can change on the Users page meanwhile. On each request from a signed-in browser this reloads the user:
 * a new role or permission applies at once, and a deleted or disabled account is signed out (its next
 * admin call answers 401). Only signed-in requests pay for it: the public website has no session.
 *
 * Not a Spring bean on purpose (that would also register it as a plain servlet filter): SecurityConfig
 * adds it to the security chain, right after the session's sign-in is loaded.
 */
public class SessionUserRefresh extends OncePerRequestFilter {

    private final StudioUsers users;
    private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();

    public SessionUserRefresh(StudioUsers users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = holder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof StudioUser signedIn) {
            Optional<StudioUser> now = users.reload(signedIn.getUserId()).filter(StudioUser::isEnabled);
            if (now.isPresent()) {
                StudioUser user = now.get();
                SecurityContext context = holder.createEmptyContext();
                context.setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
                holder.setContext(context);
            } else {
                holder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
            }
        }
        chain.doFilter(request, response);
    }
}
