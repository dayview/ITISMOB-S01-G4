package com.purrfolio.mco1;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 11.1 Care Circle Access Control: reads and changes who can open a pet and what they may do.
 * One pet is watched at a time; screens observe() and re-draw when the circle changes.
 * Every change is also written to the pet's activity log (11.2).
 */
public final class CareCircleRepository {
    private static final CareCircleRepository INSTANCE = new CareCircleRepository();
    public static CareCircleRepository get() { return INSTANCE; }
    private CareCircleRepository() { }

    /** What the screen should show for the watched pet. */
    /**
     * UNCONFIRMED: reading the pet was refused and this user was never seen in its circle. Either the pet isn't
     * shared yet (rules that refuse reads of a missing pet, such as the ones deployed before 11.1, answer that way)
     * or someone else shares it. NO_ACCESS is kept for a member who was removed while watching.
     */
    public enum Status { SIGNED_OUT, LOADING, NOT_SHARED, UNCONFIRMED, READY, NO_ACCESS, ERROR }
    /** null on success, otherwise a message to show the user */
    public interface Done { void onDone(String error); }
    public interface SharedPetsCallback { void onResult(List<SharedPet> pets); }

    private final List<Runnable> observers = new ArrayList<>();
    private ListenerRegistration listener;
    private String petId = "";
    private String watchedUser = "";
    private Status status = Status.SIGNED_OUT;
    private CareAccess.Circle circle;

    public Status status() { return status; }
    public CareAccess.Circle circle() { return circle; }
    public String petId() { return petId; }

    public static String uid() {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        return u == null ? "" : u.getUid();
    }

    /** True if the signed-in user may do this for the watched pet. Pets that aren't shared are the owner's alone. */
    public boolean can(String permission) {
        if (status == Status.NOT_SHARED) return true;
        return status == Status.READY && circle != null && circle.can(uid(), permission);
    }

    private static DocumentReference pet(String petId) {
        return FirebaseFirestore.getInstance().collection("pets").document(petId);
    }

    /** Starts listening to pets/{petId}. Calling again with the same pet is a no-op. */
    public void watch(String id) {
        String user = uid();
        String key = id == null ? "" : id;
        if (user.isEmpty() || key.isEmpty()) {
            stop();
            status = Status.SIGNED_OUT;
            notifyObservers();
            return;
        }
        // Same pet and same account: keep the listener. Another account on this phone needs its own read.
        if (key.equals(petId) && user.equals(watchedUser) && listener != null) return;
        stop();
        petId = key;
        watchedUser = user;
        status = Status.LOADING;
        boolean[] wasMember = {false};
        listener = pet(key).addSnapshotListener((snap, error) -> {
            if (!key.equals(petId)) return;
            if (error != null) {
                // Rules deny reading a pet you aren't a member of. Only call it lost access if you were a member.
                status = error.getCode() != FirebaseFirestoreException.Code.PERMISSION_DENIED ? Status.ERROR
                        : wasMember[0] ? Status.NO_ACCESS : Status.UNCONFIRMED;
                circle = null;
            } else if (snap == null || !snap.exists()) {
                status = Status.NOT_SHARED;
                circle = null;
            } else {
                circle = read(snap);
                status = circle.member(uid()) == null ? Status.NO_ACCESS : Status.READY;
                if (status == Status.READY) wasMember[0] = true;
            }
            notifyObservers();
        });
        notifyObservers();
    }

    @SuppressWarnings("unchecked")
    private static CareAccess.Circle read(DocumentSnapshot snap) {
        Object members = snap.get("members"), access = snap.get("access");
        return CareAccess.parse(snap.getString("ownerId"),
                members instanceof List ? (List<?>) members : Collections.emptyList(),
                access instanceof Map ? (Map<String, ?>) access : Collections.emptyMap(),
                snap.getString("ownerName"));
    }

    public void stop() {
        if (listener != null) listener.remove();
        listener = null;
        petId = "";
        watchedUser = "";
        circle = null;
    }

