package com.purrfolio.mco1;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Remembers the {@link Caregiver}s between app launches (3.1 Care Circle).
 *
 * The list is one JSON array saved as one string, the same way {@link LocalDocumentRepository} keeps
 * documents. Reading and writing that string goes through {@link Storage}, so a test can use a plain
 * in-memory Storage. {@link #inPreferences} is the real one.
 */
public final class CaregiverRepository {
    /** Where the JSON text lives. Two methods, so a test can replace it with a plain variable. */
    public interface Storage {
        /** The saved text, or null when nothing was saved yet. */
        String read();

        void write(String text);
    }

    public static final String PREFERENCES_KEY = "caregivers";

    private final Storage storage;

    public CaregiverRepository(Storage storage) {
        this.storage = storage;
    }

    /** The real storage: one string in SharedPreferences under {@link #PREFERENCES_KEY}. */
    public static CaregiverRepository inPreferences(SharedPreferences preferences) {
        return new CaregiverRepository(new Storage() {
            @Override public String read() {
                return preferences.getString(PREFERENCES_KEY, null);
            }

            @Override public void write(String text) {
                preferences.edit().putString(PREFERENCES_KEY, text).apply();
            }
        });
    }

    /** Everyone saved, oldest invite first. Broken data gives an empty list instead of a crash. */
    public List<Caregiver> list() {
        List<Caregiver> caregivers = new ArrayList<>();
        String text = storage.read();
        if (text == null || text.trim().isEmpty()) return caregivers;
        try {
            JSONArray array = new JSONArray(text);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                Caregiver caregiver = Caregiver.fromJson(item);
                // A record without an id can never be found or removed again, so it is skipped.
                if (!caregiver.id.isEmpty()) caregivers.add(caregiver);
            }
        } catch (JSONException broken) {
            return new ArrayList<>();
        }
        Collections.sort(caregivers, (a, b) -> Long.compare(a.createdAt, b.createdAt));
        return caregivers;
    }

    /** The people in one pet's circle, oldest invite first. */
    public List<Caregiver> forPet(String petId) {
        List<Caregiver> mine = new ArrayList<>();
        if (petId == null) return mine;
        for (Caregiver caregiver : list()) if (caregiver.petId.equals(petId)) mine.add(caregiver);
        return mine;
    }

    /** Adds the person. Someone with the same id replaces the old record instead of doubling it. */
    public void add(Caregiver caregiver) {
        if (caregiver == null || caregiver.id.isEmpty()) return;
        List<Caregiver> caregivers = list();
        for (int i = caregivers.size() - 1; i >= 0; i--) {
            if (caregivers.get(i).id.equals(caregiver.id)) caregivers.remove(i);
        }
        caregivers.add(caregiver);
        saveAll(caregivers);
    }

    /** Removes the record and returns it, or null when there was no such id. */
    public Caregiver remove(String id) {
        if (id == null) return null;
        List<Caregiver> caregivers = list();
        Caregiver removed = null;
        for (int i = caregivers.size() - 1; i >= 0; i--) {
            if (caregivers.get(i).id.equals(id)) removed = caregivers.remove(i);
        }
        if (removed != null) saveAll(caregivers);
        return removed;
    }

    private void saveAll(List<Caregiver> caregivers) {
        JSONArray array = new JSONArray();
        for (Caregiver caregiver : caregivers) array.put(caregiver.toJson());
        storage.write(array.toString());
    }
}
