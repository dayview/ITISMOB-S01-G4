package com.purrfolio.mco1;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 3.1 Care Circle / pet sync: the hub for a pet someone else shared with the signed-in user. Read-only —
 * no edit or delete, and no "Add pet"-style controls — and it only links to the records Firestore
 * actually has (reminders, documents, timeline, care circle, activity log). Care History and Pet Passport
 * live only on the owner's phone, so this screen says so instead of showing empty or wrong data.
 */
public final class SharedPetScreen {
    /** What this screen needs from the host. The host does the navigating. */
    public interface Host {
        void go(String destination);
        void back();
    }

    private final Activity a;
    private final SharedPet pet;
    private final CareCircleRepository.Status status;
    /** The pet's real circle once status is READY, otherwise null. */
    private final CareAccess.Circle circle;
    private final String viewerUid;
    private final Host host;
    private final PetUi ui;

    public SharedPetScreen(Activity a, SharedPet pet, CareCircleRepository.Status status, CareAccess.Circle circle,
                           String viewerUid, Host host) {
        this.a = a;
        this.pet = pet;
        this.status = status;
        this.circle = circle;
        this.viewerUid = viewerUid == null ? "" : viewerUid;
        this.host = host;
        this.ui = new PetUi(a);
    }

    public View build() {
        LinearLayout root = ui.screenRoot();

        LinearLayout top = ui.row();
        top.setPadding(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
        top.addView(ui.iconButton("Back", "Back", host::back));
        TextView title = ui.heading(pet.name, 24f);
        title.setGravity(Gravity.CENTER);
        top.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(new View(a), new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        root.addView(top, ui.lp());

        PetUi.ScrollBody scrollBody = ui.scrollBody();
        LinearLayout body = scrollBody.body;
        root.addView(scrollBody.scroll);

        body.addView(ui.text("Shared by " + pet.ownerName + ".", 15f, ui.sub, 600), ui.lpBottom(16));

        switch (status) {
            case SIGNED_OUT:
                body.addView(statusCard("Sign in to open " + pet.name + "."));
                return root;
            case LOADING:
                body.addView(statusCard("Loading " + pet.name + "…"));
                return root;
            case NO_ACCESS:
                body.addView(statusCard("You don't have access to " + pet.name
                        + " anymore. Ask the owner to add you to the care circle again."));
                return root;
            case ERROR:
                body.addView(statusCard("Couldn't load " + pet.name + ". Check your connection and try again."));
                return root;
            default: break;
        }

        CareAccess.Member me = circle == null ? null : circle.member(viewerUid);
        if (me != null) body.addView(ui.text("Your role: " + me.role + " · " + me.summary() + ".", 13f, ui.sub), ui.lpBottom(18));

        boolean canView = circle != null && circle.can(viewerUid, CareAccess.VIEW);
        if (!canView) {
            body.addView(statusCard("The owner hasn't let you view " + pet.name + "'s records yet."));
        } else {
            body.addView(linkRow("Reminders", "See and manage care reminders", "Shared Reminders"), ui.lpBottom(8));
            body.addView(linkRow("Documents", "Vaccination records, receipts and more", "Shared Documents"), ui.lpBottom(8));
            body.addView(linkRow("Pet Timeline", "Everything that happened, in one list", "Shared Timeline"), ui.lpBottom(8));
        }
        body.addView(linkRow("Care Circle", "Who helps care for " + pet.name, "Shared Care Circle"), ui.lpBottom(8));
        body.addView(linkRow("Activity Log", "See who did what and when", "Shared Activity Log"), ui.lpBottom(18));

        TextView ownerOnly = ui.text("Owner's phone only", 14f, ui.sub, 700);
        ui.markHeading(ownerOnly);
        body.addView(ownerOnly, ui.lp(0, 8));
        body.addView(messageRow("Care History", pet.name + "'s care history"), ui.lpBottom(8));
        body.addView(messageRow("Pet Passport", pet.name + "'s passport"), ui.lpBottom(8));

        return root;
    }

    private View statusCard(String message) {
        LinearLayout card = ui.column();
        card.setBackground(ui.rounded(ui.surface, 20, ui.outline));
        card.setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16));
        card.setFocusable(true);
        card.addView(ui.text(message, 15f, ui.ink, 600));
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

    /** A row for something this screen can't show: taps explain why, instead of opening an empty screen. */
    private View messageRow(String label, String subject) {
        String message = "Only the owner's phone has " + subject + ".";
        LinearLayout line = ui.row();
        line.setMinimumHeight(ui.dp(64));
        line.setBackground(ui.rounded(ui.surface, 20, ui.outline));
        line.setPadding(ui.dp(16), ui.dp(10), ui.dp(12), ui.dp(10));
        line.setFocusable(true);
        line.setClickable(true);
        line.setContentDescription(label + ". " + message);
        ui.role(line, android.widget.Button.class);
        line.setOnClickListener(v -> new AlertDialog.Builder(a).setTitle(label).setMessage(message)
                .setPositiveButton("OK", null).show());

        LinearLayout labels = ui.column();
        labels.addView(ui.text(label, 16f, ui.ink, 700), ui.lp());
        labels.addView(ui.text(message, 13f, ui.sub), ui.lpTop(2));
        line.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return line;
    }
}
