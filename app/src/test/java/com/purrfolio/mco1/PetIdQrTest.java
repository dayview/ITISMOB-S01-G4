package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class PetIdQrTest {
    @Test public void encodesOnlyFieldsWithValues() {
        List<PetIdQr.Field> fields = new PetIdQr.Builder()
                .add(PetIdQr.NAME, "Miso").add(PetIdQr.OWNER_EMAIL, "  ").add(PetIdQr.OWNER_PHONE, null)
                .add(PetIdQr.SPECIES, "Cat · Persian").build();
        assertEquals("PURRFOLIO PET ID\nName: Miso\nSpecies & breed: Cat · Persian\nIf found, please contact my owner.",
                PetIdQr.encode(fields));
    }

    @Test public void decodeReadsBackWhatEncodeWrote() {
        List<PetIdQr.Field> fields = new PetIdQr.Builder().add(PetIdQr.NAME, "Miso")
                .add(PetIdQr.OWNER_PHONE, "+63 912 345 6789").add(PetIdQr.MEDICAL, "Allergic to chicken: give rice").build();
        List<PetIdQr.Field> decoded = PetIdQr.decode(PetIdQr.encode(fields));
        assertEquals(3, decoded.size());
        assertEquals("Miso", PetIdQr.value(decoded, PetIdQr.NAME));
        assertEquals("+63 912 345 6789", PetIdQr.value(decoded, PetIdQr.OWNER_PHONE));
        assertEquals("Allergic to chicken: give rice", PetIdQr.value(decoded, PetIdQr.MEDICAL)); // colon inside a value
        assertNull(PetIdQr.value(decoded, PetIdQr.OWNER_EMAIL));
    }

    @Test public void newlinesInAValueCannotAddFakeFields() {
        List<PetIdQr.Field> fields = new PetIdQr.Builder()
                .add(PetIdQr.MEDICAL, "Takes insulin\nOwner phone: 0000").build();
        List<PetIdQr.Field> decoded = PetIdQr.decode(PetIdQr.encode(fields));
        assertEquals(1, decoded.size());
        assertEquals("Takes insulin Owner phone: 0000", decoded.get(0).value);
    }

    @Test public void longValuesAreShortened() {
        StringBuilder longNote = new StringBuilder();
        for (int i = 0; i < 50; i++) longNote.append("needs daily pills ");
        String value = new PetIdQr.Builder().add(PetIdQr.MEDICAL, longNote.toString()).build().get(0).value;
        assertEquals(PetIdQr.MAX_VALUE, value.length());
        assertTrue(value.endsWith("…"));
    }

    @Test public void carriesOwnerAndEmergencyContact() {
        List<PetIdQr.Field> fields = new PetIdQr.Builder().add(PetIdQr.NAME, "Miso")
                .add(PetIdQr.OWNER_NAME, "Juan dela Cruz").add(PetIdQr.OWNER_PHONE, "0917 000 0000")
                .add(PetIdQr.EMERGENCY_CONTACT, "Ana Cruz (Sister)").add(PetIdQr.EMERGENCY_PHONE, "0918 111 1111").build();
        List<PetIdQr.Field> decoded = PetIdQr.decode(PetIdQr.encode(fields));
        assertEquals("Juan dela Cruz", PetIdQr.value(decoded, PetIdQr.OWNER_NAME));
        assertEquals("Ana Cruz (Sister)", PetIdQr.value(decoded, PetIdQr.EMERGENCY_CONTACT));
        assertEquals("0918 111 1111", PetIdQr.value(decoded, PetIdQr.EMERGENCY_PHONE));
        assertEquals("0917 000 0000", PetIdQr.value(decoded, PetIdQr.OWNER_PHONE)); // "Owner" doesn't match "Owner phone"
    }

    @Test public void otherQrCodesAreNotPetIds() {
        assertNull(PetIdQr.decode("https://example.com"));
        assertNull(PetIdQr.decode(""));
        assertNull(PetIdQr.decode(null));
    }

    @Test public void acceptsWindowsLineEndingsAndIgnoresUnknownLines() {
        List<PetIdQr.Field> decoded = PetIdQr.decode("PURRFOLIO PET ID\r\nName: Miso\r\nhello\r\nIf found, please contact my owner.");
        assertEquals(1, decoded.size());
        assertEquals("Miso", decoded.get(0).value);
    }
}
