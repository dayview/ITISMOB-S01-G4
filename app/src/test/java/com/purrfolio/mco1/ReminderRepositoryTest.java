package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;

import java.util.Collections;
import java.util.Map;

import org.junit.Test;

/**
 * Checks the pets/{petId} shape ReminderRepository creates for a never-shared pet before its
 * first reminder is saved. This must match firestore.rules' "allow create" for pets/{petId}
 * (exactly name, ownerId, ownerName, members, access) or the write is rejected.
 * Run in Android Studio: right-click this file → Run 'ReminderRepositoryTest'.
 */
public class ReminderRepositoryTest {
    @Test public void matchesCareCircleShareShape() {
        Map<String, Object> data = ReminderRepository.newPetDoc("Mochi", "uid-1", "Pao Sitter");
        assertEquals(5, data.size());
        assertEquals("Mochi", data.get("name"));
        assertEquals("uid-1", data.get("ownerId"));
        assertEquals("Pao Sitter", data.get("ownerName"));
        assertEquals(Collections.singletonList("uid-1"), data.get("members"));
        assertEquals(Collections.emptyMap(), data.get("access"));
    }

    @Test public void blankPetNameFallsBackToPet() {
        Map<String, Object> data = ReminderRepository.newPetDoc("   ", "uid-2", "Owner");
        assertEquals("Pet", data.get("name"));
    }

    @Test public void nullPetNameFallsBackToPet() {
        Map<String, Object> data = ReminderRepository.newPetDoc(null, "uid-2", "Owner");
        assertEquals("Pet", data.get("name"));
    }

    @Test public void petNameIsTrimmed() {
        Map<String, Object> data = ReminderRepository.newPetDoc("  Miso  ", "uid-3", "Owner");
        assertEquals("Miso", data.get("name"));
    }
}
