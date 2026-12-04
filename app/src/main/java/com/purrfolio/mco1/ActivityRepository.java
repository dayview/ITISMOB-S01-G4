package com.purrfolio.mco1;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 11.2 Care Circle Activity Log: listens to pets/{petId}/activity, newest first.
 * One pet is watched at a time; screens observe() and re-draw when entries arrive.
 * Reading needs the "view" permission (firestore.rules); a refusal is DENIED, not an error.
 */
public final class ActivityRepository {
    private static final ActivityRepository INSTANCE = new ActivityRepository();
    public static ActivityRepository get() { return INSTANCE; }
    private ActivityRepository() { }

    /** The most entries the screen shows. Older ones stay in Firestore. */
    public static final int LIMIT = 100;

    public enum Status { IDLE, LOADING, READY, DENIED, ERROR }

    private final List<Runnable> observers = new ArrayList<>();
    private ListenerRegistration listener;
    private String petId = "", watchedUser = "";
    private Status status = Status.IDLE;
    private List<ActivityLog.Entry> entries = Collections.emptyList();

    public Status status() { return status; }
    public List<ActivityLog.Entry> entries() { return entries; }

    /** Starts listening. The same pet and account again keeps the current listener. */
    public void watch(String id) {
        String user = CareCircleRepository.uid();
        String key = id == null ? "" : id;
        if (user.isEmpty() || key.isEmpty()) { stop(); notifyObservers(); return; }
        if (key.equals(petId) && user.equals(watchedUser) && listener != null) return;
        stop();
        petId = key;
        watchedUser = user;
        status = Status.LOADING;
        listener = FirebaseFirestore.getInstance().collection("pets").document(key).collection("activity")
                .orderBy("timestamp", Query.Direction.DESCENDING).limit(LIMIT)
                .addSnapshotListener((snap, error) -> {
                    if (!key.equals(petId)) return;
                    if (error != null) {
                        status = error.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED
                                ? Status.DENIED : Status.ERROR;
                        entries = Collections.emptyList();
                    } else {
                        List<ActivityLog.Entry> read = new ArrayList<>();
                        if (snap != null) for (DocumentSnapshot d : snap.getDocuments()) {
                            read.add(ActivityLog.fromMap(d.getId(), d.getData()));
                        }
                        entries = Collections.unmodifiableList(read);
                        status = Status.READY;
                    }
                    notifyObservers();
                });
        notifyObservers();
    }

    public void stop() {
        if (listener != null) listener.remove();
        listener = null;
        petId = "";
        watchedUser = "";
        status = Status.IDLE;
        entries = Collections.emptyList();
    }

    public void observe(Runnable observer) { if (!observers.contains(observer)) observers.add(observer); }
    public void unobserve(Runnable observer) { observers.remove(observer); }
    private void notifyObservers() { for (Runnable o : new ArrayList<>(observers)) o.run(); }
}
