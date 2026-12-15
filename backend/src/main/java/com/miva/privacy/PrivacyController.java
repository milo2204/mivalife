package com.miva.privacy;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.miva.security.StudioUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The admin page's Privacy page (/admin.html#privacy). Every call needs privacy.manage (ADMIN).
 *
 *   POST /api/admin/privacy/lookup   {"email": ...}  everything stored about that person (PersonData)
 *   POST /api/admin/privacy/erase    {"email": ...}  forget them (Erased says what was done)
 *
 * POST with the email in the body, not in the address, so it never ends up in a web server's access log.
 */
@RestController
@RequestMapping("/api/admin/privacy")
@PreAuthorize("hasAuthority('privacy.manage')")
public class PrivacyController {

    private final PrivacyRequests requests;

    public PrivacyController(PrivacyRequests requests) {
        this.requests = requests;
    }

    public record PersonRequest(@NotBlank @Size(max = 200) String email) {
    }

    @PostMapping("/lookup")
    public PersonData lookup(@Valid @RequestBody PersonRequest body) {
        return requests.lookup(body.email());
    }

    @PostMapping("/erase")
    public Erased erase(@Valid @RequestBody PersonRequest body, @AuthenticationPrincipal StudioUser me) {
        return requests.erase(body.email(), me.getUserId(), me.getUsername());
    }
}
