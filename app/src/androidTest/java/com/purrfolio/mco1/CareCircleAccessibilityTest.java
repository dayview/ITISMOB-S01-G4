package com.purrfolio.mco1;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * What TalkBack reads from a Care Circle row. TalkBack gets this from the same AccessibilityNodeInfo
 * these tests read, so a pass here means the row is announced correctly without a screen reader on.
 * It does not replace hearing TalkBack once on a phone.
 */
@RunWith(AndroidJUnit4.class)
public class CareCircleAccessibilityTest {

    /** A pending invite and an accepted caregiver, so the rows can be compared. */
    private static final Caregiver PENDING = new Caregiver(
            "c1", "pet-1", "Sam Reyes", "Sitter", CaregiverRules.STATUS_PENDING, 1L);
    private static final Caregiver ACCEPTED = new Caregiver(
            "c2", "pet-1", "Dr Lee", "Vet", CaregiverRules.STATUS_ACCEPTED, 2L);

    /** Everything the tests read, copied out on the UI thread so the asserts run on the test thread. */
    private static final class Seen {
        String pendingClickLabel;
        boolean pendingClickable;
        String pendingDescription;
        boolean pendingClickPerformed;
        int cancelCallsAfterClick = -1;
        String acceptedClickLabel;
        boolean acceptedClickable;
        boolean foundPending;
        boolean foundAccepted;
        boolean inviteButtonFound;
        String explanation;
    }

    /** The screen as the owner sees it. */
    private static Seen collect() {
        return collect("Owner");
    }

