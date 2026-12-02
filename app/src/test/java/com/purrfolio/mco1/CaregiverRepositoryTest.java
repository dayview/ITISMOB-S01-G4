package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.List;

/** Run in Android Studio: right-click this file → Run 'CaregiverRepositoryTest'. */
public class CaregiverRepositoryTest {
    /** Stands in for SharedPreferences: the "saved" text is just a variable. */
    private static final class MemoryStorage implements CaregiverRepository.Storage {
        String text;
        @Override public String read() { return text; }
        @Override public void write(String value) { text = value; }
    }

    private MemoryStorage storage;
    private CaregiverRepository repository;

    @Before public void setUp() {
        storage = new MemoryStorage();
        repository = new CaregiverRepository(storage);
    }

    private static Caregiver person(String id, String petId, long createdAt) {
        return new Caregiver(id, petId, "Name " + id, "Sitter", "Pending", createdAt);
    }

    @Test public void emptyAtFirst() {
        assertTrue(repository.list().isEmpty());
    }

    @Test public void addedPersonComesBackWithTheirFields() {
        repository.add(new Caregiver("a", "pet-1", "mom@example.com", "Vet", "Accepted", 100));
        Caregiver saved = repository.list().get(0);
        assertEquals("a", saved.id);
        assertEquals("pet-1", saved.petId);
        assertEquals("mom@example.com", saved.contact);
        assertEquals("Vet", saved.role);
        assertEquals("Accepted", saved.status);
        assertEquals(100, saved.createdAt);
        assertFalse(saved.isPending());
    }

    @Test public void survivesALaterLaunch() {
        repository.add(person("a", "pet-1", 1));
        assertEquals(1, new CaregiverRepository(storage).list().size());
    }

    @Test public void oldestInviteComesFirst() {
        repository.add(person("late", "pet-1", 300));
        repository.add(person("early", "pet-1", 100));
        repository.add(person("middle", "pet-1", 200));
        List<Caregiver> all = repository.list();
        assertEquals("early", all.get(0).id);
        assertEquals("middle", all.get(1).id);
        assertEquals("late", all.get(2).id);
    }

    @Test public void forPetOnlyReturnsThatPetsPeople() {
        repository.add(person("a", "pet-1", 1));
        repository.add(person("b", "pet-2", 2));
        repository.add(person("c", "pet-1", 3));
        assertEquals(2, repository.forPet("pet-1").size());
        assertEquals(1, repository.forPet("pet-2").size());
        assertTrue(repository.forPet("pet-3").isEmpty());
        assertTrue(repository.forPet(null).isEmpty());
    }

    @Test public void addingTheSameIdReplacesInsteadOfDoubling() {
        repository.add(new Caregiver("a", "pet-1", "Mom", "Family", "Pending", 1));
        repository.add(new Caregiver("a", "pet-1", "Mom", "Family", "Accepted", 1));
        assertEquals(1, repository.list().size());
        assertEquals("Accepted", repository.list().get(0).status);
    }

    @Test public void removeGivesBackTheRemovedPersonAndKeepsTheRest() {
        repository.add(person("a", "pet-1", 1));
        repository.add(person("b", "pet-1", 2));
        Caregiver removed = repository.remove("a");
        assertNotNull(removed);
        assertEquals("a", removed.id);
        assertEquals(1, repository.list().size());
        assertEquals("b", repository.list().get(0).id);
    }

    @Test public void removingAnUnknownIdChangesNothing() {
        repository.add(person("a", "pet-1", 1));
        assertNull(repository.remove("nope"));
        assertNull(repository.remove(null));
        assertEquals(1, repository.list().size());
    }

    @Test public void brokenSavedTextGivesAnEmptyListInsteadOfACrash() {
        storage.text = "{not json";
        assertTrue(repository.list().isEmpty());
        storage.text = "   ";
        assertTrue(repository.list().isEmpty());
    }

    @Test public void recordsWithoutAnIdAreSkipped() {
        storage.text = "[{\"petId\":\"pet-1\",\"contact\":\"Mom\"},{\"id\":\"ok\",\"petId\":\"pet-1\",\"contact\":\"Dad\"}]";
        List<Caregiver> all = repository.list();
        assertEquals(1, all.size());
        assertEquals("ok", all.get(0).id);
    }

    @Test public void oddValuesInSavedTextAreCleanedUp() {
        storage.text = "[{\"id\":\"x\",\"petId\":\"pet-1\",\"contact\":\"  Mom \",\"role\":\"Owner\",\"status\":\"Declined\"}]";
        Caregiver saved = repository.list().get(0);
        assertEquals("Mom", saved.contact);
        assertEquals("Family", saved.role);
        assertEquals("Pending", saved.status);
    }

    @Test public void addingNothingDoesNothing() {
        repository.add(null);
        repository.add(new Caregiver("", "pet-1", "Mom", "Family", "Pending", 1));
        assertTrue(repository.list().isEmpty());
    }
}
