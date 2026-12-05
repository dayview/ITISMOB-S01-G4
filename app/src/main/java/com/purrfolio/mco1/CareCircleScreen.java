package com.purrfolio.mco1;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * F3.1 Care Circle: the people who help look after one pet. This class only draws the list.
 * {@link CaregiverRules} decides what is allowed and the host does the saving, so nothing here
 * touches storage.
 *
 * Each row is one TalkBack stop with one spoken sentence. Icons are decoration and are hidden.
 * An invite is only a saved note on this phone plus a text the owner shares, so pending people
 * are labelled "Pending (preview)" and nothing pretends someone accepted.
 */
public class CareCircleScreen {
    /** What the screen needs from the host to change the list. The host does the saving. */
    public interface Callbacks {
        /** Saves a new pending invite. Returns null when saved, otherwise a message to show. */
        String invite(String contact, String role);

        /** Removes a pending invite. */
        void cancelInvite(Caregiver person);

        /** Grants real Firestore access for a pending invite's email, reusing CareCircleRepository's
            add-by-email. Only ever called for the owner on a pet that is actually shared. Null on success. */
        void grantAccess(Caregiver person, Consumer<String> done);
    }

    private final Activity a;
    private final String petId;
    private final String petName;
    /** Who is viewing: Owner or a caregiver role. Only the owner sees the invite and cancel controls. */
    private final String viewerRole;
    /** The signed-in uid, or "" when signed out. Only used to tell whether the viewer owns the real circle. */
    private final String viewerUid;
    private final Supplier<List<Caregiver>> source;
    /** The pet's real 11.1 Firestore circle, or null when signed out, not yet loaded, or never shared. */
    private final Supplier<CareAccess.Circle> circle;
    /** Where the "Care Circle Access" and "Activity Log" related rows go: the plain destinations for a
        local pet, or a "Shared ..." equivalent when this screen is showing a pet shared with the viewer. */
    private final String careCircleAccessDestination, activityLogDestination;
    private final PetScreenHost host;
    private final Callbacks callbacks;
    private final PetUi ui;

    private LinearLayout listHolder;

    /** @param viewerRole Owner, or the caregiver role of the person holding the phone. Null counts as not the owner. */
    public CareCircleScreen(Activity a, String petId, String petName, String viewerRole, String viewerUid,
                            Supplier<List<Caregiver>> source, Supplier<CareAccess.Circle> circle,
                            String careCircleAccessDestination, String activityLogDestination,
                            PetScreenHost host, Callbacks callbacks) {
        this.a = a;
        this.petId = petId == null ? "" : petId;
        this.petName = petName == null ? "" : petName.trim();
        this.viewerRole = viewerRole;
        this.viewerUid = viewerUid == null ? "" : viewerUid;
        this.source = source;
        this.circle = circle;
        this.careCircleAccessDestination = careCircleAccessDestination;
        this.activityLogDestination = activityLogDestination;
        this.host = host;
        this.callbacks = callbacks;
        this.ui = new PetUi(a);
    }

