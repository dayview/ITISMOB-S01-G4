package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Run in Android Studio: right-click this file → Run 'CaregiverRulesTest'. */
public class CaregiverRulesTest {
    private static Caregiver person(String petId, String contact) {
        return new Caregiver("id-" + contact, petId, contact, "Family", "Pending", 1);
    }

    @Test public void aNameIsFine() {
        assertNull(CaregiverRules.contactError("Mom"));
    }

    @Test public void anEmailIsFine() {
        assertNull(CaregiverRules.contactError("sitter@example.com"));
    }

    @Test public void emptyOrBlankIsRejected() {
        assertNotNull(CaregiverRules.contactError(""));
        assertNotNull(CaregiverRules.contactError("   "));
        assertNotNull(CaregiverRules.contactError(null));
    }

    @Test public void tooLongIsRejectedButTheLimitItselfIsFine() {
        StringBuilder atLimit = new StringBuilder();
        for (int i = 0; i < CaregiverRules.CONTACT_MAX; i++) atLimit.append('a');
        assertNull(CaregiverRules.contactError(atLimit.toString()));
        assertNotNull(CaregiverRules.contactError(atLimit + "a"));
    }

    @Test public void anythingWithAnAtMustLookLikeAnEmail() {
        assertNotNull(CaregiverRules.contactError("sitter@"));
        assertNotNull(CaregiverRules.contactError("@example.com"));
        assertNotNull(CaregiverRules.contactError("a@b"));
        assertNotNull(CaregiverRules.contactError("a@b."));
        assertNotNull(CaregiverRules.contactError("a@@b.com"));
        assertNotNull(CaregiverRules.contactError("a b@example.com"));
    }

    @Test public void spacesAroundAreIgnored() {
        assertNull(CaregiverRules.contactError("  sitter@example.com  "));
    }

    @Test public void knownRolesAreKeptAndOthersBecomeFamily() {
        assertEquals("Sitter", CaregiverRules.roleOrDefault("sitter"));
        assertEquals("Vet", CaregiverRules.roleOrDefault(" Vet "));
        assertEquals("Family", CaregiverRules.roleOrDefault("Owner"));
        assertEquals("Family", CaregiverRules.roleOrDefault(null));
    }

    @Test public void onlyAcceptedStaysAcceptedAndEverythingElseIsPending() {
        assertEquals("Accepted", CaregiverRules.statusOrDefault("accepted"));
        assertEquals("Pending", CaregiverRules.statusOrDefault("Pending"));
        assertEquals("Pending", CaregiverRules.statusOrDefault("Declined"));
        assertEquals("Pending", CaregiverRules.statusOrDefault(null));
    }

    @Test public void onlyTheOwnerCanInviteAndCancel() {
        assertTrue(CaregiverRules.canManage("Owner"));
        assertTrue(CaregiverRules.canManage("owner"));
        assertTrue(CaregiverRules.canManage(" Owner "));
        for (String role : CaregiverRules.ROLES) assertFalse(role + " must not manage", CaregiverRules.canManage(role));
    }

    @Test public void aMissingOrUnknownRoleCannotManage() {
        // Fails closed: when the role is not known to be Owner, the controls stay hidden.
        assertFalse(CaregiverRules.canManage(null));
        assertFalse(CaregiverRules.canManage(""));
        assertFalse(CaregiverRules.canManage("Admin"));
    }

    @Test public void noSavedViewerRoleMeansOwnerAndAnUnknownOneNeverDoes() {
        assertEquals("Owner", CaregiverRules.viewerRoleOrDefault(null));
        assertEquals("Owner", CaregiverRules.viewerRoleOrDefault("   "));
        assertEquals("Owner", CaregiverRules.viewerRoleOrDefault("owner"));
        assertEquals("Sitter", CaregiverRules.viewerRoleOrDefault(" sitter "));
        assertEquals("Vet", CaregiverRules.viewerRoleOrDefault("VET"));
        // Not recognised: the least powerful role, never Owner.
        assertEquals("Family", CaregiverRules.viewerRoleOrDefault("Admin"));
    }

    @Test public void inviteMessageNamesThePetAndTheRole() {
        assertEquals("I'd like you to help care for Mochi on Purrfolio (role: Sitter). Let me know if you can help!",
                CaregiverRules.inviteMessage("  Mochi ", "Sitter"));
    }

    @Test public void inviteMessageUsesMyPetForABlankNameAndFamilyForAnUnknownRole() {
        assertEquals("I'd like you to help care for my pet on Purrfolio (role: Family). Let me know if you can help!",
                CaregiverRules.inviteMessage("", "Owner"));
        assertTrue(CaregiverRules.inviteMessage(null, null).contains("my pet"));
    }

    @Test public void duplicateIgnoresCaseAndSpaces() {
        List<Caregiver> existing = Arrays.asList(person("pet-1", "Sitter@Example.com"));
        assertTrue(CaregiverRules.isDuplicate(existing, "pet-1", "  sitter@example.com "));
    }

    @Test public void theSamePersonCanBeInTwoPetsCircles() {
        List<Caregiver> existing = Arrays.asList(person("pet-1", "Mom"));
        assertFalse(CaregiverRules.isDuplicate(existing, "pet-2", "Mom"));
    }

    @Test public void duplicateWithNothingToCompareIsFalse() {
        assertFalse(CaregiverRules.isDuplicate(null, "pet-1", "Mom"));
        assertFalse(CaregiverRules.isDuplicate(Collections.<Caregiver>emptyList(), "pet-1", "Mom"));
        assertFalse(CaregiverRules.isDuplicate(Arrays.asList(person("pet-1", "Mom")), null, "Mom"));
    }

    @Test public void inviteErrorChecksTheFieldBeforeDuplicates() {
        List<Caregiver> existing = Arrays.asList(person("pet-1", "Mom"));
        assertEquals(CaregiverRules.contactError(""), CaregiverRules.inviteError(existing, "pet-1", ""));
        assertNotNull(CaregiverRules.inviteError(existing, "pet-1", "mom"));
        assertNull(CaregiverRules.inviteError(existing, "pet-1", "Dad"));
    }
}
