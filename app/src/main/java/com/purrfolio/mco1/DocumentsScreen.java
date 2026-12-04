package com.purrfolio.mco1;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;

import com.purrfolio.mco1.databinding.ItemDocumentBinding;
import com.purrfolio.mco1.databinding.ScreenDocumentsBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class DocumentsScreen {
    private static final String[] TABS = {"All", "Vaccinations", "Medications", "Receipts", "Other"};
    private static final String[] RANGES = {"All time", "This month", "Last 3 months", "Last year"};

    private final Activity activity;
    private final ScreenDocumentsBinding binding;
    private final PetRef current;
    private final Runnable onAdd;
    private final TextView[] chips;
    private final Runnable observer = this::render;
    private String filter = "All";

    /** onAdd opens the 5.1 add form; the list redraws with the new document when it comes back here. */
    public DocumentsScreen(Activity activity, ScreenDocumentsBinding binding, PetRef current, Runnable onAdd) {
        this.activity = activity;
        this.binding = binding;
        this.current = current;
        this.onAdd = onAdd;
        this.chips = new TextView[]{binding.docFilterAll, binding.docFilterVaccinations,
                binding.docFilterMedications, binding.docFilterReceipts, binding.docFilterOther};
    }

    public void bind() {
        BrandType.apply(binding.documentsEyebrow, false, 700);
        BrandType.apply(binding.documentsTitle, true, 600);
        BrandType.apply(binding.documentsSubtitle, false, 400);
        BrandType.apply(binding.documentsEmpty, false, 400);
        BrandType.apply(binding.documentsHint, false, 400);
        BrandType.apply(binding.addDocumentButton, false, 700);
        binding.addDocumentButton.setOnClickListener(v -> onAdd.run());
        for (int i = 0; i < chips.length; i++) {
            String tab = TABS[i];
            BrandType.apply(chips[i], false, 700);
            chips[i].setOnClickListener(v -> { filter = tab; render(); });
        }

        binding.documentSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { render(); }
        });
        binding.documentDateSpinner.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, RANGES));
        binding.documentDateSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { render(); }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });

        BackendHub hub = BackendHub.get();
        hub.watchDocuments(current.id);
        hub.observe(observer);
        binding.getRoot().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) { hub.unobserve(observer); }
        });
        render();
    }

    private void render() {
        for (int i = 0; i < chips.length; i++) {
            boolean selected = TABS[i].equals(filter);
            chips[i].setBackgroundResource(selected ? R.drawable.legacy_button : R.drawable.legacy_chip);
            chips[i].setTextColor(ContextCompat.getColor(activity, selected ? R.color.on_primary : R.color.text_primary));
        }

        binding.documentContainer.removeAllViews();
        String query = binding.documentSearch.getText().toString();
        int range = binding.documentDateSpinner.getSelectedItemPosition();
        List<PetDocument> online = new ArrayList<>();
        for (PetDocument d : DocumentRepository.filter(BackendHub.get().documents(), filter, query)) {
            if (DocumentRepository.inRange(d, range)) online.add(d);
        }
        // Documents saved on this phone (5.1). Same chips, search and date range as the online ones.
        List<LocalDocument> local = LocalDocumentRepository.filter(
                localRepository().forPet(current.id),
                filter, query, range, System.currentTimeMillis());

        // One newest-first list of both kinds. DocumentRow.merge is shared with the Records screen.
        List<DocumentRow> rows = DocumentRow.merge(online, local);
        for (DocumentRow row : rows) {
            if (row.isLocal()) addLocalRow(row.local);
            else addRow(row.online);
        }
        binding.documentsEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        // Long-press delete only works on documents saved on this phone, so hint only when one is listed.
        binding.documentsHint.setVisibility(local.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private LocalDocumentRepository localRepository() {
        // Same preferences file MainActivity uses for pets and reminders.
        return LocalDocumentRepository.inPreferences(activity.getSharedPreferences("purrfolio_demo", Context.MODE_PRIVATE));
    }

    private void confirmDelete(LocalDocument d) {
        new AlertDialog.Builder(activity)
                .setTitle("Delete \"" + d.title + "\"?")
                .setMessage("This removes the saved file from this phone.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> deleteLocal(d))
                .show();
    }

    /** 5.3 Manage Documents: what can be done with a document saved on this phone. */
    private void showActions(LocalDocument d) {
        String[] actions = {"Open", "Rename or change type", "Delete"};
        new AlertDialog.Builder(activity)
                .setTitle(d.title)
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) openLocal(d);
                    else if (which == 1) editDetails(d);
                    else confirmDelete(d);
                })
                .show();
    }

    /** Rename the document and file it under another type. The file itself is not touched. */
    private void editDetails(LocalDocument d) {
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(pad, pad / 2, pad, 0);

        TextView titleLabel = new TextView(activity);
        titleLabel.setText("Title");
        form.addView(titleLabel);
        EditText title = new EditText(activity);
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        title.setSingleLine(true);
        title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(DocumentRules.TITLE_MAX)});
        title.setText(d.title);
        title.setSelection(title.getText().length());
        title.setContentDescription("Document title");
        form.addView(title);

        TextView typeLabel = new TextView(activity);
        typeLabel.setText("Type");
        typeLabel.setPadding(0, pad / 2, 0, 0);
        form.addView(typeLabel);
        RadioGroup types = new RadioGroup(activity);
        for (String type : DocumentRules.TYPES) {
            RadioButton option = new RadioButton(activity);
            option.setId(View.generateViewId());
            option.setText(type);
            option.setTag(type);
            types.addView(option);
            if (type.equals(d.type)) types.check(option.getId());
        }
        form.addView(types);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Edit document")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();
        // Set the Save listener after show() so a title error keeps the dialog open.
        dialog.setOnShowListener(shown -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String error = DocumentRules.titleError(title.getText().toString());
            if (error != null) { title.setError(error); return; }
            View checked = types.findViewById(types.getCheckedRadioButtonId());
            String type = checked == null ? d.type : (String) checked.getTag();
            LocalDocument saved = localRepository().update(d.id, title.getText().toString(), type);
            Toast.makeText(activity, saved == null ? "This document is no longer on this phone." : "Document updated.",
                    Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            render();
        }));
        dialog.show();
    }

    /** Record first, then the file: a failed file delete leaves an unseen leftover, never a row that points at nothing. */
    private void deleteLocal(LocalDocument d) {
        LocalDocument removed = localRepository().remove(d.id);
        if (removed != null) {
            DocumentFileStore.delete(activity, removed.path);
            CareWrites.activityIfShared(removed.petId, "Deleted document", removed.title);
        }
        render();
    }

    /** Opens a saved copy in whatever app can show it. The same code the Pet Timeline uses, so the two can't drift apart. */
    private void openLocal(LocalDocument d) {
        DocumentFileStore.open(activity, d);
    }

    /** Draws a Photo icon for images and a Document icon for everything else, the same icons used elsewhere in the app. */
    private void addFileIcon(ItemDocumentBinding item, boolean isImage) {
        int tint = ContextCompat.getColor(activity, R.color.primary);
        item.documentIcon.addView(new DetailIcon(activity, isImage ? "Photo" : "Document", tint),
                new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    /** Draws the chevron in the row's slot, the same icon the Pet Timeline uses. */
    private void addChevron(ItemDocumentBinding item) {
        int tint = ContextCompat.getColor(activity, R.color.primary);
        item.documentChevron.addView(new CareArtwork(activity, "Chevron", tint),
                new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    /** A document saved on this phone (5.1). */
    private void addLocalRow(LocalDocument d) {
        ItemDocumentBinding item = ItemDocumentBinding.inflate(activity.getLayoutInflater(), binding.documentContainer, false);
        addFileIcon(item, d.looksLikeImage());
        item.documentTitle.setText(d.title);
        String date = new SimpleDateFormat("MMM d, yyyy", Locale.US).format(new Date(d.addedAt));
        item.documentMeta.setText(date + " · " + d.type + " · On this phone");
        addChevron(item);
        BrandType.apply(item.documentTitle, false, 700);
        BrandType.apply(item.documentMeta, false, 400);
        item.getRoot().setOnClickListener(v -> openLocal(d));
        // Long-press for sighted users, and named actions so TalkBack users can reach them too.
        item.getRoot().setOnLongClickListener(v -> { showActions(d); return true; });
        ViewCompat.addAccessibilityAction(item.getRoot(), "Rename or change type", (view, arguments) -> {
            editDetails(d);
            return true;
        });
        ViewCompat.addAccessibilityAction(item.getRoot(), "Delete", (view, arguments) -> {
            confirmDelete(d);
            return true;
        });
        binding.documentContainer.addView(item.getRoot());
    }

    private void addRow(PetDocument d) {
        ItemDocumentBinding item = ItemDocumentBinding.inflate(activity.getLayoutInflater(), binding.documentContainer, false);
        addFileIcon(item, d.looksLikeImage());
        item.documentTitle.setText(d.title);
        String date = new SimpleDateFormat("MMM d, yyyy", Locale.US).format(new Date(d.addedAt));
        item.documentMeta.setText(date + " · " + d.type);
        addChevron(item);
        BrandType.apply(item.documentTitle, false, 700);
        BrandType.apply(item.documentMeta, false, 400);
        item.getRoot().setOnClickListener(v -> DocumentRepository.view(activity, d));
        binding.documentContainer.addView(item.getRoot());
    }
}
