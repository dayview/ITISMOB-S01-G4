package com.purrfolio.mco1;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 11.1 Care Circle Access Control: who may do what with a shared pet.
 *
 * Stored on the Firestore pet document pets/{petId}:
 *   ownerId  the account that created the pet; always has every permission
 *   members  uids allowed to open the pet at all (used by the "my pets" query)
 *   access   map uid -> {name, role, view, logs, reminders, documents}, set only by the owner
 *
 * firestore.rules and storage.rules enforce the same checks on the server, so this class is only for
 * showing the right UI. Plain Java (no Android or Firebase types) so CareAccessTest can check it.
 */
public final class CareAccess {
    private CareAccess() { }

    public static final String VIEW = "view";           // view profile & records
    public static final String LOGS = "logs";           // add & edit care logs
    public static final String REMINDERS = "reminders"; // create & edit reminders
    public static final String DOCUMENTS = "documents"; // add, edit & delete documents
    public static final List<String> PERMISSIONS =
            Collections.unmodifiableList(java.util.Arrays.asList(VIEW, LOGS, REMINDERS, DOCUMENTS));

    public static final String ROLE_FAMILY = "Family";
    public static final String ROLE_SITTER = "Sitter";
    public static final List<String> ROLES =
            Collections.unmodifiableList(java.util.Arrays.asList(ROLE_FAMILY, ROLE_SITTER));

    /** One caregiver as the owner configured them. */
    public static final class Member {
        public final String uid, name, role;
        public final boolean owner;
        private final Map<String, Boolean> granted;

        Member(String uid, String name, String role, boolean owner, Map<String, Boolean> granted) {
            this.uid = uid; this.name = name; this.role = role; this.owner = owner; this.granted = granted;
        }
        public boolean has(String permission) { return owner || Boolean.TRUE.equals(granted.get(permission)); }
        public int grantedCount() {
            if (owner) return PERMISSIONS.size();
            int n = 0;
            for (String p : PERMISSIONS) if (has(p)) n++;
            return n;
        }
        public String summary() {
            return owner ? "Full access" : grantedCount() + " of " + PERMISSIONS.size() + " permissions";
        }
    }

    /** The circle of one pet, read from its Firestore document. */
    public static final class Circle {
        public final String ownerId;
        public final List<Member> members;
        public Circle(String ownerId, List<Member> members) { this.ownerId = ownerId; this.members = members; }

        public boolean isOwner(String uid) { return uid != null && !uid.isEmpty() && uid.equals(ownerId); }
        public Member member(String uid) {
            if (uid == null) return null;
            for (Member m : members) if (m.uid.equals(uid)) return m;
            return null;
        }
        /** Same rule as can() in firestore.rules: owner, or a member the owner granted the permission. */
        public boolean can(String uid, String permission) {
            if (isOwner(uid)) return true;
            Member m = member(uid);
            return m != null && m.has(permission);
        }
    }

    /** Builds a Circle from the raw document fields. Unknown or malformed entries are ignored, not trusted. */
    @SuppressWarnings("unchecked")
    public static Circle parse(String ownerId, List<?> members, Map<String, ?> access, String ownerName) {
        String owner = ownerId == null ? "" : ownerId;
        List<Member> out = new ArrayList<>();
        if (!owner.isEmpty()) out.add(new Member(owner, ownerName == null || ownerName.isEmpty() ? "Owner" : ownerName,
                "Owner", true, Collections.emptyMap()));
        if (members != null) {
            for (Object item : members) {
                if (!(item instanceof String) || item.equals(owner)) continue;
                String uid = (String) item;
                Object raw = access == null ? null : access.get(uid);
                Map<String, Object> entry = raw instanceof Map ? (Map<String, Object>) raw : Collections.emptyMap();
                Map<String, Boolean> granted = new LinkedHashMap<>();
                for (String p : PERMISSIONS) granted.put(p, Boolean.TRUE.equals(entry.get(p)));
                Object name = entry.get("name"), role = entry.get("role");
                out.add(new Member(uid, name instanceof String && !((String) name).isEmpty() ? (String) name : "Caregiver",
                        role instanceof String && ROLES.contains(role) ? (String) role : ROLE_FAMILY, false, granted));
            }
        }
        return new Circle(owner, out);
    }

    /** Starting permissions for a newly added caregiver. The owner can change them right after. */
    public static Map<String, Object> newEntry(String name, String role) {
        String r = ROLES.contains(role) ? role : ROLE_FAMILY;
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", name == null ? "" : name.trim());
        entry.put("role", r);
        // Family can see records and log care; a sitter can log care but sees records only if the owner allows it.
        entry.put(VIEW, r.equals(ROLE_FAMILY));
        entry.put(LOGS, true);
        entry.put(REMINDERS, false);
        entry.put(DOCUMENTS, false);
        return entry;
    }

    /** Human label for activity-log entries, e.g. "Manage Documents". */
    public static String label(String permission) {
        switch (permission) {
            case VIEW: return "View Profile & Records";
            case LOGS: return "Add & Edit Care Logs";
            case REMINDERS: return "Manage Reminders";
            case DOCUMENTS: return "Manage Documents";
            default: return permission;
        }
    }

    /** Light check before asking Firestore; the real lookup decides if the account exists. */
    public static boolean looksLikeEmail(String email) {
        if (email == null) return false;
        String e = email.trim();
        int at = e.indexOf('@');
        return at > 0 && at == e.lastIndexOf('@') && e.indexOf('.', at) > at + 1 && !e.endsWith(".") && !e.contains(" ");
    }
}
