package com.purrfolio.mco1;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 10.1 Offline Care Mode, two-way sync. Care logs are saved on this phone first, so logging works
 * offline. When the phone is online and someone is signed in:
 *   - {@link #run()} creates logs that were never copied, in users/{uid}/careLogs/{id} (the 4.x
 *     care logging collection), and marks each with the account and revision it went to.
 *   - {@link #syncPendingOps()} sends the edits and deletes queued by {@link #queueUpdate} and
 *     {@link #queueDelete} while this log was offline or the write hadn't landed yet.
 *   - {@link #restore()} downloads this account's careLogs and merges in whatever this phone is
 *     missing (another device's logs), without overwriting a local change that hasn't been sent.
 * {@link #syncNow()} does all three; MainActivity's periodic backup tick does the first two.
 *
 * MainActivity owns the logs and attaches itself as the Host; screens read the counts and call these.
 */
public final class CareBackup {
    private static final CareBackup INSTANCE = new CareBackup();
    public static CareBackup get() { return INSTANCE; }
    private CareBackup() { }

    /** What the backup needs from the screen that keeps the logs. */
    public interface Host {
        List<JSONObject> logs();
        /** The pet's current name, for logs saved without one. */
        String petName(String petId);
        /** Save the logs after their backup marks change. */
        void persist();
    }

    private static final String LAST_BACKUP_KEY = "backup:lastAt";
    private static final String LAST_RESTORE_KEY = "backup:lastRestoreAt";
    private static final String DEVICE_ID_KEY = "backup:deviceId";
    private static final String PENDING_OPS_KEY = "sync:pendingOps";
    /** A run that hasn't finished after this long (a write stuck while the connection dropped) may be restarted. */
    private static final long STUCK_MS = 60_000;
    /** Re-downloading on every redraw of a screen that's already open would hammer the network for nothing. */
    private static final long RESTORE_COOLDOWN_MS = 5_000;

    private final List<Runnable> observers = new ArrayList<>();
    private Host host;
    private Context context;
    private SharedPreferences prefs;
    private boolean running;
    private long startedAt;
    private int remaining;
    /** Counts runs, so answers from a stuck earlier run don't count toward a newer one. */
    private int generation;
    private boolean retryLater, rulesMissing;
    private String lastProblem;
    private long lastRestoreAttemptAt;

    public void attach(Context context, SharedPreferences prefs, Host host) {
        this.context = context.getApplicationContext();
        this.prefs = prefs;
        this.host = host;
    }

    public void detach(Host owner) { if (host == owner) host = null; }

    public boolean running() { return running; }
    /** Logs never created in the cloud, plus edits/deletes queued for a log the cloud already has. */
    public int pending() { return (host == null ? 0 : CareBackupRules.pendingCount(host.logs())) + pendingOpsCount(); }
    public int skipped() { return host == null ? 0 : CareBackupRules.skippedCount(host.logs()); }
    /** 0 when nothing has been backed up from this phone yet. */
    public long lastBackupAt() { return prefs == null ? 0 : prefs.getLong(LAST_BACKUP_KEY, 0); }
    /** 0 when this phone has never downloaded this account's careLogs. */
    public long lastRestoreAt() { return prefs == null ? 0 : prefs.getLong(LAST_RESTORE_KEY, 0); }
    /** Why the last run left logs waiting, or null. */
    public String lastProblem() { return lastProblem; }

    public static boolean signedIn() { return FirebaseAuth.getInstance().getCurrentUser() != null; }

    public boolean online() {
        if (context == null) return false;
        ConnectivityManager manager = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager == null) return false;
        Network network = manager.getActiveNetwork();
        NetworkCapabilities caps = network == null ? null : manager.getNetworkCapabilities(network);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    /** Copies every waiting log. Does nothing when signed out, offline or already running. */
    public void run() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (host == null || user == null || !online()) return;
        if (running && System.currentTimeMillis() - startedAt < STUCK_MS) return;
        List<JSONObject> waiting = new ArrayList<>();
        for (JSONObject log : host.logs()) if (CareBackupRules.isPending(log)) waiting.add(log);
        if (waiting.isEmpty()) return;

        String uid = user.getUid();
        String deviceId = deviceId();
        long now = System.currentTimeMillis();
        running = true;
        startedAt = now;
        retryLater = false;
        rulesMissing = false;
        lastProblem = null;
        remaining = waiting.size();
        int run = ++generation;
        notifyObservers();
        for (JSONObject log : waiting) {
            CareBackupRules.Result result = CareBackupRules.toCloud(log, host.petName(log.optString("petId")), deviceId, now);
            if (!result.ok()) { mark(log, CareBackupRules.SKIPPED, result.problem); finishOne(run); continue; }
            Map<String, Object> fields = result.fields;
            fields.put("createdAt", FieldValue.serverTimestamp());
            fields.put("updatedAt", FieldValue.serverTimestamp());
            DocumentReference doc = FirebaseFirestore.getInstance()
                    .collection("users").document(uid).collection("careLogs").document((String) fields.get("id"));
            doc.set(fields).addOnCompleteListener(write -> {
                if (write.isSuccessful()) {
                    mark(log, CareBackupRules.UPLOADED_TO, uid); markRevision(log, 1L); finishOne(run); return;
                }
                // A refused create may mean it was already copied (the app closed before marking it), so look first.
                doc.get().addOnCompleteListener(read -> {
                    DocumentSnapshot snap = read.isSuccessful() ? read.getResult() : null;
                    boolean exists = snap != null && snap.exists();
                    Exception error = write.getException();
                    boolean refused = error instanceof FirebaseFirestoreException && ((FirebaseFirestoreException) error).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED;
                    if (exists) { mark(log, CareBackupRules.UPLOADED_TO, uid); markRevision(log, revisionField(snap)); }
                    // Readable but refused: the rules are live and reject this log, so retrying won't help.
                    else if (refused && read.isSuccessful()) mark(log, CareBackupRules.SKIPPED, "The cloud didn't accept this care log.");
                    // Write and read both refused: the careLogs rules aren't deployed. Keep the log waiting.
                    else { retryLater = true; if (refused) rulesMissing = true; }
                    finishOne(run);
                });
            });
        }
    }

    private void mark(JSONObject log, String key, String value) {
        try { log.put(key, value); } catch (JSONException impossible) { /* fixed key, string value */ }
    }

    /** Mirrors the server's revision onto the local log, so the next edit or delete targets +1 correctly. */
    private void markRevision(JSONObject log, long revision) {
        try { log.put(CareSyncRules.REVISION_KEY, revision); } catch (JSONException impossible) { /* fixed key, numeric value */ }
    }

    private long revisionField(DocumentSnapshot snap) {
        Object value = snap == null ? null : snap.get(CareSyncRules.REVISION_KEY);
        return value instanceof Number ? ((Number) value).longValue() : 1L;
    }

    private void finishOne(int run) {
        if (run != generation || --remaining > 0) return;
        running = false;
        if (rulesMissing) lastProblem = "The cloud refused the backup. Its care log rules may not be set up yet; the logs will be tried again.";
        else if (retryLater) lastProblem = "Some care logs couldn't be backed up. They'll be tried again when you're online.";
        if (prefs != null) prefs.edit().putLong(LAST_BACKUP_KEY, System.currentTimeMillis()).apply();
        if (host != null) host.persist();
        notifyObservers();
    }

    /** A random id for this installation, sent with recordings (careLogs audioDeviceId). Never the phone's own id. */
    private String deviceId() {
        if (prefs == null) return "";
        String id = prefs.getString(DEVICE_ID_KEY, "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString(DEVICE_ID_KEY, id).apply();
        }
        return id;
    }

    // ---- edits and deletes: a small pending-operations queue, kept in SharedPreferences ----

    /** Queues an edit so it reaches a log the cloud already has a copy of. Call after saving it locally. */
    public void queueUpdate(JSONObject log) { queueOp(CareSyncRules.updateOp(log)); }
    /** Queues a delete so it reaches a log the cloud already has a copy of. Call after removing it locally. */
    public void queueDelete(JSONObject log) { queueOp(CareSyncRules.deleteOp(log)); }
    public int pendingOpsCount() { return loadPendingOps().size(); }

    private void queueOp(Map<String, Object> op) {
        if (prefs == null) return;
        String id = (String) op.get("id");
        List<JSONObject> ops = loadPendingOps();
        ops.removeIf(existing -> id.equals(existing.optString("id"))); // a newer edit/delete replaces the old one
        ops.add(new JSONObject(op));
        savePendingOps(ops);
    }

    private List<JSONObject> loadPendingOps() {
        List<JSONObject> ops = new ArrayList<>();
        if (prefs == null) return ops;
        try {
            JSONArray array = new JSONArray(prefs.getString(PENDING_OPS_KEY, "[]"));
            for (int i = 0; i < array.length(); i++) ops.add(array.getJSONObject(i));
        } catch (JSONException ignored) { /* starts empty */ }
        return ops;
    }

    private void savePendingOps(List<JSONObject> ops) {
        if (prefs == null) return;
        JSONArray array = new JSONArray();
        for (JSONObject op : ops) array.put(op);
        prefs.edit().putString(PENDING_OPS_KEY, array.toString()).apply();
    }

    private void removePendingOp(String id) {
        List<JSONObject> ops = loadPendingOps();
        ops.removeIf(op -> id.equals(op.optString("id")));
        savePendingOps(ops);
    }

    private JSONObject findLocal(String id) {
        if (host == null) return null;
        for (JSONObject log : host.logs()) if (id.equals(log.optString("id"))) return log;
        return null;
    }

    /** Sends every queued edit and delete. Does nothing when signed out, offline or there's nothing queued. */
    public void syncPendingOps() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (host == null || user == null || !online()) return;
        List<JSONObject> ops = loadPendingOps();
        if (ops.isEmpty()) return;
        String uid = user.getUid();
        for (JSONObject opJson : ops) sendPendingOp(uid, opJson);
    }

    private void sendPendingOp(String uid, JSONObject opJson) {
        String id = opJson.optString("id");
        boolean isDelete = "delete".equals(opJson.optString("type"));
        Map<String, Object> fields = CareSyncRules.firestoreFields(toMap(opJson));
        fields.put("updatedAt", FieldValue.serverTimestamp());
        DocumentReference doc = FirebaseFirestore.getInstance().collection("users").document(uid).collection("careLogs").document(id);
        doc.update(fields).addOnCompleteListener(write -> {
            if (write.isSuccessful()) {
                if (isDelete) finishDelete(doc, id);
                else { JSONObject local = findLocal(id); if (local != null) markRevision(local, opJson.optLong("revision")); removePendingOp(id); if (host != null) host.persist(); }
                return;
            }
            if (isDelete) {
                // The status flip may already have landed on an earlier, interrupted attempt: try the delete itself.
                finishDelete(doc, id);
                return;
            }
            resolveUpdateConflict(uid, doc, id);
        });
    }

    private void finishDelete(DocumentReference doc, String id) {
        doc.delete().addOnCompleteListener(result -> { if (result.isSuccessful()) removePendingOp(id); });
    }

    /** An update was refused, most likely a revision race with another device: adopt whatever the cloud has now. */
    private void resolveUpdateConflict(String uid, DocumentReference doc, String id) {
        doc.get().addOnCompleteListener(read -> {
            DocumentSnapshot snap = read.isSuccessful() ? read.getResult() : null;
            if (snap == null || !read.isSuccessful()) return; // offline or rules not deployed: keep the op, retry later
            removePendingOp(id);
            JSONObject local = findLocal(id);
            if (!snap.exists()) { if (local != null && host != null) host.logs().remove(local); if (host != null) host.persist(); return; }
            Map<String, Object> cloud = snap.getData();
            if (local != null && cloud != null) { CareSyncRules.applyCloud(local, cloud); if (host != null) host.persist(); }
        });
    }

    private Map<String, Object> toMap(JSONObject object) {
        Map<String, Object> map = new HashMap<>();
        for (Iterator<String> keys = object.keys(); keys.hasNext();) { String key = keys.next(); map.put(key, object.opt(key)); }
        return map;
    }

    // ---- restore: download this account's careLogs and merge in whatever this phone is missing ----

    /** Downloads users/{uid}/careLogs and merges in logs missing from this phone. Throttled: a screen
     * redraw triggered by its own result won't start another download right away. */
    public void restore() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        long now = System.currentTimeMillis();
        if (host == null || user == null || !online() || now - lastRestoreAttemptAt < RESTORE_COOLDOWN_MS) return;
        lastRestoreAttemptAt = now;
        String uid = user.getUid();
        FirebaseFirestore.getInstance().collection("users").document(uid).collection("careLogs").get()
                .addOnCompleteListener(task -> { if (task.isSuccessful() && task.getResult() != null) mergeDown(task.getResult(), uid); });
    }

    private void mergeDown(QuerySnapshot snapshot, String uid) {
        Set<String> pendingIds = new HashSet<>();
        for (JSONObject op : loadPendingOps()) pendingIds.add(op.optString("id"));
        boolean changed = false;
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Map<String, Object> cloud = doc.getData();
            if (cloud == null) continue;
            String id = doc.getId();
            JSONObject local = findLocal(id);
            if (CareSyncRules.cloudMarkedDeleting(String.valueOf(cloud.get("status")))) {
                if (local != null) { host.logs().remove(local); changed = true; }
                if (!pendingIds.contains(id)) doc.getReference().delete(); // help finish another device's delete
                continue;
            }
            Object revisionValue = cloud.get("revision");
            long cloudRevision = revisionValue instanceof Number ? ((Number) revisionValue).longValue() : 0;
            // A missing local copy with a pending op for the same id means this phone deleted it and
            // hasn't told the cloud yet; adding it back would undo that unsent delete.
            if (local == null && pendingIds.contains(id)) continue;
            if (local == null) {
                JSONObject created = CareSyncRules.fromCloud(cloud);
                mark(created, CareBackupRules.UPLOADED_TO, uid);
                stampDate(created);
                host.logs().add(created);
                changed = true;
            } else if (CareSyncRules.cloudShouldReplaceLocal(pendingIds.contains(id), CareSyncRules.revisionOf(local), cloudRevision)) {
                CareSyncRules.applyCloud(local, cloud);
                changed = true;
            }
        }
        if (changed && host != null) host.persist();
        if (prefs != null) prefs.edit().putLong(LAST_RESTORE_KEY, System.currentTimeMillis()).apply();
        notifyObservers();
    }

    /** Matches the "MMM d, yyyy · h:mm a" shown for every other care log (MainActivity.newLog). */
    private void stampDate(JSONObject log) {
        mark(log, "date", new SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(new Date(log.optLong("occurredAt", 0))));
    }

    /** Uploads new logs, sends queued edits/deletes, and downloads what's missing, right now. */
    public void syncNow() { run(); syncPendingOps(); restore(); }

    public void observe(Runnable observer) { if (!observers.contains(observer)) observers.add(observer); }
    public void unobserve(Runnable observer) { observers.remove(observer); }
    private void notifyObservers() { for (Runnable o : new ArrayList<>(observers)) o.run(); }
}
