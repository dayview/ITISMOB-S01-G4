package com.purrfolio.mco1;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * One person in a pet's Care Circle (3.1): a name or an email, a role, and whether they accepted.
 * Saved on this phone only. No Android types, so it can be tested on the JVM.
 */
public final class Caregiver {
    public final String id;
    public final String petId;
    /** What the owner typed: a name or an email. */
    public final String contact;
    public final String role;
    public final String status;
    public final long createdAt;

    public Caregiver(String id, String petId, String contact, String role, String status, long createdAt) {
        this.id = clean(id);
        this.petId = clean(petId);
        this.contact = clean(contact);
        this.role = CaregiverRules.roleOrDefault(role);
        this.status = CaregiverRules.statusOrDefault(status);
        this.createdAt = createdAt;
    }

    public boolean isPending() {
        return CaregiverRules.STATUS_PENDING.equals(status);
    }

    /** Missing or wrong-typed keys become empty values instead of throwing. */
    public static Caregiver fromJson(JSONObject json) {
        if (json == null) return new Caregiver("", "", "", null, null, 0);
        return new Caregiver(json.optString("id"), json.optString("petId"), json.optString("contact"),
                json.optString("role"), json.optString("status"), json.optLong("createdAt", 0));
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("id", id);
            json.put("petId", petId);
            json.put("contact", contact);
            json.put("role", role);
            json.put("status", status);
            json.put("createdAt", createdAt);
        } catch (JSONException impossible) {
            // Keys are fixed strings and values are plain types, so this cannot happen.
        }
        return json;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
