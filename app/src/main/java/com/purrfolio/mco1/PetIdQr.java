package com.purrfolio.mco1;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 8.1 / 8.2 Pet ID QR: the text stored inside the QR code, and reading it back after a scan.
 *
 * The QR holds plain text, so any phone camera can read it without Purrfolio installed:
 * <pre>
 * PURRFOLIO PET ID
 * Name: Miso
 * Species &amp; breed: Cat · Persian
 * Owner phone: +63 912 345 6789
 * If found, please contact my owner.
 * </pre>
 * Only the details the owner turned on in QR Information Privacy (11.3) are written. Nothing is
 * uploaded: the information lives in the printed code itself, so after changing a choice the owner
 * needs to share or print the new QR.
 *
 * Plain Java (no Android types) so it can be unit-tested.
 */
public final class PetIdQr {
    private PetIdQr() {}

    public static final String HEADER = "PURRFOLIO PET ID";
    public static final String FOOTER = "If found, please contact my owner.";

    // Field labels. Scanned codes are shown with these labels, and Call / Email buttons look for them.
    public static final String NAME = "Name", SPECIES = "Species & breed", AGE = "Age",
            OWNER_NAME = "Owner", OWNER_PHONE = "Owner phone", OWNER_EMAIL = "Owner email",
            EMERGENCY_CONTACT = "Emergency contact", EMERGENCY_PHONE = "Emergency phone",
            MEDICAL = "Medical information", VET = "Veterinarian";

    /** Longest value written for one field, so the QR stays small enough to scan from a collar tag. */
    static final int MAX_VALUE = 200;

    /** Implemented by the activity, which owns the selected pet and the camera scanner's result launcher. */
    public interface Host {
        /** Makes the pet at {@code index} the selected pet and shows its Pet ID QR. */
        void showPetId(int index);
        void scanPetId();
        /** The text of the last code scanned in this session, or null. */
        String lastScannedPetId();
    }

    public static final class Field {
        public final String label, value;
        public Field(String label, String value) { this.label = label; this.value = value; }
        @Override public String toString() { return label + ": " + value; }
    }

    /** Builds the fields list, skipping empty values. Collects in the order the fields are added. */
    public static final class Builder {
        private final List<Field> fields = new ArrayList<>();
        public Builder add(String label, String value) {
            String clean = clean(value);
            if (!clean.isEmpty()) fields.add(new Field(label, clean));
            return this;
        }
        public List<Field> build() { return Collections.unmodifiableList(new ArrayList<>(fields)); }
    }

    /** The text to put in the QR. */
    public static String encode(List<Field> fields) {
        StringBuilder out = new StringBuilder(HEADER);
        for (Field field : fields) out.append('\n').append(field.label).append(": ").append(field.value);
        return out.append('\n').append(FOOTER).toString();
    }

    /** Reads a scanned code. Returns null when it is not a Purrfolio Pet ID. */
    public static List<Field> decode(String text) {
        if (text == null) return null;
        String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        if (lines.length == 0 || !lines[0].trim().equals(HEADER)) return null;
        List<Field> fields = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            int colon = line.indexOf(": ");
            if (colon <= 0) continue; // the footer, or anything else that isn't "Label: value"
            String label = line.substring(0, colon).trim(), value = line.substring(colon + 2).trim();
            if (!label.isEmpty() && !value.isEmpty()) fields.add(new Field(label, value));
        }
        return fields;
    }

    /** The value for a label, or null. */
    public static String value(List<Field> fields, String label) {
        if (fields != null) for (Field field : fields) if (field.label.equalsIgnoreCase(label)) return field.value;
        return null;
    }

    /** One line, no extra spaces, at most {@link #MAX_VALUE} characters. A value can't break the format. */
    static String clean(String value) {
        if (value == null) return "";
        String flat = value.replaceAll("\\s+", " ").trim();
        if (flat.length() > MAX_VALUE) flat = flat.substring(0, MAX_VALUE - 1).trim() + "…";
        return flat;
    }
}
