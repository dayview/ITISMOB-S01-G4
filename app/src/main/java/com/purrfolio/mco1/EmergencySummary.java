package com.purrfolio.mco1;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * 9.1 Emergency Mode: the plain-text summary behind "Share Emergency Info". Built once as a list of
 * labelled lines, so the confirmation dialog (what will be shared) and the shared text itself always
 * agree. Fields the pet doesn't have saved are left out, never shown as blank.
 */
public final class EmergencySummary {
    private EmergencySummary() {}

    /** One labelled line, e.g. "Veterinarian" -> "Happy Paws Clinic · 02 8123 4567". */
    public static final class Line {
        public final String label, value;

        Line(String label, String value) {
            this.label = label;
            this.value = value;
        }
    }

    /** The pet's name, or "Pet" when it was never named. */
    public static String name(Pet pet) {
        return pet.name == null || pet.name.trim().isEmpty() ? "Pet" : pet.name.trim();
    }

    /**
     * Species/age, medical info, vet and emergency contact — only the ones the pet actually has saved.
     * The name itself is not a line here; it is the title in {@link #toText} and shown separately by
     * callers that list it on its own (e.g. the confirmation dialog).
     *
     * @param now used to compute the age shown next to species, so a test can fix it.
     */
    public static List<Line> lines(Pet pet, long now) {
        List<Line> lines = new ArrayList<>();
        List<String> kind = new ArrayList<>();
        if (pet.species != null && !pet.species.trim().isEmpty()) kind.add(pet.species.trim());
        Calendar today = Calendar.getInstance();
        today.setTimeInMillis(now);
        String age = PetRules.ageLabel(pet.birthday, today);
        if (age != null) kind.add(age);
        if (!kind.isEmpty()) lines.add(new Line("Species / Age", String.join(" · ", kind)));
        addIfPresent(lines, "Medical information", pet.medicalInfo);
        addIfPresent(lines, "Veterinarian", PetRules.vetLine(pet));
        addIfPresent(lines, "Emergency contact", PetRules.contactLine(pet));
        return lines;
    }

    public static List<Line> lines(Pet pet) {
        return lines(pet, System.currentTimeMillis());
    }

    /** Plain text for the share sheet: a title with the pet's name, then one line per saved detail. */
    public static String toText(Pet pet, long now) {
        StringBuilder text = new StringBuilder("Emergency info: ").append(name(pet)).append('\n');
        for (Line line : lines(pet, now)) text.append(line.label).append(": ").append(line.value).append('\n');
        text.append("Shared from Purrfolio");
        return text.toString();
    }

    public static String toText(Pet pet) {
        return toText(pet, System.currentTimeMillis());
    }

    private static void addIfPresent(List<Line> lines, String label, String value) {
        if (value != null && !value.trim().isEmpty()) lines.add(new Line(label, value.trim()));
    }
}
