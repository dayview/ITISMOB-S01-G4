package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * F2.1-F2.4: adding, viewing, editing and switching between pets. Each screen is built
 * standalone against a recording {@link NoopPetScreenHost}, the same way
 * CareCircleAccessibilityTest builds CareCircleScreen.
 */
@RunWith(AndroidJUnit4.class)
public class PetProfileFlowTest {

    private static Pet pet(String id, String name, String species, String breed) {
        return new Pet(id, name, species, breed, "", "", "", "", "");
    }

    /** Builds a screen with no further interaction needed; everything it shows is computed during build(). */
    private View buildScreen(Function<Activity, View> factory) {
        AtomicReference<View> ref = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View screen = factory.apply(activity);
                activity.setContentView(screen);
                ref.set(screen);
            });
        }
        return ref.get();
    }

    @Test
    public void myPetsScreenDescribesTheSelectedPetAndTheOthers() {
        List<Pet> pets = Arrays.asList(pet("pet-1", "Mochi", "Cat", "Tabby"), pet("pet-2", "Bantay", "Dog", ""));
        View screen = buildScreen(activity ->
                new MyPetsScreen(activity, pets, "pet-1", Collections.emptyList(), new NoopPetScreenHost(activity)).build());

        assertNotNull("selected pet row not found",
                ViewQuery.findByDescription(screen, "Mochi, Cat · Tabby, Age not set, selected pet"));
        assertNotNull("other pet row not found",
                ViewQuery.findByDescription(screen, "Bantay, Dog, Age not set"));
    }

    @Test
    public void addPetFlowBlocksAnEmptyNameAndKeepsYouOnTheFirstStep() {
        AtomicReference<Boolean> errorShown = new AtomicReference<>(false);
        AtomicReference<String> stepLabel = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                PetDraft draft = PetDraft.forNewPet();
                View screen = new AddPetFlow(activity, draft, Collections.emptyList(),
                        new NoopPetScreenHost(activity)).build();
                activity.setContentView(screen);

                View next = ViewQuery.findText(screen, "Next", true);
                assertNotNull("Next button not found", next);
                next.performClick();

                errorShown.set(ViewQuery.findText(screen, "Enter your pet's name", true) != null);
                TextView step = (TextView) ViewQuery.findText(screen, "Step 1 of 4", true);
                stepLabel.set(step == null ? null : step.getText().toString());
            });
        }
        assertTrue("the name error should be shown", errorShown.get());
        assertEquals("an invalid step should not advance", "Step 1 of 4", stepLabel.get());
    }

    @Test
    public void addPetFlowAdvancesPastTheFirstStepWithAValidName() {
        AtomicReference<String> stepLabel = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                PetDraft draft = PetDraft.forNewPet();
                draft.name = "Mochi";
                View screen = new AddPetFlow(activity, draft, Collections.emptyList(),
                        new NoopPetScreenHost(activity)).build();
                activity.setContentView(screen);

                ViewQuery.findText(screen, "Next", true).performClick();

                TextView step = (TextView) ViewQuery.findText(screen, "Step 2 of 4", true);
                stepLabel.set(step == null ? null : step.getText().toString());
            });
        }
        assertEquals("Step 2 of 4", stepLabel.get());
    }

    @Test
    public void editPetScreenFlagsADuplicatePetNameButStillAllowsSaving() {
        View screen = buildScreen(activity -> {
            Pet editing = pet("pet-1", "Mochi", "Cat", "Tabby");
            Pet other = pet("pet-2", "Mochi", "Dog", "");
            PetDraft draft = PetDraft.forEdit(editing);
            return new EditPetScreen(activity, draft, Arrays.asList(editing, other),
                    new NoopPetScreenHost(activity)).build();
        });
        assertNotNull("duplicate name hint not shown",
                ViewQuery.findText(screen, "You already have a pet named Mochi. You can still save.", true));
    }

    @Test
    public void editPetScreenLeavesWithoutAskingWhenNothingWasChanged() {
        AtomicReference<Boolean> exited = new AtomicReference<>(false);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Pet existing = pet("pet-1", "Mochi", "Cat", "Tabby");
                PetDraft draft = PetDraft.forEdit(existing);
                NoopPetScreenHost host = new NoopPetScreenHost(activity);
                View screen = new EditPetScreen(activity, draft, Collections.singletonList(existing), host).build();
                activity.setContentView(screen);

                View cancel = ViewQuery.findText(screen, "Cancel", true);
                assertNotNull("Cancel button not found", cancel);
                cancel.performClick();
                exited.set(host.exitFormCalled);
            });
        }
        assertTrue("leaving without changes should exit the form directly, with no dialog", exited.get());
    }

    @Test
    public void petProfileScreenRowsAndLinksMatchThePetsDetails() {
        AtomicReference<String> editDestination = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Pet mochi = new Pet("pet-1", "Mochi", "Cat", "Tabby", "", "", "4.2", "", "");
                NoopPetScreenHost host = new NoopPetScreenHost(activity);
                View screen = new PetProfileScreen(activity, mochi, host).build();
                activity.setContentView(screen);

                assertNotNull("weight row not found",
                        ViewQuery.findByDescription(screen, "Weight, 4.2 kg. Double tap to edit."));
                assertNotNull("empty birthday row not found",
                        ViewQuery.findByDescription(screen, "Birthday, not added yet. Double tap to add."));
                assertNotNull("care history link not found", ViewQuery.findByDescription(screen, "Care history"));
                assertNotNull("care circle link not found", ViewQuery.findByDescription(screen, "Care circle"));

                View editIcon = ViewQuery.findByDescription(screen, "Edit Mochi's profile");
                assertNotNull("edit icon button not found", editIcon);
                editIcon.performClick();
                editDestination.set(host.lastDestination);
            });
        }
        assertEquals("Edit Pet Profile", editDestination.get());
    }
}
