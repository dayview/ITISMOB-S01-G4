package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import org.junit.Test;

/** Run in Android Studio: right-click this file → Run 'EmergencySummaryTest'. */
public class EmergencySummaryTest {
    private static final long NOW = at(2026, Calendar.NOVEMBER, 21, 10);

    private static long at(int year, int month, int day, int hour) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month, day, hour, 0, 0);
        return c.getTimeInMillis();
    }

    private static final Pet MOCHI = new Pet("mochi", "Mochi", "Cat", "Persian", "2024-03-10", "Female", "4.2", "",
            "", "Allergic to chicken", "Happy Paws Clinic", "02 8123 4567", "Jam", "Sitter", "0917 555 0100", "985 112 003");

    private static List<String> labels(Pet pet) {
        List<String> labels = new ArrayList<>();
        for (EmergencySummary.Line line : EmergencySummary.lines(pet, NOW)) labels.add(line.label);
        return labels;
    }

    @Test public void allFieldsShowUpAsLines() {
        List<EmergencySummary.Line> lines = EmergencySummary.lines(MOCHI, NOW);
        assertEquals(Arrays.asList("Species / Age", "Medical information", "Veterinarian", "Emergency contact"),
                labels(MOCHI));
        assertEquals("Cat · 2 years old", lines.get(0).value);
        assertEquals("Allergic to chicken", lines.get(1).value);
        assertEquals("Happy Paws Clinic · 02 8123 4567", lines.get(2).value);
        assertEquals("Jam (Sitter) · 0917 555 0100", lines.get(3).value);
    }

    @Test public void emptyFieldsAreLeftOut() {
        Pet bare = new Pet("luna", "Luna", "Rabbit", "", "", "", "", "");
        assertEquals(Arrays.asList("Species / Age"), labels(bare));
        assertEquals("Rabbit", EmergencySummary.lines(bare, NOW).get(0).value);
    }

    @Test public void noSpeciesOrAgeSkipsThatLine() {
        Pet noSpecies = new Pet("simba", "Simba", "", "", "", "", "", "", "",
                "", "", "", "", "", "", "");
        assertTrue(labels(noSpecies).isEmpty());
    }

    @Test public void nameFallsBackWhenBlank() {
        Pet unnamed = new Pet("x", "   ", "Cat", "", "", "", "", "");
        assertEquals("Pet", EmergencySummary.name(unnamed));
    }

    @Test public void textIncludesTitleAndFooter() {
        String text = EmergencySummary.toText(MOCHI, NOW);
        assertTrue(text.startsWith("Emergency info: Mochi\n"));
        assertTrue(text.contains("Medical information: Allergic to chicken\n"));
        assertTrue(text.contains("Emergency contact: Jam (Sitter) · 0917 555 0100\n"));
        assertTrue(text.endsWith("Shared from Purrfolio"));
    }

    @Test public void textLeavesOutEmptyFields() {
        Pet bare = new Pet("luna", "Luna", "Rabbit", "", "", "", "", "");
        String text = EmergencySummary.toText(bare, NOW);
        assertEquals("Emergency info: Luna\nSpecies / Age: Rabbit\nShared from Purrfolio", text);
        assertFalse(text.contains("Medical"));
        assertFalse(text.contains("Veterinarian"));
        assertFalse(text.contains("Emergency contact"));
    }
}
