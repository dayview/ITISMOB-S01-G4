package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/** Run in Android Studio: right-click this file → Run 'SharedCircleRulesTest'. */
public class SharedCircleRulesTest {
    private static Caregiver pendingEmail(String petId, String email) {
        return new Caregiver("id-" + email, petId, email, "Family", "Pending", 1);
    }

    private static Caregiver pendingName(String petId, String name) {
        return new Caregiver("id-" + name, petId, name, "Family", "Pending", 1);
    }

    private static Caregiver accepted(String petId, String email) {
        return new Caregiver("id-" + email, petId, email, "Family", "Accepted", 1);
    }

    private static CareAccess.Circle circleOf(String ownerUid, String memberUid) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("name", "Caregiver");
        entry.put("role", "Family");
        entry.put("view", true);
        return CareAccess.parse(ownerUid, Collections.singletonList(memberUid),
                Collections.singletonMap(memberUid, entry), "Owner");
    }

    // ---- sharedWithMe ----

    @Test public void keepsOnlyPetsOwnedBySomeoneElse() {
        SharedPet mine = new SharedPet("p1", "Mochi", "uid-me", "Me");
        SharedPet theirs = new SharedPet("p2", "Bailey", "uid-them", "Them");
        List<SharedPet> result = SharedCircleRules.sharedWithMe(Arrays.asList(mine, theirs), "uid-me");
        assertEquals(1, result.size());
        assertEquals("p2", result.get(0).id);
    }

    @Test public void blankOrNullUidKeepsNothing() {
        SharedPet p = new SharedPet("p1", "Mochi", "uid-them", "Them");
        assertTrue(SharedCircleRules.sharedWithMe(Arrays.asList(p), null).isEmpty());
        assertTrue(SharedCircleRules.sharedWithMe(Arrays.asList(p), "").isEmpty());
        assertTrue(SharedCircleRules.sharedWithMe(null, "uid-me").isEmpty());
    }

    // ---- canCheckAccount ----

    @Test public void onlyAPendingEmailCanBeChecked() {
        assertTrue(SharedCircleRules.canCheckAccount(pendingEmail("p1", "mom@example.com")));
        assertFalse(SharedCircleRules.canCheckAccount(pendingName("p1", "Mom")));
        assertFalse(SharedCircleRules.canCheckAccount(accepted("p1", "mom@example.com")));
        assertFalse(SharedCircleRules.canCheckAccount(null));
    }

    // ---- isNowAccepted ----

    @Test public void acceptedOnceTheAccountIsAMember() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        assertTrue(SharedCircleRules.isNowAccepted(pendingEmail("p1", "mom@example.com"), "uid-mom", circle));
    }

    @Test public void notAcceptedWithoutAMatchingMember() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        assertFalse(SharedCircleRules.isNowAccepted(pendingEmail("p1", "mom@example.com"), "uid-someone-else", circle));
        assertFalse(SharedCircleRules.isNowAccepted(pendingEmail("p1", "mom@example.com"), null, circle));
        assertFalse(SharedCircleRules.isNowAccepted(pendingEmail("p1", "mom@example.com"), "uid-mom", null));
        assertFalse(SharedCircleRules.isNowAccepted(pendingName("p1", "Mom"), "uid-mom", circle));
    }

    // ---- canOfferGrantAccess ----

    @Test public void grantAccessOnlyForTheOwnerWithAnUnlistedAccount() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        assertTrue(SharedCircleRules.canOfferGrantAccess(pendingEmail("p1", "dad@example.com"), "uid-dad", circle, true));
    }

    @Test public void noGrantAccessForACaregiverViewer() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        assertFalse(SharedCircleRules.canOfferGrantAccess(pendingEmail("p1", "dad@example.com"), "uid-dad", circle, false));
    }

    @Test public void noGrantAccessBeforeThePetIsShared() {
        assertFalse(SharedCircleRules.canOfferGrantAccess(pendingEmail("p1", "dad@example.com"), "uid-dad", null, true));
    }

    @Test public void noGrantAccessWithoutAnAccount() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        assertFalse(SharedCircleRules.canOfferGrantAccess(pendingEmail("p1", "ghost@example.com"), null, circle, true));
    }

    @Test public void noGrantAccessOnceAlreadyAMember() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        assertFalse(SharedCircleRules.canOfferGrantAccess(pendingEmail("p1", "mom@example.com"), "uid-mom", circle, true));
    }

    // ---- reconcile ----

    @Test public void matchedInvitesBecomeAcceptedAndKeepTheirFields() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        Caregiver invite = pendingEmail("p1", "  Mom@Example.com ");
        Map<String, String> emailToUid = Collections.singletonMap("mom@example.com", "uid-mom");
        List<Caregiver> result = SharedCircleRules.reconcile(Arrays.asList(invite), emailToUid, circle);
        assertEquals(1, result.size());
        Caregiver updated = result.get(0);
        assertEquals(invite.id, updated.id);
        assertEquals(invite.petId, updated.petId);
        assertEquals(invite.role, updated.role);
        assertEquals(CaregiverRules.STATUS_ACCEPTED, updated.status);
    }

    @Test public void unmatchedInvitesAreUnchanged() {
        CareAccess.Circle circle = circleOf("uid-owner", "uid-mom");
        Caregiver namedInvite = pendingName("p1", "Grandma");
        Caregiver unknownEmail = pendingEmail("p1", "ghost@example.com");
        List<Caregiver> result = SharedCircleRules.reconcile(Arrays.asList(namedInvite, unknownEmail),
                Collections.emptyMap(), circle);
        assertEquals("Pending", result.get(0).status);
        assertEquals("Pending", result.get(1).status);
    }

    @Test public void nullInviteListIsEmptyNotACrash() {
        assertTrue(SharedCircleRules.reconcile(null, Collections.emptyMap(), null).isEmpty());
    }
}
