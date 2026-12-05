package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.Assume;
import org.junit.runner.RunWith;
import com.google.firebase.auth.FirebaseAuth;

/**
 * F5.6 Pet Timeline, F5.7 Pet Passport, and Sitter Mode's signed-out state. Each screen is
 * built standalone, the same way CareCircleAccessibilityTest builds CareCircleScreen.
 *
 * Sitter link creation itself needs a signed-in Firebase user and a live Firestore write, so
 * only the signed-out "please log in first" state is covered here; the create/share/turn-off
 * lifecycle is covered by the Maestro flow against a real or emulated backend instead.
 */
@RunWith(AndroidJUnit4.class)
public class TimelinePassportSitterTest {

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

    // ---- Pet Timeline ----

    @Test
    public void emptyTimelineOffersToLogCareAndItOpensQuickLog() {
        AtomicReference<String> destination = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                NoopPetScreenHost host = new NoopPetScreenHost(activity);
                View screen = new TimelineScreen(activity, "Mochi", Collections::emptyList, true, host).build();
                activity.setContentView(screen);

                assertNotNull("empty timeline message not found",
                        ViewQuery.findText(screen, "Nothing on the timeline yet", true));
                View logCare = ViewQuery.findText(screen, "Log care", true);
                assertNotNull("Log care button not found", logCare);
                logCare.performClick();
                destination.set(host.lastDestination);
            });
        }
        assertEquals("Quick Log", destination.get());
    }

    @Test
    public void timelineRowDescribesACareLogEntry() {
        List<TimelineEntry> entries = Collections.singletonList(
                TimelineEntry.log("log-1", "Feeding", "Fed twice today", 0));
        View screen = buildScreen(activity ->
                new TimelineScreen(activity, "Mochi", () -> entries, true, new NoopPetScreenHost(activity)).build());

        assertNotNull("care log row not found",
                ViewQuery.findByDescription(screen, "Care log: Feeding. Fed twice today"));
    }

    @Test
    public void tappingADocumentRowOpensItByItsId() {
        List<TimelineEntry> entries = Collections.singletonList(
                TimelineEntry.document("doc-1", "Vaccination", "Rabies certificate", 0));
        AtomicReference<String> openedId = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                NoopPetScreenHost host = new NoopPetScreenHost(activity);
                View screen = new TimelineScreen(activity, "Mochi", () -> entries, true, host, openedId::set).build();
                activity.setContentView(screen);

                View row = ViewQuery.findByDescription(screen, "Document: Rabies certificate");
                assertNotNull("document row not found", row);
                row.performClick();
            });
        }
        assertEquals("doc-1", openedId.get());
    }

    @Test
    public void signedOutBannerShowsUnlessTheCareFilterIsChosen() {
        View screen = buildScreen(activity ->
                new TimelineScreen(activity, "Mochi", Collections::emptyList, false,
                        new NoopPetScreenHost(activity)).build());

        View bannerText = ViewQuery.findText(screen,
                "Sign in to see reminders and online documents. Care logs and documents saved on this phone still show here.",
                true);
        assertNotNull("sign-in banner text not found", bannerText);
        assertEquals("the banner should be visible while signed out on the All filter",
                View.VISIBLE, ((View) bannerText.getParent()).getVisibility());
    }

    // ---- Pet Passport ----

    @Test
    public void passportRowsReflectSavedAndMissingDetails() {
        AtomicReference<String> dialed = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                Pet mochi = new Pet("pet-1", "Mochi", "Cat", "Tabby", "", "", "4.2", "", "",
                        "", "Harbor Vet", "+1 555 0199", "", "", "", "");
                NoopPetScreenHost host = new NoopPetScreenHost(activity);
                View screen = new PassportScreen(activity, mochi, host).build();
                activity.setContentView(screen);

                assertNotNull("empty medical info row not found",
                        ViewQuery.findByDescription(screen, "Medical information, not added yet. Double tap to add."));
                assertNotNull("vet row not found",
                        ViewQuery.findByDescription(screen, "Veterinarian, Harbor Vet · +1 555 0199. Double tap to edit."));
                assertNotNull("empty emergency contact row not found",
                        ViewQuery.findByDescription(screen, "Emergency contact, not added yet. Double tap to add."));

                View call = ViewQuery.findText(screen, "Call", true);
                assertNotNull("call button not found", call);
                call.performClick();
                dialed.set(host.lastDialedNumber);
            });
        }
        assertEquals("+1 555 0199", dialed.get());
    }

    @Test
    public void passportShowsANudgeWhenNoHealthOrContactDetailsAreSaved() {
        View screen = buildScreen(activity -> {
            Pet bare = new Pet("pet-1", "Mochi", "Cat", "Tabby", "", "", "", "", "");
            return new PassportScreen(activity, bare, new NoopPetScreenHost(activity)).build();
        });
        assertNotNull("missing-details nudge not shown", ViewQuery.findText(screen,
                "Add health and contact details so they're ready when you need them.", true));
    }

    // ---- Sitter Mode (signed-out state only; see class note above) ----

    @Test
    public void sitterModeAsksASignedOutUserToLogInBeforeCreatingALink() throws JSONException {
        Assume.assumeTrue("This gate applies only when signed out", FirebaseAuth.getInstance().getCurrentUser()==null);
        List<String> seen = new ArrayList<>();
        AtomicReference<String> destination = new AtomicReference<>();
        JSONObject pet = new JSONObject().put("id", "pet-1").put("name", "Mochi");
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                View screen = new ReferenceScreens(activity, pet, seen::add, () -> { }).build("Sitter Mode");
                activity.setContentView(screen);

                assertNotNull("sign-in status title not found",
                        ViewQuery.findText(screen, "Sign in to create a sitter link", true));
                View logIn = ViewQuery.findText(screen, "Log in", true);
                assertNotNull("Log in action not found", logIn);
                logIn.performClick();
                destination.set(seen.isEmpty() ? null : seen.get(seen.size() - 1));
            });
        }
        assertEquals("Log In", destination.get());
    }
}
