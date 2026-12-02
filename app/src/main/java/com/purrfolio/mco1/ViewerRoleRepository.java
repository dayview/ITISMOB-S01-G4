package com.purrfolio.mco1;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Remembers which role the person holding this phone has for each pet (3.1 Care Circle): Owner, or one
 * of the caregiver roles. A pet with nothing saved is viewed as Owner, which is how the app has always
 * worked, so nothing changes until a role is saved for it.
 *
 * The roles are one JSON object saved as one string, {"petId":"Role"}, the same way
 * {@link CaregiverRepository} keeps its list. Reading and writing that string goes through
 * {@link Storage}, so a test can use a plain in-memory Storage. {@link #inPreferences} is the real one.
 *
 * Nothing in the app saves a non-Owner role yet. It is here for the day an invite can be accepted on a
 * caregiver's own phone; until then it is only set by tests.
 */
public final class ViewerRoleRepository {
    /** Where the JSON text lives. Two methods, so a test can replace it with a plain variable. */
    public interface Storage {
        /** The saved text, or null when nothing was saved yet. */
        String read();

        void write(String text);
    }

    public static final String PREFERENCES_KEY = "viewer_roles";

    private final Storage storage;

    public ViewerRoleRepository(Storage storage) {
        this.storage = storage;
    }

    /** The real storage: one string in SharedPreferences under {@link #PREFERENCES_KEY}. */
    public static ViewerRoleRepository inPreferences(SharedPreferences preferences) {
        return new ViewerRoleRepository(new Storage() {
            @Override public String read() {
                return preferences.getString(PREFERENCES_KEY, null);
            }

            @Override public void write(String text) {
                preferences.edit().putString(PREFERENCES_KEY, text).apply();
            }
        });
    }

    /**
     * The role for this pet: Owner when nothing is saved, otherwise the saved role. A saved role that is
     * not recognised comes back as Family, never Owner (see {@link CaregiverRules#viewerRoleOrDefault}).
     */
    public String forPet(String petId) {
        if (petId == null || petId.trim().isEmpty()) return CaregiverRules.ROLE_OWNER;
        return CaregiverRules.viewerRoleOrDefault(readAll().optString(petId, null));
    }

    /**
     * Saves the role for this pet. A blank role goes back to Owner. A blank pet id is ignored.
     * The other pets' roles are kept.
     */
    public void set(String petId, String role) {
        if (petId == null || petId.trim().isEmpty()) return;
        JSONObject all = readAll();
        try {
            if (role == null || role.trim().isEmpty()) {
                all.remove(petId);
            } else {
                all.put(petId, CaregiverRules.viewerRoleOrDefault(role));
            }
        } catch (JSONException cannotHappenForAStringValue) {
            return;
        }
        storage.write(all.toString());
    }

    /** Everything saved. Broken data gives an empty object instead of a crash, like the other repositories. */
    private JSONObject readAll() {
        String text = storage.read();
        if (text == null || text.trim().isEmpty()) return new JSONObject();
        try {
            return new JSONObject(text);
        } catch (JSONException broken) {
            return new JSONObject();
        }
    }
}
