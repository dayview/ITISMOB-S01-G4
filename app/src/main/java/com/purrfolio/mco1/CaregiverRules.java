package com.purrfolio.mco1;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Plain Java rules for inviting a caregiver to a pet's Care Circle (3.1).
 * No Android types, so the rules can be checked on the JVM (see CaregiverRulesTest).
 */
public final class CaregiverRules {
    private CaregiverRules() {}

    public static final List<String> ROLES =
            Collections.unmodifiableList(Arrays.asList("Family", "Sitter", "Vet"));
    public static final String DEFAULT_ROLE = "Family";

    /** An invite is only a saved note plus a text the owner shares. Nobody accepts it inside the app yet. */
    public static final String STATUS_PENDING = "Pending";
    public static final String STATUS_ACCEPTED = "Accepted";

    public static final int CONTACT_MAX = 60;

    /** A known role, or "Family" for anything else (including null). */
    public static String roleOrDefault(String role) {
        if (role != null) {
            String trimmed = role.trim();
            for (String known : ROLES) if (known.equalsIgnoreCase(trimmed)) return known;
        }
        return DEFAULT_ROLE;
    }

    /** Pending or Accepted. Anything else is treated as Pending, the safer of the two. */
    public static String statusOrDefault(String status) {
        return STATUS_ACCEPTED.equalsIgnoreCase(status == null ? "" : status.trim()) ? STATUS_ACCEPTED : STATUS_PENDING;
    }

    /** The role of the person who owns the pet. Not one of {@link #ROLES}: nobody is invited as Owner. */
    public static final String ROLE_OWNER = "Owner";

    /**
     * The role the person holding the phone views a pet's Care Circle as. Nothing saved (null or blank)
     * means Owner, which is how the app has always worked. A saved role that is not recognised becomes
     * "Family", the least powerful one, and never Owner.
     */
    public static String viewerRoleOrDefault(String saved) {
        if (saved == null || saved.trim().isEmpty()) return ROLE_OWNER;
        String trimmed = saved.trim();
        if (ROLE_OWNER.equalsIgnoreCase(trimmed)) return ROLE_OWNER;
        for (String known : ROLES) if (known.equalsIgnoreCase(trimmed)) return known;
        return DEFAULT_ROLE;
    }

    /**
     * Whether someone viewing as this role may invite or cancel invites. Only the pet's owner may.
     * It fails closed: a null, blank or unknown role cannot manage, so the controls stay hidden unless
     * the role is known to be Owner.
     */
    public static boolean canManage(String viewerRole) {
        return viewerRole != null && ROLE_OWNER.equalsIgnoreCase(viewerRole.trim());
    }

    /**
     * The text the owner can share through the system share sheet. The app never sends it itself,
     * and the wording does not claim the person was invited in the app, because they cannot accept there yet.
     * A blank pet name becomes "my pet".
     */
    public static String inviteMessage(String petName, String role) {
        String pet = petName == null || petName.trim().isEmpty() ? "my pet" : petName.trim();
        return "I'd like you to help care for " + pet + " on Purrfolio (role: " + roleOrDefault(role)
                + "). Let me know if you can help!";
    }

    /** A message to show under the field, or null when the name or email is fine. */
    public static String contactError(String contact) {
        String value = contact == null ? "" : contact.trim();
        if (value.isEmpty()) return "Enter a name or an email.";
        if (value.length() > CONTACT_MAX) return "Use " + CONTACT_MAX + " characters or fewer.";
        if (value.indexOf('@') >= 0 && !looksLikeEmail(value)) return "That email does not look right.";
        return null;
    }

    /** Not a full email check. Anything with an @ must have text, then an @, then a domain with a dot inside it. */
    static boolean looksLikeEmail(String value) {
        if (value.contains(" ")) return false;
        int at = value.indexOf('@');
        if (at <= 0 || at != value.lastIndexOf('@')) return false;
        String domain = value.substring(at + 1);
        int dot = domain.lastIndexOf('.');
        return dot > 0 && dot < domain.length() - 1;
    }

    /** True when this pet's circle already has that name or email. Capital letters and spaces around it do not matter. */
    public static boolean isDuplicate(List<Caregiver> existing, String petId, String contact) {
        if (existing == null || petId == null || contact == null) return false;
        String wanted = contact.trim().toLowerCase(Locale.ROOT);
        for (Caregiver caregiver : existing) {
            if (caregiver != null && caregiver.petId.equals(petId)
                    && caregiver.contact.toLowerCase(Locale.ROOT).equals(wanted)) return true;
        }
        return false;
    }

    /** The one check to run before saving an invite: the field first, then duplicates. Null means it can be saved. */
    public static String inviteError(List<Caregiver> existing, String petId, String contact) {
        String problem = contactError(contact);
        if (problem != null) return problem;
        if (isDuplicate(existing, petId, contact)) return "That person is already in this Care Circle.";
        return null;
    }
}
