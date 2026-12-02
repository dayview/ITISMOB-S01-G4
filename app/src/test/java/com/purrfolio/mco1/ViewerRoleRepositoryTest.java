package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

/** Run in Android Studio: right-click this file → Run 'ViewerRoleRepositoryTest'. */
public class ViewerRoleRepositoryTest {
    /** Stands in for SharedPreferences: the "saved" text is just a variable. */
    private static final class MemoryStorage implements ViewerRoleRepository.Storage {
        String text;
        @Override public String read() { return text; }
        @Override public void write(String value) { text = value; }
    }

    private MemoryStorage storage;
    private ViewerRoleRepository repository;

    @Before public void setUp() {
        storage = new MemoryStorage();
        repository = new ViewerRoleRepository(storage);
    }

    @Test public void aPetWithNothingSavedIsViewedAsTheOwner() {
        assertEquals("Owner", repository.forPet("pet-1"));
    }

    @Test public void aSavedRoleComesBack() {
        repository.set("pet-1", "Sitter");
        assertEquals("Sitter", repository.forPet("pet-1"));
    }

    @Test public void eachPetKeepsItsOwnRole() {
        repository.set("pet-1", "Vet");
        repository.set("pet-2", "Family");
        assertEquals("Vet", repository.forPet("pet-1"));
        assertEquals("Family", repository.forPet("pet-2"));
        assertEquals("Owner", repository.forPet("pet-3"));
    }

    @Test public void settingARoleAgainReplacesIt() {
        repository.set("pet-1", "Vet");
        repository.set("pet-1", "Sitter");
        assertEquals("Sitter", repository.forPet("pet-1"));
    }

    @Test public void capitalLettersAndSpacesDoNotMatter() {
        repository.set("pet-1", "  sitter ");
        assertEquals("Sitter", repository.forPet("pet-1"));
    }

    @Test public void anUnrecognisedRoleBecomesFamilyAndNeverOwner() {
        repository.set("pet-1", "Admin");
        assertEquals("Family", repository.forPet("pet-1"));
        // Also when the text was saved by something else.
        storage.text = "{\"pet-2\":\"Root\"}";
        assertEquals("Family", repository.forPet("pet-2"));
    }

    @Test public void aBlankRoleGoesBackToOwner() {
        repository.set("pet-1", "Vet");
        repository.set("pet-1", "");
        assertEquals("Owner", repository.forPet("pet-1"));
        repository.set("pet-1", "Vet");
        repository.set("pet-1", null);
        assertEquals("Owner", repository.forPet("pet-1"));
    }

    @Test public void aBlankOrMissingPetIdIsIgnored() {
        repository.set(null, "Vet");
        repository.set("  ", "Vet");
        assertEquals("Owner", repository.forPet(null));
        assertEquals("Owner", repository.forPet(""));
        // Nothing was written for them.
        assertTrue(storage.text == null || storage.text.equals("{}"));
    }

    @Test public void settingOneRoleKeepsTheOthers() {
        repository.set("pet-1", "Vet");
        repository.set("pet-2", "Sitter");
        repository.set("pet-1", "Family");
        assertEquals("Family", repository.forPet("pet-1"));
        assertEquals("Sitter", repository.forPet("pet-2"));
    }

    @Test public void brokenSavedTextDoesNotCrashAndMeansOwner() {
        // Same as the other repositories: unreadable data is treated as nothing saved.
        storage.text = "not json at all";
        assertEquals("Owner", repository.forPet("pet-1"));
        // And the next save starts clean instead of failing.
        repository.set("pet-1", "Vet");
        assertEquals("Vet", repository.forPet("pet-1"));
        assertNotNull(storage.text);
    }

    @Test public void theSavedTextIsAPlainMapOfPetIdToRole() {
        repository.set("pet-1", "Vet");
        assertEquals("{\"pet-1\":\"Vet\"}", storage.text);
    }
}
