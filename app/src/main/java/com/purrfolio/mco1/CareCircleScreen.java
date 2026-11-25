package com.purrfolio.mco1;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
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
    private final Activity a;
    private final String petName;
    private final Supplier<List<Caregiver>> source;
    private final PetScreenHost host;
    private final PetUi ui;

    private LinearLayout listHolder;

    public CareCircleScreen(Activity a, String petName, Supplier<List<Caregiver>> source, PetScreenHost host) {
        this.a = a;
        this.petName = petName == null ? "" : petName.trim();
        this.source = source;
        this.host = host;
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

        listHolder = ui.column();
        body.addView(listHolder, ui.lp());
        fillList();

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
        String note = "Invites are shared as a text message for now, and no one can accept them inside the app yet.";
        card.setContentDescription(message + " " + note);
        card.addView(ui.text(message, 16f, ui.ink, 700), ui.lp());
        card.addView(ui.text(note, 14f, ui.sub), ui.lpTop(6));
        return card;
    }

    // ---- one row ----

    private View rowView(Caregiver person) {
        LinearLayout line = ui.row();
        line.setMinimumHeight(ui.dp(64));
        line.setBackground(ui.rounded(ui.surface, 20, ui.outline));
        line.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        line.setFocusable(true);
        line.setContentDescription(spoken(person));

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
