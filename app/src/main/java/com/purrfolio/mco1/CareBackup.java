package com.purrfolio.mco1;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 10.1 Offline Care Mode, backup only. Care logs are saved on this phone first, so logging works offline.
 * When the phone is online and someone is signed in, logs that were never copied are created in
 * users/{uid}/careLogs/{id} (the 4.x care logging collection). Each log is marked with the account it
 * went to, so it is copied once. Edits and deletes made afterwards stay on this phone.
 *
 * MainActivity owns the logs and attaches itself as the Host; screens read the counts and call run().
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
    private static final String DEVICE_ID_KEY = "backup:deviceId";
    /** A run that hasn't finished after this long (a write stuck while the connection dropped) may be restarted. */
    private static final long STUCK_MS = 60_000;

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

    public void attach(Context context, SharedPreferences prefs, Host host) {
        this.context = context.getApplicationContext();
        this.prefs = prefs;
        this.host = host;
    }

    public void detach(Host owner) { if (host == owner) host = null; }

    public boolean running() { return running; }
    public int pending() { return host == null ? 0 : CareBackupRules.pendingCount(host.logs()); }
    public int skipped() { return host == null ? 0 : CareBackupRules.skippedCount(host.logs()); }
    /** 0 when nothing has been backed up from this phone yet. */
    public long lastBackupAt() { return prefs == null ? 0 : prefs.getLong(LAST_BACKUP_KEY, 0); }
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
                if (write.isSuccessful()) { mark(log, CareBackupRules.UPLOADED_TO, uid); finishOne(run); return; }
                // A refused create may mean it was already copied (the app closed before marking it), so look first.
                doc.get().addOnCompleteListener(read -> {
                    boolean exists = read.isSuccessful() && read.getResult() != null && read.getResult().exists();
                    Exception error = write.getException();
                    boolean refused = error instanceof FirebaseFirestoreException && ((FirebaseFirestoreException) error).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED;
                    if (exists) mark(log, CareBackupRules.UPLOADED_TO, uid);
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

    public void observe(Runnable observer) { if (!observers.contains(observer)) observers.add(observer); }
    public void unobserve(Runnable observer) { observers.remove(observer); }
    private void notifyObservers() { for (Runnable o : new ArrayList<>(observers)) o.run(); }
}
