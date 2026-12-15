package com.miva.privacy;

/**
 * The privacy policy people accept on the registration and contact forms (frontend/privacy.html).
 * VERSION is saved with each acceptance (student.privacy_version, inquiry.privacy_version), so the
 * studio can tell which text someone agreed to. When the policy's text changes in a way that matters,
 * change VERSION here and the "Last updated" date in frontend/src/privacy/PrivacyPage.tsx together.
 */
public final class PrivacyPolicy {

    private PrivacyPolicy() {
    }

    /** The date the current policy took effect. */
    public static final String VERSION = "2026-12-14";
}
