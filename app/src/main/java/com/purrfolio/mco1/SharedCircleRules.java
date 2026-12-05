package com.purrfolio.mco1;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Plain-Java rules that connect a pet's local 3.1 Care Circle invites ({@link Caregiver}, saved on this
 * phone) with its real 11.1 Firestore circle ({@link CareAccess.Circle}). No Android or Firebase types,
 * so SharedCircleRulesTest runs on the JVM.
 */
public final class SharedCircleRules {
    private SharedCircleRules() { }

    /** Pets shared with uid by someone else. Pets this uid owns are skipped; those already show up as
        local pets on this phone, so listing them again under "Shared with me" would be confusing. */
    public static List<SharedPet> sharedWithMe(List<SharedPet> pets, String uid) {
        List<SharedPet> out = new ArrayList<>();
        if (pets == null || uid == null || uid.trim().isEmpty()) return out;
        for (SharedPet p : pets) if (p != null && !uid.equals(p.ownerId)) out.add(p);
        return out;
    }

    /** A pending invite can only ever be checked against a Purrfolio account when it was typed as an email. */
    public static boolean canCheckAccount(Caregiver invite) {
        return invite != null && invite.isPending() && CareAccess.looksLikeEmail(invite.contact);
    }

    /** True once the invite's account is actually a member of the pet's real circle. */
    public static boolean isNowAccepted(Caregiver invite, String accountUid, CareAccess.Circle circle) {
        return canCheckAccount(invite) && accountUid != null && circle != null && circle.member(accountUid) != null;
    }

    /**
     * True when the owner could grant this pending invite real access: it has a Purrfolio account,
     * it isn't a member yet, the pet is actually shared, and the viewer is its owner (only the owner
     * may add caregivers).
     */
    public static boolean canOfferGrantAccess(Caregiver invite, String accountUid, CareAccess.Circle circle, boolean viewerIsOwner) {
        return viewerIsOwner && circle != null && canCheckAccount(invite)
                && accountUid != null && circle.member(accountUid) == null;
    }

    /**
     * Replaces every pending invite whose account is now a circle member with an Accepted copy.
     * Everything else (including invites with no matching account yet) is returned unchanged.
     */
    public static List<Caregiver> reconcile(List<Caregiver> invites, Map<String, String> emailToUid, CareAccess.Circle circle) {
        List<Caregiver> out = new ArrayList<>();
        if (invites == null) return out;
        for (Caregiver invite : invites) {
            String uid = invite == null ? null : emailToUid.get(key(invite.contact));
            if (isNowAccepted(invite, uid, circle)) {
                out.add(new Caregiver(invite.id, invite.petId, invite.contact, invite.role,
                        CaregiverRules.STATUS_ACCEPTED, invite.createdAt));
            } else {
                out.add(invite);
            }
        }
        return out;
    }

    /** Case- and space-insensitive lookup key for an email, matching CaregiverRules' duplicate check. */
    static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