    public View build() {
        LinearLayout root = ui.screenRoot();

        LinearLayout top = ui.row();
        top.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
        top.addView(ui.iconButton("Back", "Back", host::back));
        TextView title = ui.heading("Care Circle", 22f);
        title.setGravity(Gravity.CENTER);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // Same width as the Back button so the title stays centred.
        top.addView(new View(a), new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        root.addView(top, ui.lp());

        PetUi.ScrollBody scrollBody = ui.scrollBody();
        LinearLayout body = scrollBody.body;
        root.addView(scrollBody.scroll);

        body.addView(ui.text("For " + displayName(), 16f, ui.ink, 600), ui.lpBottom(10));
        String realAccess = realAccessSummary();
        if (realAccess != null) body.addView(ui.text(realAccess, 13f, ui.sub, 600), ui.lpBottom(10));
        if (canManage()) {
            body.addView(ui.button("Invite Caregiver", this::showInviteSheet), ui.lpBottom(14));
        } else {
            // Say why the controls are missing, in words, so a caregiver is not left wondering.
            TextView notOwner = ui.text("You're helping as " + CaregiverRules.roleOrDefault(viewerRole)
                    + ". Only the owner can invite or cancel.", 14f, ui.sub, 600);
            notOwner.setFocusable(true);
            body.addView(notOwner, ui.lpBottom(14));
        }

        listHolder = ui.column();
        body.addView(listHolder, ui.lp());
        fillList();

        // Other screens that already exist. This screen only opens them and does not change them.
        TextView related = ui.text("Related", 14f, ui.sub, 700);
        ui.markHeading(related);
        body.addView(related, ui.lp(18, 8));
        // Without a real circle loaded (signed out, or never shared) the legacy viewer role is all there
        // is to go on, same as before. Once the real circle is known, only its real owner may change access
        // or share a sitter link — a caregiver's app hides both.
        boolean ownerOnlyLinksVisible = circle.get() == null ? canManage() : isRealOwner();
        if (ownerOnlyLinksVisible) {
            body.addView(linkRow("Care Circle Access", "Choose what caregivers can see and do", careCircleAccessDestination), ui.lpBottom(8));
            body.addView(linkRow("Sitter Mode", "Share a temporary link for a sitter", "Sitter Mode"), ui.lpBottom(8));
        }
        body.addView(linkRow("Activity Log", "See who did what and when", activityLogDestination), ui.lpBottom(8));

        LinearLayout.LayoutParams dockParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ui.dp(78));
        dockParams.setMargins(ui.dp(8), 0, ui.dp(8), ui.dp(5));
        root.addView(host.dock("More"), dockParams);
        return root;
    }

    /** The pet's name, or "this pet" when it was never named. */
    private String displayName() {
        return petName.isEmpty() ? "this pet" : petName;
    }

    /** Whether the person viewing may invite or cancel. Every control that changes the list asks this. */
    private boolean canManage() {
        return CaregiverRules.canManage(viewerRole);
    }

    /** Whether the viewer owns the pet's real Firestore circle (not just the local, preview-only viewer role). */
    private boolean isRealOwner() {
        CareAccess.Circle real = circle.get();
        return real != null && real.isOwner(viewerUid);
    }

    /** "Shared with Mom (Family), Dad (Sitter)." when the pet is really shared, otherwise null. */
    private String realAccessSummary() {
        CareAccess.Circle real = circle.get();
        if (real == null) return null;
        List<String> others = new ArrayList<>();
        for (CareAccess.Member m : real.members) if (!m.owner) others.add(m.name + " (" + m.role + ")");
        if (others.isEmpty()) return displayName() + " is shared, but no one has real access yet.";
        return "Real access: " + String.join(", ", others) + ".";
    }

    private void fillList() {
        listHolder.removeAllViews();
        List<Caregiver> people = source.get();
        if (people == null || people.isEmpty()) {
            listHolder.addView(emptyState(), ui.lp());
            return;
        }
        for (Caregiver person : people) {
            if (person != null) listHolder.addView(rowView(person), ui.lpBottom(8));
        }
    }

    private View emptyState() {
        LinearLayout card = ui.column();
        card.setBackground(ui.rounded(ui.surface, 20, ui.outline));
        card.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        card.setFocusable(true);
        String message = "No one is in " + displayName() + "'s Care Circle yet.";
        String note = canManage()
                ? "Invites are shared as a text message for now, and no one can accept them inside the app yet."
                : "Only the owner can invite people.";
        card.setContentDescription(message + " " + note);
        card.addView(ui.text(message, 16f, ui.ink, 700), ui.lp());
        card.addView(ui.text(note, 14f, ui.sub), ui.lpTop(6));
        return card;
    }

    /** One tappable row that opens another screen. One TalkBack stop, spoken as a button. */
    private View linkRow(String label, String hint, String destination) {
        LinearLayout line = ui.row();
        line.setMinimumHeight(ui.dp(64));
        line.setBackground(ui.rounded(ui.surface, 20, ui.outline));
        line.setPadding(ui.dp(16), ui.dp(10), ui.dp(12), ui.dp(10));
        line.setFocusable(true);
        line.setClickable(true);
        line.setContentDescription(label + ", " + hint);
        ui.role(line, android.widget.Button.class);
        line.setOnClickListener(v -> host.go(destination));

        LinearLayout labels = ui.column();
        labels.addView(ui.text(label, 16f, ui.ink, 700), ui.lp());
        labels.addView(ui.text(hint, 13f, ui.sub), ui.lpTop(2));
        line.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        line.addView(ui.icon("Chevron", 22));
        return line;
    }

