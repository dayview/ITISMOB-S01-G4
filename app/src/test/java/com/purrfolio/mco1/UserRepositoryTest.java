package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class UserRepositoryTest {
    @Test public void missingProfileGetsNameAndEmail() {
        Map<String, Object> fields = UserRepository.missingFields(new HashMap<>(), " Pao Sitter ", " pao.sitter.test@gmail.com ");
        assertEquals("Pao Sitter", fields.get("fullName"));
        assertEquals("pao.sitter.test@gmail.com", fields.get("email"));
    }

    @Test public void existingValuesAreKept() {
        Map<String, Object> existing = new HashMap<>();
        existing.put("fullName", "Paolo Medina");
        existing.put("email", "Old@Example.com");
        assertTrue(UserRepository.missingFields(existing, "Other", "new@example.com").isEmpty());
    }

    @Test public void onlyTheMissingFieldIsAdded() {
        Map<String, Object> existing = new HashMap<>();
        existing.put("fullName", "Paolo Medina");
        existing.put("email", "  ");
        Map<String, Object> fields = UserRepository.missingFields(existing, "Other", "pao@example.com");
        assertEquals(1, fields.size());
        assertEquals("pao@example.com", fields.get("email"));
    }

    @Test public void blankAccountValuesAreNotWritten() {
        assertTrue(UserRepository.missingFields(null, null, " ").isEmpty());
    }
}