    private static Seen collect(String viewerRole) {
        Seen seen = new Seen();
        AtomicInteger cancelCalls = new AtomicInteger();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> {
                try {
                    List<Caregiver> people = new ArrayList<>(Arrays.asList(PENDING, ACCEPTED));
                    View screen = new CareCircleScreen(activity, "pet-1", "Mochi", viewerRole, "", () -> people,
                            () -> null, "Care Circle Access", "Activity Log", new StubHost(activity), new CareCircleScreen.Callbacks() {
                                @Override public String invite(String contact, String role) { return null; }
                                @Override public void cancelInvite(Caregiver person) { cancelCalls.incrementAndGet(); }
                                @Override public void grantAccess(Caregiver person, java.util.function.Consumer<String> done) { done.accept("Unavailable"); }
                            }).build();
                    // Attach it, so the views behave as they do on screen.
                    activity.setContentView(screen);

                    View pendingRow = findRow(screen, "Sam Reyes");
                    View acceptedRow = findRow(screen, "Dr Lee");
                    seen.foundPending = pendingRow != null;
                    seen.foundAccepted = acceptedRow != null;
                    seen.inviteButtonFound = findText(screen, "Invite Caregiver", true) != null;
                    View explanation = findText(screen, "You're helping as", false);
                    seen.explanation = explanation == null ? null : ((TextView) explanation).getText().toString();
                    if (pendingRow != null) {
                        seen.pendingClickLabel = clickLabel(pendingRow);
                        seen.pendingClickable = pendingRow.isClickable();
                        seen.pendingDescription = String.valueOf(pendingRow.getContentDescription());
                        // What a TalkBack double-tap does: perform the click action.
                        seen.pendingClickPerformed =
                                pendingRow.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null);
                        seen.cancelCallsAfterClick = cancelCalls.get();
                    }
                    if (acceptedRow != null) {
                        seen.acceptedClickLabel = clickLabel(acceptedRow);
                        seen.acceptedClickable = acceptedRow.isClickable();
                    }
                } catch (Throwable t) {
                    failure.set(t);
                }
            });
        }
        if (failure.get() != null) throw new AssertionError("Reading the screen failed", failure.get());
        return seen;
    }

    @Test
    public void pendingInviteRowNamesItsClickActionCancelInvite() {
        Seen seen = collect();
        assertTrue("pending row not found on screen", seen.foundPending);
        assertTrue("pending row should be clickable", seen.pendingClickable);
        assertEquals("Cancel invite", seen.pendingClickLabel);
    }

    @Test
    public void pendingInviteRowIsReadAsOneStopWithItsStatus() {
        Seen seen = collect();
        assertTrue(seen.foundPending);
        assertEquals("Sam Reyes, Sitter, invite pending, preview only", seen.pendingDescription);
    }

    @Test
    public void activatingTheRowAsksFirstAndDoesNotCancelStraightAway() {
        Seen seen = collect();
        assertTrue(seen.foundPending);
        assertTrue("the click action should be accepted", seen.pendingClickPerformed);
        assertEquals("cancelInvite must wait for the confirm dialog", 0, seen.cancelCallsAfterClick);
    }

    @Test
    public void acceptedCaregiverRowHasNoCancelAction() {
        Seen seen = collect();
        assertTrue("accepted row not found on screen", seen.foundAccepted);
        assertFalse("an accepted caregiver cannot be cancelled here", seen.acceptedClickable);
        assertNull(seen.acceptedClickLabel);
    }

    // ---- who is viewing ----

    @Test
    public void theOwnerSeesTheInviteButtonAndNoExplanation() {
        Seen seen = collect("Owner");
        assertTrue("the owner should see Invite Caregiver", seen.inviteButtonFound);
        assertNull(seen.explanation);
    }

    @Test
    public void aCaregiverDoesNotSeeTheInviteButtonAndIsToldWhy() {
        Seen seen = collect("Sitter");
        assertFalse("a caregiver must not see Invite Caregiver", seen.inviteButtonFound);
        assertEquals("You're helping as Sitter. Only the owner can invite or cancel.", seen.explanation);
    }

    @Test
    public void aCaregiverStillSeesTheListButCannotCancelAPendingInvite() {
        Seen seen = collect("Sitter");
        assertTrue("the list stays visible", seen.foundPending);
        assertFalse("a caregiver cannot cancel an invite", seen.pendingClickable);
        assertNull(seen.pendingClickLabel);
        assertEquals("nothing may be cancelled", 0, seen.cancelCallsAfterClick);
    }

    @Test
    public void aMissingRoleIsTreatedAsNotTheOwner() {
        Seen seen = collect(null);
        assertFalse(seen.inviteButtonFound);
        assertEquals("You're helping as Family. Only the owner can invite or cancel.", seen.explanation);
    }

    // ---- helpers ----

    /** The first text on screen that equals, or starts with, this text. Null when there is none. */
    private static View findText(View root, String text, boolean exact) {
        if (root instanceof TextView) {
            String shown = ((TextView) root).getText().toString();
            if (exact ? shown.equals(text) : shown.startsWith(text)) return root;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findText(group.getChildAt(i), text, exact);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** The row's click action label, as it appears in the node TalkBack reads. Null when there is none. */
    private static String clickLabel(View view) {
        AccessibilityNodeInfo info = view.createAccessibilityNodeInfo();
        for (AccessibilityNodeInfo.AccessibilityAction action : info.getActionList()) {
            if (action.getId() == AccessibilityNodeInfo.ACTION_CLICK) {
                CharSequence label = action.getLabel();
                return label == null ? null : label.toString();
            }
        }
        return null;
    }

    /** The row whose spoken description starts with this name, or null. */
    private static View findRow(View root, String name) {
        CharSequence description = root.getContentDescription();
        if (description != null && description.toString().startsWith(name)) return root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findRow(group.getChildAt(i), name);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** The screen only needs a dock to draw; every other host call does nothing here. */
    private static final class StubHost implements PetScreenHost {
        private final Activity activity;
        StubHost(Activity activity) { this.activity = activity; }
        @Override public void go(String destination) { }
        @Override public void back() { }
        @Override public void choosePhoto() { }
        @Override public void savePet(Pet pet, boolean adding) { }
        @Override public void selectPet(int index) { }
        @Override public void addDemoPet(Pet pet) { }
        @Override public void openSharedPet(SharedPet pet) { }
        @Override public void exitForm() { }
        @Override public void setBackHandler(Runnable handler) { }
        @Override public void dial(String phone) { }
        @Override public void shareText(String title, String body) { }
        @Override public View dock(String screen) { return new View(activity); }
    }
}