    // ---- invite sheet ----

    private void showInviteSheet() {
        // The button is hidden for a caregiver, so this should never run. Checked again here anyway.
        if (!canManage()) return;
        String[] contact = {""};
        String[] role = {CaregiverRules.DEFAULT_ROLE};

        LinearLayout form = ui.column();
        form.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), 0);
        PetUi.LabeledField field = ui.textField("Name or email", false, "",
                "Who should help care for " + displayName() + "?", InputType.TYPE_CLASS_TEXT, false,
                CaregiverRules.CONTACT_MAX, value -> contact[0] = value);
        form.addView(field.root, ui.lpBottom(16));
        form.addView(ui.choiceChips("Role", false, CaregiverRules.ROLES, role[0], 3, choice -> role[0] = choice),
                ui.lp());

        AlertDialog dialog = new AlertDialog.Builder(a)
                .setTitle("Invite caregiver")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save invite", null)
                .create();
        dialog.show();
        // Set after show() so a rejected invite keeps the dialog open. A listener given to the builder always closes it.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String problem = CaregiverRules.inviteError(source.get(), petId, contact[0]);
            if (problem == null) problem = callbacks.invite(contact[0].trim(), role[0]);
            if (problem != null) {
                field.showError(problem);
                field.focus();
                return;
            }
            dialog.dismiss();
            fillList();
            ui.announce(listHolder, contact[0].trim() + " added as " + role[0] + ", invite pending");
            // The invite is saved first, so the list is right whatever happens in the share sheet.
            host.shareText("Care Circle invite", CaregiverRules.inviteMessage(petName, role[0]));
        });
    }

    private void confirmCancel(Caregiver person) {
        new AlertDialog.Builder(a)
                .setTitle("Cancel invite for \"" + person.contact + "\"?")
                .setMessage("This removes the invite from this phone. Anything you already sent stays sent.")
                .setNegativeButton("Keep invite", null)
                .setPositiveButton("Cancel invite", (dialog, which) -> {
                    callbacks.cancelInvite(person);
                    fillList();
                })
                .show();
    }

    // ---- one row ----

    private View rowView(Caregiver person) {
        LinearLayout line = ui.row();
        line.setMinimumHeight(ui.dp(64));
        line.setBackground(ui.rounded(ui.surface, 20, ui.outline));
        line.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        line.setFocusable(true);
        line.setContentDescription(spoken(person));
        // Only the owner can cancel, and only a pending invite. Tapping the row asks first.
        boolean canCancel = canManage() && person.isPending();
        if (canCancel) {
            line.setOnClickListener(v -> confirmCancel(person));
            // Names what a double-tap does, so TalkBack says "double-tap to cancel invite". A null command keeps the normal click.
            ViewCompat.replaceAccessibilityAction(line,
                    AccessibilityNodeInfoCompat.AccessibilityActionCompat.ACTION_CLICK, "Cancel invite", null);
        }

        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(ui.dp(28), ui.dp(28));
        iconParams.rightMargin = ui.dp(12);
        line.addView(ui.icon("Heart", 28), iconParams);

        LinearLayout labels = ui.column();
        labels.addView(ui.text(person.contact, 16f, ui.ink, 700), ui.lp());
        int statusColor = person.isPending() ? ui.sub : ui.primary;
        labels.addView(ui.text(person.role + " · " + statusWord(person), 13f, statusColor, 700), ui.lpTop(2));
        line.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (person.isPending() && isRealOwner() && CareAccess.looksLikeEmail(person.contact)) {
            TextView grant = ui.textButton("Grant access", () -> callbacks.grantAccess(person, error -> {
                if (error != null) ui.announce(listHolder, error);
                else { fillList(); ui.announce(listHolder, person.contact + " now has real access to " + displayName()); }
            }));
            line.addView(grant, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return line;
    }

    /** Written as words, never colour alone. */
    private static String statusWord(Caregiver person) {
        return person.isPending() ? "Pending (preview)" : "Accepted";
    }

    private static String spoken(Caregiver person) {
        return person.contact + ", " + person.role + ", "
                + (person.isPending() ? "invite pending, preview only" : "accepted");
    }
}