    /** Owner turns sharing on: creates pets/{petId} with only themselves in it. */
    public void share(String id, String petName, Done done) {
        String user = uid();
        if (user.isEmpty()) { done.onDone("Sign in to share this pet."); return; }
        Map<String, Object> data = new HashMap<>();
        data.put("name", petName == null || petName.trim().isEmpty() ? "Pet" : petName.trim());
        data.put("ownerId", user);
        data.put("ownerName", CareWrites.authorName());
        data.put("members", Collections.singletonList(user));
        data.put("access", new HashMap<String, Object>());
        pet(id).set(data).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) { done.onDone(message(task.getException(), "Couldn't share this pet. Please try again.")); return; }
            CareWrites.activity(id, "Started sharing", data.get("name") + " can now have caregivers");
            // A refused read ends the Firestore listener, so start a fresh one to pick up the new pet.
            if (status == Status.UNCONFIRMED && id.equals(petId)) { stop(); watch(id); }
            done.onDone(null);
        });
    }

    /**
     * Owner authorizes an existing PURRFOLIO account (found by its email) as a caregiver.
     * The caregiver starts with CareAccess.newEntry() permissions.
     */
    public void addCaregiver(String email, String role, Done done) {
        String id = petId;
        if (!isOwner()) { done.onDone("Only the owner can add caregivers."); return; }
        if (!CareAccess.looksLikeEmail(email)) { done.onDone("Enter a valid email address."); return; }
        String typed = email.trim();
        List<String> variants = typed.equals(typed.toLowerCase()) ? Collections.singletonList(typed)
                : Arrays.asList(typed, typed.toLowerCase());
        FirebaseFirestore.getInstance().collection("users").whereIn("email", variants).limit(1).get()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) { done.onDone(message(task.getException(), "Couldn't look up that account.")); return; }
                    if (task.getResult().isEmpty()) {
                        done.onDone("No PURRFOLIO account uses " + typed + ". Ask them to sign up first.");
                        return;
                    }
                    DocumentSnapshot user = task.getResult().getDocuments().get(0);
                    String caregiver = user.getId();
                    if (circle != null && circle.member(caregiver) != null) { done.onDone("They're already in the care circle."); return; }
                    String name = user.getString("fullName");
                    if (name == null || name.trim().isEmpty()) name = typed;
                    Map<String, Object> entry = CareAccess.newEntry(name, role);
                    String finalName = name;
                    pet(id).update(FieldPath.of("members"), FieldValue.arrayUnion(caregiver),
                                    FieldPath.of("access", caregiver), entry)
                            .addOnCompleteListener(write -> {
                                if (!write.isSuccessful()) { done.onDone(message(write.getException(), "Couldn't add the caregiver.")); return; }
                                CareWrites.activity(id, "Added caregiver", finalName + " · " + entry.get("role"));
                                done.onDone(null);
                            });
                });
    }

    /** Owner turns one permission on or off for a caregiver. */
    public void setPermission(String caregiver, String permission, boolean allowed, Done done) {
        String id = petId;
        if (!isOwner()) { done.onDone("Only the owner can change access."); return; }
        if (!CareAccess.PERMISSIONS.contains(permission)) { done.onDone("Unknown permission."); return; }
        CareAccess.Member m = circle.member(caregiver);
        if (m == null || m.owner) { done.onDone("That person isn't a caregiver for this pet."); return; }
        pet(id).update(FieldPath.of("access", caregiver, permission), allowed).addOnCompleteListener(task -> {
            if (!task.isSuccessful()) { done.onDone(message(task.getException(), "Couldn't change access.")); return; }
            CareWrites.activity(id, allowed ? "Granted access" : "Removed access", m.name + " · " + CareAccess.label(permission));
            done.onDone(null);
        });
    }

    /** Owner removes a caregiver: they lose access to the pet and all its records immediately. */
    public void removeCaregiver(String caregiver, Done done) {
        String id = petId;
        if (!isOwner()) { done.onDone("Only the owner can remove caregivers."); return; }
        CareAccess.Member m = circle.member(caregiver);
        if (m == null || m.owner) { done.onDone("That person isn't a caregiver for this pet."); return; }
        pet(id).update(FieldPath.of("members"), FieldValue.arrayRemove(caregiver),
                        FieldPath.of("access", caregiver), FieldValue.delete())
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) { done.onDone(message(task.getException(), "Couldn't remove the caregiver.")); return; }
                    CareWrites.activity(id, "Removed caregiver", m.name);
                    done.onDone(null);
                });
    }

    /** A caregiver removes themselves from the circle. */
    public void leave(Done done) {
        String id = petId, user = uid();
        if (circle == null || circle.member(user) == null || isOwner()) { done.onDone("You can't leave this care circle."); return; }
        String name = circle.member(user).name;
        // Log first: once we've left, the rules no longer let us write to this pet.
        CareWrites.activity(id, "Left care circle", name);
        pet(id).update(FieldPath.of("members"), FieldValue.arrayRemove(user),
                        FieldPath.of("access", user), FieldValue.delete())
                .addOnCompleteListener(task -> done.onDone(task.isSuccessful() ? null
                        : message(task.getException(), "Couldn't leave the care circle.")));
    }

    public boolean isOwner() { return status == Status.READY && circle != null && circle.isOwner(uid()); }

    private static String message(Exception e, String fallback) {
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) e).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) return "You don't have permission to do that.";
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE) return "You're offline. Check your connection and try again.";
        }
        return fallback;
    }

    public void observe(Runnable observer) { if (!observers.contains(observer)) observers.add(observer); }
    public void unobserve(Runnable observer) { observers.remove(observer); }
    private void notifyObservers() { for (Runnable o : new ArrayList<>(observers)) o.run(); }

    /**
     * Pets shared with the signed-in user by someone else (3.1 Care Circle / pet sync): every pets/{petId}
     * this uid is a member of, minus the ones this uid owns (those are already the owner's local pets).
     */
    public static void loadSharedWithMe(SharedPetsCallback callback) {
        String user = uid();
        if (user.isEmpty()) { callback.onResult(new ArrayList<>()); return; }
        FirebaseFirestore.getInstance().collection("pets").whereArrayContains("members", user).get()
                .addOnCompleteListener(task -> {
                    List<SharedPet> all = new ArrayList<>();
                    if (task.isSuccessful()) {
                        for (DocumentSnapshot d : task.getResult().getDocuments()) {
                            all.add(new SharedPet(d.getId(), d.getString("name"), d.getString("ownerId"), d.getString("ownerName")));
                        }
                    }
                    callback.onResult(SharedCircleRules.sharedWithMe(all, user));
                });
    }

    /** The uid of the Purrfolio account using this email, or null when there isn't one. Same lookup as addCaregiver(). */
    private static void findAccountUid(String email, Consumer<String> result) {
        String typed = email.trim();
        List<String> variants = typed.equals(typed.toLowerCase()) ? Collections.singletonList(typed)
                : Arrays.asList(typed, typed.toLowerCase());
        FirebaseFirestore.getInstance().collection("users").whereIn("email", variants).limit(1).get()
                .addOnCompleteListener(task -> result.accept(task.isSuccessful() && !task.getResult().isEmpty()
                        ? task.getResult().getDocuments().get(0).getId() : null));
    }

    /**
     * Marks a pet's local 3.1 invites as Accepted once their email belongs to a Purrfolio account that is
     * already a member of the real 11.1 circle (see SharedCircleRules.reconcile). A no-op when the circle
     * isn't loaded yet, there's nothing pending, or the pet was never shared.
     */
    public void reconcileInvites(String petId, CaregiverRepository invites, Consumer<Boolean> onDone) {
        List<Caregiver> checkable = new ArrayList<>();
        for (Caregiver c : invites.forPet(petId)) if (SharedCircleRules.canCheckAccount(c)) checkable.add(c);
        if (checkable.isEmpty() || status != Status.READY || !petId.equals(this.petId)) { onDone.accept(false); return; }
        Map<String, String> emailToUid = new HashMap<>();
        int[] left = {checkable.size()};
        for (Caregiver c : checkable) {
            findAccountUid(c.contact, accountUid -> {
                if (accountUid != null) emailToUid.put(SharedCircleRules.key(c.contact), accountUid);
                if (--left[0] == 0) {
                    boolean changed = false;
                    for (Caregiver updated : SharedCircleRules.reconcile(invites.forPet(petId), emailToUid, circle)) {
                        if (CaregiverRules.STATUS_ACCEPTED.equals(updated.status)) {
                            for (Caregiver original : checkable) if (original.id.equals(updated.id)) {
                                invites.add(updated);
                                changed = true;
                                break;
                            }
                        }
                    }
                    onDone.accept(changed);
                }
            });
        }
    }
}
