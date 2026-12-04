package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class CareAccessTest {
    private static Map<String, Object> entry(boolean view, boolean logs, boolean reminders, boolean documents) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", "Mom"); m.put("role", "Family");
        m.put("view", view); m.put("logs", logs); m.put("reminders", reminders); m.put("documents", documents);
        return m;
    }

    @Test public void ownerHasEveryPermission() {
        CareAccess.Circle c = CareAccess.parse("owner", Collections.singletonList("owner"), null, "Pao");
        for (String p : CareAccess.PERMISSIONS) assertTrue(c.can("owner", p));
        assertEquals("Full access", c.member("owner").summary());
    }

    @Test public void caregiverOnlyHasWhatTheOwnerGranted() {
        Map<String, Object> access = new HashMap<>();
        access.put("mom", entry(true, true, false, false));
        CareAccess.Circle c = CareAccess.parse("owner", Arrays.asList("owner", "mom"), access, "Pao");
        assertTrue(c.can("mom", CareAccess.VIEW));
        assertTrue(c.can("mom", CareAccess.LOGS));
        assertFalse(c.can("mom", CareAccess.REMINDERS));
        assertFalse(c.can("mom", CareAccess.DOCUMENTS));
        assertEquals("2 of 4 permissions", c.member("mom").summary());
    }

    @Test public void strangersAndSignedOutUsersGetNothing() {
        Map<String, Object> access = new HashMap<>();
        access.put("mom", entry(true, true, true, true));
        CareAccess.Circle c = CareAccess.parse("owner", Arrays.asList("owner", "mom"), access, "Pao");
        assertFalse(c.can("stranger", CareAccess.VIEW));
        assertFalse(c.can(null, CareAccess.VIEW));
        assertFalse(c.can("", CareAccess.VIEW));
    }

    @Test public void accessEntryWithoutMembershipIsIgnored() {
        // removed from members but the access entry was left behind: no access
        Map<String, Object> access = new HashMap<>();
        access.put("ex", entry(true, true, true, true));
        CareAccess.Circle c = CareAccess.parse("owner", Collections.singletonList("owner"), access, "Pao");
        assertNull(c.member("ex"));
        assertFalse(c.can("ex", CareAccess.VIEW));
    }

    @Test public void memberWithoutAccessEntryHasNoPermissions() {
        CareAccess.Circle c = CareAccess.parse("owner", Arrays.asList("owner", "new"), new HashMap<>(), "Pao");
        assertEquals("0 of 4 permissions", c.member("new").summary());
        assertFalse(c.can("new", CareAccess.VIEW));
    }

    @Test public void nonBooleanValuesAreNotTreatedAsGranted() {
        Map<String, Object> bad = new HashMap<>();
        bad.put("view", "true"); bad.put("logs", 1); bad.put("role", "Admin");
        Map<String, Object> access = new HashMap<>();
        access.put("x", bad);
        CareAccess.Circle c = CareAccess.parse("owner", Arrays.asList("owner", "x"), access, null);
        assertFalse(c.can("x", CareAccess.VIEW));
        assertFalse(c.can("x", CareAccess.LOGS));
        assertEquals("Family", c.member("x").role);
        assertEquals("Owner", c.member("owner").name);
    }

    @Test public void newEntryDefaultsDependOnRole() {
        Map<String, Object> family = CareAccess.newEntry(" Mom ", "Family");
        assertEquals("Mom", family.get("name"));
        assertEquals(true, family.get("view"));
        assertEquals(true, family.get("logs"));
        assertEquals(false, family.get("reminders"));
        assertEquals(false, family.get("documents"));
        Map<String, Object> sitter = CareAccess.newEntry("Ate", "Sitter");
        assertEquals(false, sitter.get("view"));
        assertEquals(true, sitter.get("logs"));
        assertEquals("Family", CareAccess.newEntry("X", "Admin").get("role"));
    }

    @Test public void looksLikeEmail() {
        assertTrue(CareAccess.looksLikeEmail("mom@example.com"));
        assertTrue(CareAccess.looksLikeEmail("  a.b@c.co "));
        assertFalse(CareAccess.looksLikeEmail("mom"));
        assertFalse(CareAccess.looksLikeEmail("mom@"));
        assertFalse(CareAccess.looksLikeEmail("@x.com"));
        assertFalse(CareAccess.looksLikeEmail("a@b"));
        assertFalse(CareAccess.looksLikeEmail("a@@b.com"));
        assertFalse(CareAccess.looksLikeEmail(null));
    }
}
