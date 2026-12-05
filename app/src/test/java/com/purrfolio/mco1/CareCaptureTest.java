package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class CareCaptureTest {
    private static final List<String> PETS = Arrays.asList("Mochi", "Miso");

    @Test public void parseFindsPetActivityAndTimeButNotAmount() {
        CareCapture.Draft draft = CareCapture.parse("Fed Mochi at 7:30 AM", PETS);
        assertEquals("Mochi", draft.getPet());
        assertEquals("Feeding", draft.getActivity());
        assertNull(draft.getAmount());
        assertEquals("7:30 AM", draft.getTime());
    }

    @Test public void firstMissingFieldOrdersPetThenActivityThenAmountThenTime() {
        CareCapture.Draft bare = CareCapture.parse("", PETS);
        assertEquals(CareCapture.FIELD_PET, CareCapture.firstMissingField(bare));

        CareCapture.Draft fed = CareCapture.parse("Fed Mochi", PETS);
        // pet + activity known, Feeding needs an amount before time
        assertEquals(CareCapture.FIELD_AMOUNT, CareCapture.firstMissingField(fed));

        CareCapture.Draft withAmount = fed.withField(CareCapture.FIELD_AMOUNT, "1 cup");
        assertEquals(CareCapture.FIELD_TIME, CareCapture.firstMissingField(withAmount));

        CareCapture.Draft complete = withAmount.withField(CareCapture.FIELD_TIME, "7:30 AM");
        assertNull(CareCapture.firstMissingField(complete));
    }

    @Test public void activitiesThatDontNeedAnAmountSkipStraightToTime() {
        CareCapture.Draft walked = CareCapture.parse("Walked Mochi", PETS);
        assertEquals("Playtime", walked.getActivity());
        assertFalse(CareCapture.needsAmount(walked.getActivity()));
        assertEquals(CareCapture.FIELD_TIME, CareCapture.firstMissingField(walked));
    }

    @Test public void needsAmountCoversFeedingMedicationVitaminsAndWaterOnly() {
        assertTrue(CareCapture.needsAmount("Feeding"));
        assertTrue(CareCapture.needsAmount("Medication"));
        assertTrue(CareCapture.needsAmount("Vitamins"));
        assertTrue(CareCapture.needsAmount("Water"));
        assertFalse(CareCapture.needsAmount("Playtime"));
        assertFalse(CareCapture.needsAmount("Grooming"));
        assertFalse(CareCapture.needsAmount(null));
    }

    @Test public void questionForAsksTheExpectedShortQuestion() {
        assertEquals("Which pet?", CareCapture.questionFor(CareCapture.FIELD_PET));
        assertEquals("What did you do?", CareCapture.questionFor(CareCapture.FIELD_ACTIVITY));
        assertEquals("How much?", CareCapture.questionFor(CareCapture.FIELD_AMOUNT));
        assertEquals("What time?", CareCapture.questionFor(CareCapture.FIELD_TIME));
    }

    @Test public void parseFieldPetMatchesAKnownNameAndIgnoresUnknownWords() {
        assertEquals("Mochi", CareCapture.parseField(CareCapture.FIELD_PET, "it's Mochi", PETS));
        assertEquals("Miso", CareCapture.parseField(CareCapture.FIELD_PET, "Miso", PETS));
        assertNull(CareCapture.parseField(CareCapture.FIELD_PET, "the other cat", PETS));
    }

    @Test public void parseFieldActivityMatchesKnownVerbs() {
        assertEquals("Feeding", CareCapture.parseField(CareCapture.FIELD_ACTIVITY, "feeding", PETS));
        assertEquals("Vet Visit", CareCapture.parseField(CareCapture.FIELD_ACTIVITY, "went to the vet", PETS));
        assertNull(CareCapture.parseField(CareCapture.FIELD_ACTIVITY, "nothing in particular", PETS));
    }

    @Test public void parseFieldAmountPrefersAMeasuredQuantityButFallsBackToRawAnswer() {
        assertEquals("1 cup", CareCapture.parseField(CareCapture.FIELD_AMOUNT, "about 1 cup", PETS));
        assertEquals("half a cup", CareCapture.parseField(CareCapture.FIELD_AMOUNT, "half a cup", PETS));
        assertNull(CareCapture.parseField(CareCapture.FIELD_AMOUNT, "   ", PETS));
    }

    @Test public void parseFieldTimeRequiresARecognizableTimeAndStripsLeadingAt() {
        assertEquals("7:30 AM", CareCapture.parseField(CareCapture.FIELD_TIME, "at 7:30 AM", PETS));
        assertEquals("7 PM", CareCapture.parseField(CareCapture.FIELD_TIME, "7 PM", PETS));
        assertNull(CareCapture.parseField(CareCapture.FIELD_TIME, "sometime later", PETS));
    }

    @Test public void parseFieldReturnsNullForBlankOrNullAnswers() {
        assertNull(CareCapture.parseField(CareCapture.FIELD_PET, null, PETS));
        assertNull(CareCapture.parseField(CareCapture.FIELD_PET, "", PETS));
        assertNull(CareCapture.parseField(CareCapture.FIELD_PET, "   ", PETS));
    }

    @Test public void withFieldReplacesOnlyTheNamedFieldAndKeepsTranscript() {
        CareCapture.Draft base = CareCapture.parse("Fed Mochi", PETS);
        CareCapture.Draft updated = base.withField(CareCapture.FIELD_AMOUNT, "1 cup");
        assertEquals("Mochi", updated.getPet());
        assertEquals("Feeding", updated.getActivity());
        assertEquals("1 cup", updated.getAmount());
        assertNull(updated.getTime());
        assertEquals(base.getTranscript(), updated.getTranscript());
    }

    @Test public void fedMochiDemoNeedsAmountThenTime() {
        // "Fed Mochi" -> pet+activity known, ask amount, then time; matches the app's follow-up order.
        CareCapture.Draft draft = CareCapture.parse("Fed Mochi", PETS);
        assertEquals(CareCapture.FIELD_AMOUNT, CareCapture.firstMissingField(draft));
        draft = draft.withField(CareCapture.FIELD_AMOUNT, CareCapture.parseField(CareCapture.FIELD_AMOUNT, "half a cup", PETS));
        assertEquals(CareCapture.FIELD_TIME, CareCapture.firstMissingField(draft));
        draft = draft.withField(CareCapture.FIELD_TIME, CareCapture.parseField(CareCapture.FIELD_TIME, "7:30 AM", PETS));
        assertNull(CareCapture.firstMissingField(draft));
    }

    @Test public void parseWithNoPetsListedStillFindsActivityAndTime() {
        CareCapture.Draft draft = CareCapture.parse("Gave medicine at 9 PM", Collections.<String>emptyList());
        assertNull(draft.getPet());
        assertEquals("Medication", draft.getActivity());
        assertEquals("9 PM", draft.getTime());
    }
}
