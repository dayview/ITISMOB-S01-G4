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
import java.util.List;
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
    }

    private final Activity a;
    private final String petId;
    private final String petName;
    /** Who is viewing: Owner or a caregiver role. Only the owner sees the invite and cancel controls. */
    private final String viewerRole;
    private final Supplier<List<Caregiver>> source;
    private final PetScreenHost host;
    private final Callbacks callbacks;
    private final PetUi ui;

    private LinearLayout listHolder;

    /** @param viewerRole Owner, or the caregiver role of the person holding the phone. Null counts as not the owner. */
    public CareCircleScreen(Activity a, String petId, String petName, String viewerRole,
                            Supplier<List<Caregiver>> source, PetScreenHost host, Callbacks callbacks) {
        this.a = a;
        this.petId = petId == null ? "" : petId;
        this.petName = petName == null ? "" : petName.trim();
        this.viewerRole = viewerRole;
        this.source = source;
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
        body.addView(linkRow("Care Circle Access", "Choose what caregivers can see and do", "Care Circle Access"), ui.lpBottom(8));
        body.addView(linkRow("Activity Log", "See who did what and when", "Activity Log"), ui.lpBottom(8));
        body.addView(linkRow("Sitter Mode", "Share a temporary link for a sitter", "Sitter Mode"), ui.lpBottom(8));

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
